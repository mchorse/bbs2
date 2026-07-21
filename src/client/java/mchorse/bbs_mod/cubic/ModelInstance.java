package mchorse.bbs_mod.cubic;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.bobj.BOBJBone;
import mchorse.bbs_mod.cubic.data.animation.Animations;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.cubic.model.View;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.cubic.model.config.ValueModelConfig;
import mchorse.bbs_mod.cubic.render.CubicCubeRenderer;
import mchorse.bbs_mod.cubic.render.CubicMatrixRenderer;
import mchorse.bbs_mod.cubic.render.CubicRenderer;
import mchorse.bbs_mod.cubic.render.CubicVAOBuilderRenderer;
import mchorse.bbs_mod.cubic.render.CubicVAORenderer;
import mchorse.bbs_mod.cubic.render.vao.BOBJModelVAO;
import mchorse.bbs_mod.cubic.render.vao.ModelVAO;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.pose.Pose;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

public class ModelInstance implements IModelInstance
{
    public final String id;
    public IModel model;
    public Animations animations;

    /**
     * Per-material default textures, loaded from the model's {@code textures/<material>/}
     * folders (or synthesized as a 1x1 swatch for flat-color materials). Keyed by material
     * name; the empty key is the model's default texture. Used as the static fallback for a
     * material when no animation track overrides it - see {@link #getMaterialTexture}.
     */
    public Map<String, Link> materialTextures = new HashMap<>();

    /** Ordered, distinct list of material names present on the model (for the editor and resolution). */
    public List<String> materials = new ArrayList<>();

    /**
     * The model's configuration ({@code config.json}) as a typed value tree —
     * the single source of truth for every configurable property. Runtime code
     * reads it directly ({@code config.culling.get()} etc.), or through the
     * derived getters below for the few properties with dynamic defaults or
     * filtering. The model editor edits this same tree; loaded via
     * {@link #applyConfig}.
     */
    public final ValueModelConfig config = new ValueModelConfig("config");

    /** Per group, the geometry split into one VAO per material name (empty key = default texture). */
    private Map<ModelGroup, Map<String, ModelVAO>> vaos = new HashMap<>();

    public transient Matrix4f lastBaseTransform;
    public transient Form form;

    /** The texture the loader resolved before any config override was applied. */
    private final Link defaultTexture;

    public ModelInstance(String id, IModel model, Animations animations, Link texture)
    {
        this.id = id;
        this.model = model;
        this.animations = animations;
        this.defaultTexture = texture;
    }

    @Override
    public IModel getModel()
    {
        return this.model;
    }

    /**
     * Swap the underlying model (the model editor's geometry undo/redo rebuilds
     * it from a snapshot). The caller must rebuild the render buffers after.
     */
    public void setModel(IModel model)
    {
        this.model = model;
    }

    @Override
    public Pose getSneakingPose()
    {
        return this.config.sneakingPose.get();
    }

    @Override
    public Animations getAnimations()
    {
        return this.animations;
    }

    public Map<ModelGroup, Map<String, ModelVAO>> getVaos()
    {
        return this.vaos;
    }

    /**
     * Resolve a material's static default texture: the per-material texture loaded
     * from {@code textures/<material>/} if present, otherwise the supplied fallback
     * (the form/model default texture). Animation tracks layer on top of this at
     * render time (handled by the caller), so this only covers the non-animated default.
     */
    public Link getMaterialTexture(String material, Link fallback)
    {
        Link link = this.materialTextures.get(material);

        return link != null ? link : fallback;
    }

    /**
     * The model's base texture: the config override when set, otherwise the
     * texture the loader resolved for this model.
     */
    public Link getTexture()
    {
        Link override = this.config.texture.get();

        return override != null ? override : this.defaultTexture;
    }

    /**
     * The bone group the model poses against — the configured group, or the
     * model's own id when none was configured.
     */
    public String getPoseGroup()
    {
        String group = this.config.poseGroup.get();

        return group.isEmpty() ? this.id : group;
    }

    public View getView()
    {
        return this.config.lookAt.get();
    }

    public Vector3f getScale()
    {
        return this.config.scale.get();
    }

