package mchorse.bbs_mod.cubic;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.bobj.BOBJBone;
import mchorse.bbs_mod.cubic.data.animation.Animations;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.cubic.model.View;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.cubic.model.config.BoneConfig;
import mchorse.bbs_mod.cubic.model.config.ValueModelConfig;
import mchorse.bbs_mod.cubic.render.CubicCubeRenderer;
import mchorse.bbs_mod.cubic.render.CubicMaterialRenderer;
import mchorse.bbs_mod.cubic.render.IModelRenderPass;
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
import mchorse.bbs_mod.ui.utils.pose.PoseBones;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.pose.Pose;
import net.minecraft.client.Minecraft;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import mchorse.bbs_mod.graphics.vertex.BufferBuilder;
import mchorse.bbs_mod.graphics.vertex.Tessellator;
import mchorse.bbs_mod.graphics.vertex.VertexFormat;
import mchorse.bbs_mod.graphics.vertex.VertexFormats;
import mchorse.bbs_mod.graphics.MatrixStack;
import mchorse.bbs_mod.graphics.RotationAxis;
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

    public Map<String, Link> materialTextures = new HashMap<>();
    public List<String> materials = new ArrayList<>();

    public final ValueModelConfig config = new ValueModelConfig("config");

    private Map<ModelGroup, Map<String, ModelVAO>> vaos = new HashMap<>();

    public transient Matrix4f lastBaseTransform;
    public transient Form form;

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

    public Link getMaterialTexture(String material, Link fallback)
    {
        Link link = this.materialTextures.get(material);

        return link != null ? link : fallback;
    }

    public Link getTexture()
    {
        Link override = this.config.texture.get();

        return override != null ? override : this.defaultTexture;
    }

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

    public Map<String, String> getFlippedParts()
    {
        return this.config.bones.getFlippedParts();
    }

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

    public void applyConfig(MapType config)
    {
        if (config != null)
        {
            this.config.fromData(config);
        }
    }

    public void applyConfig(ValueModelConfig config)
    {
        this.config.fromData(config.toData());
    }

    public void setup()
    {
        if (this.model instanceof BOBJModel model)
        {
            Minecraft.getMinecraft().addScheduledTask(model::setup);
        }

        if (!this.model.getShapeKeys().isEmpty())
        {
            return;
        }

        if (this.model instanceof Model model && !this.config.onCpu.get())
        {
            Minecraft.getMinecraft().addScheduledTask(() ->
            {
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
        this.fillStencilMap(stencilMap, form, this::getPickingBone);
    }

    public void fillStencilMap(StencilMap stencilMap, ModelForm form, Function<String, String> picking)
    {
        if (this.model instanceof Model model)
        {
            for (ModelGroup group : model.getOrderedGroups())
            {
                stencilMap.addPicking(form, picking.apply(group.id));
            }
        }
        else if (this.model instanceof BOBJModel model)
        {
            for (BOBJBone orderedBone : model.getArmature().orderedBones)
            {
                stencilMap.addPicking(form, picking.apply(orderedBone.name));
            }
        }
    }

    /**
     * The bone a viewport click on {@code bone} selects: its picking redirect, climbing past
     * bones hidden from the pose editor (they can't be selected) to the nearest visible
     * ancestor, or an empty bone (the form itself) when there is none.
     */
    public String getPickingBone(String bone)
    {
        String picking = this.config.bones.getPicking(bone);

        while (picking != null && !picking.isEmpty() && PoseBones.isHidden(this.config.bones, picking))
        {
            picking = this.model == null ? null : this.model.getParentGroupKey(picking);
        }

        return picking == null ? "" : picking;
    }

    public void setPhantomGroupsVisible(boolean visible)
    {
        if (!this.config.bones.hasPhantoms() || !(this.model instanceof Model model))
        {
            return;
        }

        for (Map.Entry<String, BoneConfig> entry : this.config.bones.get().entrySet())
        {
            ModelGroup group = entry.getValue().phantom ? model.getGroup(entry.getKey()) : null;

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
        this.render(stack, program, color, light, overlay, stencilMap, keys, textureResolver, null);
    }

    public void render(MatrixStack stack, Supplier<ShaderProgram> program, Color color, int light, int overlay, StencilMap stencilMap, ShapeKeys keys, Function<String, Link> textureResolver, IModelRenderPass pass)
    {
        ShaderProgram customShader = pass == null ? null : pass.getShader();
        ShaderProgram shader = customShader == null ? program.get() : customShader;

        if (this.model instanceof Model model)
        {
            boolean isVao = this.isVAORendered();
            CubicCubeRenderer renderProcessor;

            if (isVao)
            {
                renderProcessor = new CubicVAORenderer(shader, this, light, overlay, stencilMap, keys, textureResolver, pass);
            }
            else if (pass != null)
            {
                renderProcessor = new CubicMaterialRenderer(shader, light, overlay, stencilMap, keys, textureResolver, pass);
            }
            else
            {
                renderProcessor = new CubicCubeRenderer(light, overlay, stencilMap, keys);
            }

            renderProcessor.setColor(color.r, color.g, color.b, color.a);

            if (isVao)
            {
                CubicRenderer.processRenderModel(renderProcessor, null, stack, model);
            }
            else if (pass != null)
            {
                CubicRenderer.processRenderModel(renderProcessor, Tessellator.getInstance().getBuffer(), stack, model);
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
                    if (pass != null && (!pass.isVisible(vao.data.mesh) || !pass.prepare(vao.data.mesh.name, vao.data.mesh)))
                    {
                        continue;
                    }

                    if (textureResolver != null)
                    {
                        Link link = textureResolver.apply(vao.data.mesh.name);

                        if (link != null)
                        {
                            BBSModClient.getTextures().bindTexture(link);
                        }
                    }

                    vao.updateMesh(stencilMap, pass);
                    vao.render(shader, stack, color.r, color.g, color.b, color.a, stencilMap, light, overlay);
                }

                stack.pop();
            }
        }
    }
}