    public String getAnchor()
    {
        String anchor = this.model.getAnchor();
        String group = this.config.anchor.get();

        if (group.isEmpty() && !anchor.isEmpty())
        {
            return anchor;
        }

        return group;
    }

    /**
     * The bone-flip map with blank targets dropped, so mirroring never tries
     * to swap a bone with a non-existent empty-named one.
     */
    public Map<String, String> getFlippedParts()
    {
        Map<String, String> flipped = new HashMap<>();

        for (Map.Entry<String, String> entry : this.config.flippedParts.get().entrySet())
        {
            if (!entry.getValue().trim().isEmpty())
            {
                flipped.put(entry.getKey(), entry.getValue());
            }
        }

        return flipped;
    }

    /** The configured armor attachment slots keyed by type; unset types are omitted. */
    public Map<ArmorType, ArmorSlot> getArmorSlots()
    {
        Map<ArmorType, ArmorSlot> slots = new HashMap<>();

        for (ArmorType type : ArmorType.values())
        {
            ArmorSlot slot = this.config.armorSlots.getSlot(type).get();

            if (slot != null)
            {
                slots.put(type, slot);
            }
        }

        return slots;
    }

    /**
     * Load a model config from raw data (the loaders' path). Absent keys reset
     * to their defaults, so the per-model dynamic defaults stay in effect.
     */
    public void applyConfig(MapType config)
    {
        if (config != null)
        {
            this.config.fromData(config);
        }
    }

    /**
     * Copy a typed model config onto this instance (the model editor's live
     * preview path), through a serialization round trip so only explicitly-set
     * values carry over and defaults reset.
     */
    public void applyConfig(ValueModelConfig config)
    {
        this.config.fromData(config.toData());
    }

    public void setup()
    {
        if (this.model instanceof BOBJModel model)
        {
            MinecraftClient.getInstance().execute(model::setup);
        }

        /* VAOs should be only generated if there are no shape keys */
        if (!this.model.getShapeKeys().isEmpty())
        {
            return;
        }

        if (this.model instanceof Model model && !this.config.onCpu.get())
        {
            MinecraftClient.getInstance().execute(() ->
            {
                /* Bake EVERY group flat, not through the visibility-gated render walk:
                 * visibility is transient DRAW state (phantom groups, for one, sit hidden
                 * between frames) and this bake runs deferred — a group that happens to be
                 * hidden when it fires would never get a VAO, and so could never draw in
                 * any VAO pass again, stencil picking included. The walk added nothing
                 * else: the builder bakes in group-local space (its group transform is a
                 * no-op) and buckets per group, so order doesn't matter. */
                CubicVAOBuilderRenderer builder = new CubicVAOBuilderRenderer(this.vaos);
                MatrixStack stack = new MatrixStack();

                for (ModelGroup group : model.getAllGroups())
                {
                    builder.renderGroup(null, stack, group, model);
                }
            });
        }
    }

    public boolean isVAORendered()
    {
        return !this.vaos.isEmpty() || this.model instanceof BOBJModel;
    }

    public void delete()
    {
        for (Map<String, ModelVAO> groupVaos : this.vaos.values())
        {
            for (ModelVAO value : groupVaos.values())
            {
                value.delete();
            }
        }

        this.vaos.clear();
    }

    /* Rendering */

    public void fillStencilMap(StencilMap stencilMap, ModelForm form)
    {
        if (this.model instanceof Model model)
        {
            for (ModelGroup group : model.getOrderedGroups())
            {
                stencilMap.addPicking(form, this.getPickingBone(group.id));
            }
        }
        else if (this.model instanceof BOBJModel model)
        {
            for (BOBJBone orderedBone : model.getArmature().orderedBones)
            {
                stencilMap.addPicking(form, this.getPickingBone(orderedBone.name));
            }
        }
    }

    /**
     * Resolve a bone's name for stencil picking, redirecting it to another bone when the model's
     * config declares an override (e.g. clicking "torso" selecting "low_body" instead). The bone's
     * own geometry still owns the stencil index — only the bone the click resolves to changes.
     * Public for the phantom overlay, which claims its own picking ids through the same redirect.
     */
    public String getPickingBone(String bone)
    {
        String override = this.config.pickingOverrides.get().get(bone);

        return override == null || override.trim().isEmpty() ? bone : override;
    }

    /**
     * Sets the render visibility of the config's phantom groups — selection-proxy
     * groups that never render normally. The PICKING pass shows them while the IK
     * debug view is on (the stencil id comes from the stable {@code group.index}, so
     * hiding never shifts other bones' picking ids); their visuals are drawn outside
     * the texture pipeline by {@code ModelIKPhantoms}, as solid unlit color. No-op
     * for BOBJ models, whose bones own no geometry of their own to hide.
     */
    public void setPhantomGroupsVisible(boolean visible)
    {
        Map<String, String> phantoms = this.config.phantomGroups.get();

        if (phantoms.isEmpty() || !(this.model instanceof Model model))
        {
            return;
        }

        for (String id : phantoms.keySet())
        {
            ModelGroup group = model.getGroup(id);

            if (group != null)
            {
                group.visible = visible;
            }
        }
    }

    public void captureMatrices(MatrixCache bones)
    {
        if (this.model instanceof Model model)
        {
            MatrixStack stack = new MatrixStack();
            CubicMatrixRenderer renderer = new CubicMatrixRenderer(model);

            CubicRenderer.processRenderModel(renderer, null, stack, model);

            for (ModelGroup group : model.getAllGroups())
            {
                Matrix4f matrix = new Matrix4f(renderer.matrices.get(group.index));
                Matrix4f origin = new Matrix4f(renderer.origins.get(group.index));

                matrix.translate(
                    group.initial.translate.x / 16,
                    group.initial.translate.y / 16,
                    group.initial.translate.z / 16
                );
                matrix.rotateY(MathUtils.PI);
                origin.translate(
                    group.initial.translate.x / 16,
                    group.initial.translate.y / 16,
                    group.initial.translate.z / 16
                );
                origin.rotateY(MathUtils.PI);
                bones.put(group.id, matrix, origin);
            }
        }
        else if (this.model instanceof BOBJModel model)
        {
            model.getArmature().setupMatrices();

            for (BOBJBone orderedBone : model.getArmature().orderedBones)
            {
                Matrix4f matrix = new Matrix4f();
                Matrix4f origin = new Matrix4f();

                matrix.rotateY(MathUtils.PI).mul(orderedBone.mat);
                origin.rotateY(MathUtils.PI).mul(orderedBone.originMat);
                bones.put(orderedBone.name, matrix, origin);
            }
        }
    }

    public void render(MatrixStack stack, Supplier<ShaderProgram> program, Color color, int light, int overlay, StencilMap stencilMap, ShapeKeys keys, Function<String, Link> textureResolver)
    {
        ShaderProgram shader = program.get();

        if (this.model instanceof Model model)
        {
            boolean isVao = this.isVAORendered();
            CubicCubeRenderer renderProcessor = isVao
                ? new CubicVAORenderer(shader, this, light, overlay, stencilMap, keys, textureResolver)
                : new CubicCubeRenderer(light, overlay, stencilMap, keys);

            renderProcessor.setColor(color.r, color.g, color.b, color.a);

            if (isVao)
            {
                CubicRenderer.processRenderModel(renderProcessor, null, stack, model);
            }
            else
            {
                RenderSystem.setShader(() -> shader);

                BufferBuilder builder = Tessellator.getInstance().getBuffer();

                builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
                CubicRenderer.processRenderModel(renderProcessor, builder, stack, model);
                Draw.drawBuffer(builder);
            }
        }
        else if (this.model instanceof BOBJModel model)
        {
            List<BOBJModelVAO> vaos = model.getVaos();

            if (!vaos.isEmpty())
            {
                stack.push();
                stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180F));

                model.getArmature().setupMatrices();

                /* One draw per mesh; bind that mesh's resolved texture (mesh name = material). */
                for (BOBJModelVAO vao : vaos)
                {
                    if (textureResolver != null)
                    {
                        Link link = textureResolver.apply(vao.data.mesh.name);

                        if (link != null)
                        {
                            BBSModClient.getTextures().bindTexture(link);
                        }
                    }

                    vao.updateMesh(stencilMap);
                    vao.render(shader, stack, color.r, color.g, color.b, color.a, stencilMap, light, overlay);
                }

                stack.pop();
            }
        }
    }
}
