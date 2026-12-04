package mchorse.bbs_mod.film;

import com.mojang.blaze3d.systems.RenderSystem;
import io.netty.util.collection.IntObjectHashMap;
import io.netty.util.collection.IntObjectMap;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.CameraUtils;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.renderer.ModelBlockEntityRenderer;
import mchorse.bbs_mod.cubic.physics.ModelPhysicsRuntime;
import mchorse.bbs_mod.entity.ActorEntity;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.cubic.ik.IKControl;
import mchorse.bbs_mod.cubic.ik.IKControls;
import mchorse.bbs_mod.cubic.physics.PhysicsControl;
import mchorse.bbs_mod.cubic.physics.PhysicsControls;
import mchorse.bbs_mod.cubic.physics.WindControl;
import mchorse.bbs_mod.entity.ActorEntity;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.renderers.utils.FrameMatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.forms.values.ValueAnchor;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.mixin.client.ClientPlayerEntityAccessor;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

public abstract class BaseFilmController
{
    private static final FormRenderingContext RENDER_CONTEXT = new FormRenderingContext();

    private static final Matrix4f IDENTITY = new Matrix4f();
    private static final Vector3f TEMP_VECTOR = new Vector3f();
    private static final double MAX_SPRINT_STEP = 1D;
    private static final List<Consumer<WorldRenderContext>> LATE_RENDERS = new ArrayList<>();

    public final Film film;

    public final IntObjectMap<IEntity> entities = new IntObjectHashMap<>();

    public boolean paused;
    public int exception = -1;

    /* Rendering helpers */

    /**
     * Render the replays that {@link #render(WorldRenderContext)} deferred because they render
     * above clouds and liquids. Must run after the world's translucent, cloud and weather passes.
     */
    public static void renderLate(WorldRenderContext context)
    {
        if (LATE_RENDERS.isEmpty())
        {
            return;
        }

        RenderSystem.enableDepthTest();
        FrameMatrixCache.begin();

        try
        {
            for (Consumer<WorldRenderContext> render : LATE_RENDERS)
            {
                render.accept(context);
            }
        }
        finally
        {
            FrameMatrixCache.end();
            LATE_RENDERS.clear();
        }

        /* Vanilla already flushed the shared entity buffers before the translucent pass */
        if (context.consumers() instanceof VertexConsumerProvider.Immediate immediate)
        {
            immediate.draw();
        }

        RenderSystem.disableDepthTest();
    }

    public static Anchor getAnchor(IEntity entity)
    {
        return entity instanceof ReplayEntity replayEntity ? replayEntity.replay.anchor.get() : null;
    }

    private static Vector3d getCameraRelativeAnchor(Replay replay)
    {
        Vector3d anchor = new Vector3d(
            replay.props.x.evaluateAt(0F) + replay.relativeOffset.get().x,
            replay.props.y.evaluateAt(0F) + replay.relativeOffset.get().y,
            replay.props.z.evaluateAt(0F) + replay.relativeOffset.get().z
        );
        Point filmRelative = Film.getRelativeCoordinates(replay);

        return anchor.add(filmRelative.x, filmRelative.y, filmRelative.z);
    }

    public static void renderEntity(FilmControllerContext context)
    {
        IntObjectMap<IEntity> entities = context.entities;
        IEntity entity = context.entity;
        Camera camera = context.camera;
        MatrixStack stack = context.stack;
        float transition = context.transition;

        Form form = entity.getForm();
        Anchor anchor = context.replay == null ? getAnchor(entity) : context.replay.anchor.get();

        double cx = camera.getPos().x;
        double cy = camera.getPos().y;
        double cz = camera.getPos().z;

        boolean relative = context.replay != null && context.relative;

        if (relative)
        {
            Vector3d cameraAnchor = getCameraRelativeAnchor(context.replay);

            cx = cameraAnchor.x;
            cy = cameraAnchor.y;
            cz = cameraAnchor.z;
        }

        Matrix4f defaultMatrix = getMatrixForRenderWithRotation(entity, cx, cy, cz, transition);

        Vector3d position = Vectors.TEMP_3D.set(
            Lerps.lerp(entity.getPrevX(), entity.getX(), transition),
            Lerps.lerp(entity.getPrevY(), entity.getY(), transition),
            Lerps.lerp(entity.getPrevZ(), entity.getZ(), transition)
        );

        Matrix4f target = null;
        float opacity = 1F;

        if (!relative)
        {
            Pair<Matrix4f, Float> pair = getTotalMatrix(entities, anchor, defaultMatrix, cx, cy, cz, transition, 0);

            target = pair.a;
            opacity = pair.b;
        }

        if (target != null)
        {
            Vector3f v = target.getTranslation(new Vector3f());
            Vector3f v2 = defaultMatrix.getTranslation(new Vector3f());

            position.x += v.x - v2.x;
            position.y += v.y - v2.y;
            position.z += v.z - v2.z;
        }
        else
        {
            target = defaultMatrix;
        }

        if (form == null)
        {
            if (UIBaseMenu.shouldRenderAxes() && context.anchorGizmo)
            {
                renderAnchorGizmo(entities, anchor, target, defaultMatrix, cx, cy, cz, transition, context.anchorSpace, context.map, stack);
            }

            if (UIBaseMenu.shouldRenderAxes() && context.entityGizmo)
            {
                renderEntityGizmo(defaultMatrix, context.map, stack);
            }

            RenderSystem.enableDepthTest();

            return;
        }

        Matrix4f targetWorld;

        if (relative)
        {
            targetWorld = new Matrix4f(target);
        }
        else
        {
            Matrix4f defaultWorldMatrix = getMatrixForRenderWithRotation(entity, 0D, 0D, 0D, transition);
            Pair<Matrix4f, Float> pairWorld = getTotalMatrix(entities, anchor, defaultWorldMatrix, 0D, 0D, 0D, transition, 0);

            targetWorld = pairWorld.a != null ? pairWorld.a : defaultWorldMatrix;
        }

        BlockPos pos = BlockPos.ofFloored(position.x, position.y + 0.5D, position.z);
        int sky = entity.getWorld().getLightLevel(LightType.SKY, pos);
        int torch = entity.getWorld().getLightLevel(LightType.BLOCK, pos);
        int light = LightmapTextureManager.pack(torch, sky);
        int overlay = OverlayTexture.packUv(OverlayTexture.getU(0F), OverlayTexture.getV(entity.getHurtTimer() > 0));

        FormRenderingContext formContext = RENDER_CONTEXT
            .set(FormRenderType.ENTITY, entity, stack, light, overlay, transition)
            .camera(camera)
            .stencilMap(context.map)
            .color(context.color);

        stack.push();

        if (relative)
        {
            /* In 1.21.1 the camera view rotation lives in the global modelview
             * (RenderSystem), not in this stack, so resetting the stack to
             * identity no longer detaches the model from the camera's
             * orientation. Bake the inverse camera rotation into the stack so it
             * cancels the global view rotation, leaving the form positioned in
             * pure camera/view space (i.e. truly relative to the camera). */
            stack.peek().getPositionMatrix().rotation(context.camera.getRotation());
            stack.peek().getNormalMatrix().rotation(context.camera.getRotation());
        }

        formContext.world.peek().getPositionMatrix().identity();
        formContext.world.peek().getNormalMatrix().identity();
        MatrixStackUtils.multiply(formContext.world, targetWorld);

        MatrixStackUtils.multiply(stack, target);
        FormUtilsClient.render(form, formContext);

        if (UIBaseMenu.shouldRenderAxes())
        {
            if (context.bone != null) renderAxes(context.bone, context.space, context.map, form, entity, transition, stack);
            if (context.bone2 != null && context.map == null) renderPreviewAxes(context.bone2, context.space2, form, entity, transition, stack);
        }

        stack.pop();

        if (UIBaseMenu.shouldRenderAxes() && context.anchorGizmo)
        {
            renderAnchorGizmo(entities, anchor, target, defaultMatrix, cx, cy, cz, transition, context.anchorSpace, context.map, stack);
        }

        if (UIBaseMenu.shouldRenderAxes() && context.entityGizmo)
        {
            renderEntityGizmo(defaultMatrix, context.map, stack);
        }

        if (!relative && context.map == null && opacity > 0F && context.shadowRadius > 0F && form.visible.get())
        {
            /* Skip the shadow when the form is hidden (form.visible, animatable via keyframes): the form
             * itself renders nothing then - see FormRenderer.render - so its shadow must vanish too.
             * The animated value is live here, applied to form.visible in startRenderFrame this frame.
             *
             * Place the shadow under the replay's perceived position: shift the actual shadow position
             * by how far the model (form transform + anchor-bone root motion) has moved from rest,
             * mapped from form-local into world axes via the render target. Moving the position itself
             * (not just translating the quad) makes the shadow's ground projection and shading match. */
            double shadowX = position.x;
            double shadowY = position.y;
            double shadowZ = position.z;

            FormRenderer renderer = FormUtilsClient.getRenderer(FormUtils.getRoot(form));

            if (renderer != null && !BBSRendering.isIrisShadowPass() && context.replay != null && context.replay.shadowFollow.get())
            {
                Vector3f displacement = renderer.getShadowDisplacement(entity, transition);

                if (displacement != null)
                {
                    target.transformDirection(displacement);

                    shadowX += displacement.x;
                    shadowY += displacement.y;
                    shadowZ += displacement.z;
                }

                /* Extra world-space nudge to seat the shadow on the model's real floor (added after the
                 * form-local displacement is mapped to world, so it stays vertical regardless of facing). */
                Point offset = context.replay.shadowOffset.get();

                shadowX += offset.x;
                shadowY += offset.y;
                shadowZ += offset.z;
            }

            stack.push();
            stack.translate(shadowX - cx, shadowY - cy, shadowZ - cz);

            ModelBlockEntityRenderer.renderShadow(context.consumers, stack, transition, shadowX, shadowY, shadowZ, 0F, 0F, 0F, context.shadowRadius, opacity);

            stack.pop();
        }

        if (!relative && !context.nameTag.isEmpty() && context.map == null)
        {
            stack.push();
            stack.translate(position.x - cx, position.y - cy, position.z - cz);

            renderNameTag(entity, Text.literal(StringUtils.processColoredText(context.nameTag)), stack, context.consumers, light);

            stack.pop();
        }

        RenderSystem.enableDepthTest();
    }

    private static void renderAxes(String bone, TransformSpace space, StencilMap stencilMap, Form form, IEntity entity, float transition, MatrixStack stack)
    {
        String mapKey = bone;
        Form root = FormUtils.getRoot(form);
        MatrixCache map = FrameMatrixCache.collect(FormUtilsClient.getRenderer(root), entity, transition);
        Matrix4f matrix = space == TransformSpace.LOCAL ? map.get(mapKey).matrix() : map.get(mapKey).origin();

        if (matrix != null)
        {
            if (space == TransformSpace.LOCAL) matrix = MatrixStackUtils.stripScale(matrix);
            else if (space == TransformSpace.WORLD) matrix = new Matrix4f().translation(matrix.getTranslation(new Vector3f()));

            stack.push();
            MatrixStackUtils.multiply(stack, matrix);

            if (stencilMap == null)
            {
                Gizmo.INSTANCE.captureVisual(stack);
            }
            else
            {
                Gizmo.INSTANCE.renderStencil(stack, stencilMap);
            }

            RenderSystem.enableDepthTest();
            stack.pop();
        }
    }

    private static void renderPreviewAxes(String bone, TransformSpace space, Form form, IEntity entity, float transition, MatrixStack stack)
    {
        String mapKey = bone;
        Form root = FormUtils.getRoot(form);
        MatrixCache map = FrameMatrixCache.collect(FormUtilsClient.getRenderer(root), entity, transition);
        MatrixCacheEntry entry = map.get(mapKey);

        if (entry == null)
        {
            return;
        }

        Matrix4f matrix = space == TransformSpace.LOCAL ? entry.matrix() : entry.origin();

        if (matrix == null)
        {
            return;
        }

        if (space == TransformSpace.LOCAL) matrix = MatrixStackUtils.stripScale(matrix);
        else if (space == TransformSpace.WORLD) matrix = new Matrix4f().translation(matrix.getTranslation(new Vector3f()));

        stack.push();
        MatrixStackUtils.multiply(stack, matrix);

        Vector3f cameraRelative = stack.peek().getPositionMatrix().getTranslation(new Vector3f());
        Matrix4f proj = RenderSystem.getProjectionMatrix();
        float yScale = CameraUtils.getVerticalProjectionScale(proj);
        float fov = proj.m33() == 0 ? (float) (2.0 * Math.atan(1.0 / yScale)) : BBSSettings.getFov();
        float distanceScale = BBSSettings.getAxesDistanceScale(cameraRelative.length(), fov);

        stack.scale(distanceScale, distanceScale, distanceScale);
        Draw.coolerAxes(stack, 0.25F, 0.008F);

        RenderSystem.enableDepthTest();
        stack.pop();
    }

    private static void renderAnchorGizmo(IntObjectMap<IEntity> entities, Anchor anchor, Matrix4f full, Matrix4f defaultMatrix, double cx, double cy, double cz, float transition, TransformSpace space, StencilMap stencilMap, MatrixStack stack)
    {
        if (anchor == null || full == null)
        {
            return;
        }

        Matrix4f matrix;

        if (space == TransformSpace.WORLD)
        {
            matrix = new Matrix4f().translation(full.getTranslation(new Vector3f()));
        }
        else if (space == TransformSpace.PARENT)
        {
            Matrix4f parent = getEntityMatrix(entities, cx, cy, cz, anchor, defaultMatrix, transition, 0, true);

            matrix = MatrixStackUtils.stripScale(parent);
            matrix.setTranslation(full.getTranslation(new Vector3f()));
        }
        else
        {
            matrix = MatrixStackUtils.stripScale(full);
        }

        stack.push();
        MatrixStackUtils.multiply(stack, matrix);

        if (stencilMap == null)
        {
            Gizmo.INSTANCE.captureVisual(stack);
        }
        else
        {
            Gizmo.INSTANCE.renderStencil(stack, stencilMap);
        }

        RenderSystem.enableDepthTest();
        stack.pop();
    }

    private static void renderEntityGizmo(Matrix4f defaultMatrix, StencilMap stencilMap, MatrixStack stack)
    {
        if (defaultMatrix == null)
        {
            return;
        }

        Matrix4f matrix = new Matrix4f().translation(defaultMatrix.getTranslation(new Vector3f()));

        stack.push();
        MatrixStackUtils.multiply(stack, matrix);

        if (stencilMap == null)
        {
            Gizmo.INSTANCE.captureVisual(stack);
        }
        else
        {
            Gizmo.INSTANCE.renderStencil(stack, stencilMap);
        }

        RenderSystem.enableDepthTest();
        stack.pop();
    }

    public static Pair<Matrix4f, Float> getTotalMatrix(IntObjectMap<IEntity> entities, Anchor value, Matrix4f defaultMatrix, double cx, double cy, double cz, float transition, int i)
    {
        return getTotalMatrix(entities, value, defaultMatrix, cx, cy, cz, transition, i, false);
    }

    public static Pair<Matrix4f, Float> getTotalMatrix(IntObjectMap<IEntity> entities, Anchor value, Matrix4f defaultMatrix, double cx, double cy, double cz, float transition, int i, boolean fullMatrix)
    {
        if (value == null)
        {
            return new Pair<>(null, 1F);
        }

        if (i > 5)
        {
            return new Pair<>(defaultMatrix, 1F);
        }

        boolean same = value.previous == null || Objects.equals(value, value.previous);
        boolean only = value.x <= 0F && value.previous != null;
        Pair<Matrix4f, Float> result = new Pair<>(null, 1F);

        if (same || only)
        {
            Anchor anchor = same ? value : value.previous;
            Matrix4f matrix = getEntityMatrix(entities, cx, cy, cz, anchor, defaultMatrix, transition, i, fullMatrix);

            matrix = applyAnchorTransform(matrix, anchor);

            if (matrix != defaultMatrix)
            {
                result.a = matrix;
                result.b = 0F;
            }
        }
        else
        {
            Matrix4f matrix = getEntityMatrix(entities, cx, cy, cz, value, defaultMatrix, transition, i, fullMatrix);
            Matrix4f lastMatrix = getEntityMatrix(entities, cx, cy, cz, value.previous, defaultMatrix, transition, i, fullMatrix);

            matrix = applyAnchorTransform(matrix, value);
            lastMatrix = applyAnchorTransform(lastMatrix, value.previous);

            result.a = value.x >= 1F ? matrix : Matrices.lerp(lastMatrix, matrix, value.x);

            if (value.isFadeOut()) result.b = value.x;
            else if (value.isFadeIn()) result.b = 1F - value.x;
            else result.b = 0F;
        }

        return result;
    }

    private static Matrix4f applyAnchorTransform(Matrix4f matrix, Anchor anchor)
    {
        if (matrix == null || anchor == null || anchor.transform.isDefault())
        {
            return matrix;
        }

        return matrix.mul(anchor.transform.createMatrix());
    }

    public static Matrix4f getEntityMatrix(IntObjectMap<IEntity> entities, double cameraX, double cameraY, double cameraZ, Anchor anchor, Matrix4f defaultMatrix, float transition, int i, boolean fullMatrix)
    {
        IEntity entity = entities.get(anchor.replay);

        if (entity != null)
        {
            Matrix4f basic = getMatrixForRenderWithRotation(entity, cameraX, cameraY, cameraZ, transition);
            Pair<Matrix4f, Float> totalMatrix = getTotalMatrix(entities, getAnchor(entity), basic, cameraX, cameraY, cameraZ, transition, i + 1, fullMatrix);

            if (totalMatrix.a != null)
            {
                basic = totalMatrix.a;
            }

            Form form = entity.getForm();

            if (form != null)
            {
                MatrixCache map = FrameMatrixCache.collect(FormUtilsClient.getRenderer(form), entity, transition);
                Matrix4f matrix = map.get(anchor.attachment).matrix();

                if (matrix != null)
                {
                    basic.mul(matrix);

                    if (!fullMatrix && anchor.scale)
                    {
                        Matrix3f mat = new Matrix3f();
                        Vector3f v = new Vector3f();
                        basic.get3x3(mat);

                        mat.getColumn(0, v); v.normalize(); mat.setColumn(0, v);
                        mat.getColumn(1, v); v.normalize(); mat.setColumn(1, v);
                        mat.getColumn(2, v); v.normalize(); mat.setColumn(2, v);

                        basic.set3x3(mat);
                    }

                    if (!fullMatrix && anchor.translate)
                    {
                        Vector3f t = new Vector3f();
                        basic.getTranslation(t);
                        basic.set(defaultMatrix);
                        basic.setTranslation(t);
                    }
                }

            }

            return basic;
        }

        return defaultMatrix;
    }

    public static Matrix4f getMatrixForRenderWithRotation(IEntity entity, double cameraX, double cameraY, double cameraZ, float tickDelta)
    {
        double x = Lerps.lerp(entity.getPrevX(), entity.getX(), tickDelta) - cameraX;
        double y = Lerps.lerp(entity.getPrevY(), entity.getY(), tickDelta) - cameraY;
        double z = Lerps.lerp(entity.getPrevZ(), entity.getZ(), tickDelta) - cameraZ;

        Matrix4f matrix = new Matrix4f();

        float bodyYaw = entity.getRenderBodyYaw(tickDelta);

        matrix.translate((float) x, (float) y, (float) z);
        matrix.rotateY(MathUtils.toRad(-bodyYaw));

        return matrix;
    }

    public static Matrix4f getBoneCompositeMatrix(IntObjectMap<IEntity> entities, IEntity entity, Replay replay, double cameraX, double cameraY, double cameraZ, float transition, String bonePath, boolean useBoneMatrix)
    {
        if (entity == null || entity.getForm() == null || bonePath == null)
        {
            return null;
        }

        Form root = FormUtils.getRoot(entity.getForm());
        MatrixCache map = FormUtilsClient.getRenderer(root).collectMatrices(entity, transition);
        MatrixCacheEntry entry = map.get(bonePath);
        Matrix4f bone = useBoneMatrix ? entry.matrix() : entry.origin();

        if (bone == null)
        {
            return null;
        }

        return getEntityCompositeMatrix(entities, entity, replay, cameraX, cameraY, cameraZ, transition).mul(bone);
    }

    /**
     * The matrix the entity's form renders under (position, body yaw and the replay's anchor,
     * camera-relative), which the form's own bone matrices are composed onto.
     */
    public static Matrix4f getEntityCompositeMatrix(IntObjectMap<IEntity> entities, IEntity entity, Replay replay, double cameraX, double cameraY, double cameraZ, float transition)
    {
        boolean relative = replay != null && replay.relative.get();

        double cx = cameraX;
        double cy = cameraY;
        double cz = cameraZ;

        if (relative && replay != null)
        {
            Vector3d anchor = getCameraRelativeAnchor(replay);

            cx = anchor.x;
            cy = anchor.y;
            cz = anchor.z;
        }

        Matrix4f defaultMatrix = getMatrixForRenderWithRotation(entity, cx, cy, cz, transition);

        if (relative)
        {
            return defaultMatrix;
        }

        Pair<Matrix4f, Float> pair = getTotalMatrix(entities, replay == null ? getAnchor(entity) : replay.anchor.get(), defaultMatrix, cx, cy, cz, transition, 0);

        return pair.a != null ? new Matrix4f(pair.a) : defaultMatrix;
    }

    public static Matrix4f getGizmoAnchorCompositeMatrix(IntObjectMap<IEntity> entities, IEntity entity, Replay replay, double cameraX, double cameraY, double cameraZ, float transition)
    {
        if (entity == null)
        {
            return null;
        }

        boolean relative = replay != null && replay.relative.get();

        double cx = cameraX;
        double cy = cameraY;
        double cz = cameraZ;

        if (relative && replay != null)
        {
            Vector3d anchor = getCameraRelativeAnchor(replay);

            cx = anchor.x;
            cy = anchor.y;
            cz = anchor.z;
        }

        Matrix4f defaultMatrix = getMatrixForRenderWithRotation(entity, cx, cy, cz, transition);
        Matrix4f full = defaultMatrix;

        if (!relative)
        {
            Pair<Matrix4f, Float> pair = getTotalMatrix(entities, replay == null ? getAnchor(entity) : replay.anchor.get(), defaultMatrix, cx, cy, cz, transition, 0);

            full = pair.a != null ? pair.a : defaultMatrix;
        }

        return MatrixStackUtils.stripScale(full);
    }

    public static void renderNameTag(IEntity entity, Text text, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light)
    {
        boolean sneaking = !entity.isSneaking();
        float hitboxH = (float) entity.getPickingHitbox().h + 0.5F;

        matrices.push();
        matrices.translate(0F, hitboxH, 0F);
        matrices.multiply(MinecraftClient.getInstance().getEntityRenderDispatcher().getRotation());
        matrices.scale(0.025F, -0.025F, 0.025F);

        Matrix4f matrix4f = matrices.peek().getPositionMatrix();
        TextRenderer textRenderer = MinecraftClient.getInstance().textRenderer;
        CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();

        float opacity = MinecraftClient.getInstance().options.getTextBackgroundOpacity(0.25F);
        int background = (int) (opacity * 255F) << 24;
        float h = (float) (-textRenderer.getWidth(text) / 2);

        RenderSystem.disableCull();

        textRenderer.draw(text, h, 0, 0x20ffffff, false, matrix4f, consumers, sneaking ? TextRenderer.TextLayerType.SEE_THROUGH : TextRenderer.TextLayerType.NORMAL, background, light);

        if (sneaking)
        {
            textRenderer.draw(text, h, 0, -1, false, matrix4f, consumers, TextRenderer.TextLayerType.NORMAL, 0, light);
        }

        consumers.draw();

        RenderSystem.enableCull();

        matrices.pop();
    }

    /* Film controller */

    public BaseFilmController(Film film)
    {
        this.film = film;
    }

    public IntObjectMap<IEntity> getEntities()
    {
        return this.entities;
    }

    public void togglePause()
    {
        this.paused = !this.paused;
    }

    public void createEntities()
    {
        this.entities.clear();

        if (this.film == null)
        {
            return;
        }

        int i = 0;

        for (Replay replay : this.film.replays.getList())
        {
            if (replay.enabled.get())
            {
                World world = MinecraftClient.getInstance().world;
                IEntity entity = new ReplayEntity(world, replay);
                int ticks = replay.getTick(this.getTick());

                entity.setForm(this.getEntityForm(replay));

                if (replay.isEnabled(this.getTick()))
                {
                    replay.props.apply(ticks, entity);
                }

                entity.setPrevX(entity.getX());
                entity.setPrevY(entity.getY());
                entity.setPrevZ(entity.getZ());

                entity.setPrevYaw(entity.getYaw());
                entity.setPrevHeadYaw(entity.getHeadYaw());
                entity.setPrevPitch(entity.getPitch());
                entity.setPrevBodyYaw(entity.getBodyYaw());

                this.entities.put(i, entity);
            }

            i += 1;
        }
    }

    protected Form getEntityForm(Replay replay)
    {
        return FormUtils.copy(replay.form.get());
    }

    public abstract Map<String, Integer> getActors();

    public abstract int getTick();

    public boolean hasFinished()
    {
        return false;
    }

    public void update()
    {
        this.updateEntities(this.getTick());
    }

    protected void updateEntities(int ticks)
    {
        for (Map.Entry<Integer, IEntity> entry : this.entities.entrySet())
        {
            int i = entry.getKey();
            IEntity entity = entry.getValue();
            List<Replay> replays = this.film.replays.getList();
            Replay replay = CollectionUtils.getSafe(replays, i);

            if (replay == null || !replay.isEnabled(ticks) || !this.canUpdate(i, replay, entity, UpdateMode.UPDATE))
            {
                continue;
            }

            if (replay != null)
            {
                int replayTick = replay.getTick(ticks);

                this.updateEntityAndForm(entity, replayTick);
                this.applyReplay(replay, ticks, entity);

                Map<String, Integer> actors = this.getActors();

                if (actors == null || !actors.containsKey(replay.getId()))
                {
                    this.spawnSprintingParticles(replay, entity);
                }

                if (actors != null)
                {
                    Integer entityId = actors.get(replay.getId());

                    if (entityId != null)
                    {
                        Entity anEntity = MinecraftClient.getInstance().world.getEntityById(entityId);

                        if (anEntity instanceof ActorEntity actor)
                        {
                            /* Force synchronize entity angles */
                            actor.setYaw(replay.props.headYaw.evaluateAt(replayTick).floatValue());
                            actor.setHeadYaw(replay.props.headYaw.evaluateAt(replayTick).floatValue());
                            actor.setBodyYaw(replay.props.bodyYaw.evaluateAt(replayTick).floatValue());
                            actor.setPitch(replay.props.pitch.evaluateAt(replayTick).floatValue());
                            replay.applyClientActions(ticks, new MCEntity(anEntity), this.film);
                        }
                        else if (anEntity instanceof PlayerEntity player)
                        {
                            double x = replay.props.x.evaluateAt(replayTick);
                            double y = replay.props.y.evaluateAt(replayTick);
                            double z = replay.props.z.evaluateAt(replayTick);
                            double prevX = replay.props.x.evaluateAt(replayTick - 1);
                            double prevY = replay.props.y.evaluateAt(replayTick - 1);
                            double prevZ = replay.props.z.evaluateAt(replayTick - 1);

                            player.setVelocity(x - prevX, y - prevY, z - prevZ);
                        }
                    }
                }
            }
        }
    }

    public void updateEndWorld()
    {
        int ticks = this.getTick();

        for (Map.Entry<Integer, IEntity> entry : this.entities.entrySet())
        {
            int i = entry.getKey();
            IEntity entity = entry.getValue();
            List<Replay> replays = this.film.replays.getList();
            Replay replay = CollectionUtils.getSafe(replays, i);

            if (replay == null || !replay.isEnabled(ticks) || !this.canUpdate(i, replay, entity, UpdateMode.UPDATE))
            {
                continue;
            }

            if (replay != null)
            {
                int replayTick = replay.getTick(ticks);

                Map<String, Integer> actors = this.getActors();

                if (actors != null)
                {
                    Integer entityId = actors.get(replay.getId());

                    if (entityId != null)
                    {
                        Entity anEntity = MinecraftClient.getInstance().world.getEntityById(entityId);

                        if (anEntity instanceof PlayerEntity player)
                        {
                            Point relative = this.film.relativeCoordinates.get();
                            double x = replay.props.x.evaluateAt(replayTick) + relative.x;
                            double y = replay.props.y.evaluateAt(replayTick) + relative.y;
                            double z = replay.props.z.evaluateAt(replayTick) + relative.z;
                            boolean sneaking = replay.props.sneaking.evaluateAt(replayTick) > 0;
                            boolean grounded = replay.props.grounded.evaluateAt(replayTick) > 0;

                            Vec3d pos = player.getPos();

                            player.move(MovementType.SELF, new Vec3d(x - pos.x, y - pos.y, z - pos.z));
                            player.setPosition(x, y, z);

                            player.setSneaking(sneaking);
                            player.setOnGround(grounded);

                            float dx = (float) (player.getX() - player.prevX);
                            float dz = (float) (player.getZ() - player.prevZ);
                            float stride = grounded ? Math.min(0.1F, (float) Math.sqrt(dx * dx + dz * dz)) : 0F;

                            player.strideDistance = player.prevStrideDistance + (stride - player.prevStrideDistance) * 0.4F;

                            if (player instanceof ClientPlayerEntityAccessor accessor)
                            {
                                accessor.bbs$setIsSneakingPose(sneaking);
                            }

                            if (player instanceof ClientPlayerEntity playerEntity)
                            {
                                playerEntity.input.sneaking = sneaking;

                                EntityPose pose = playerEntity.getPose();

                                if (sneaking && pose == EntityPose.STANDING)
                                {
                                    playerEntity.setPose(EntityPose.CROUCHING);
                                }
                                else if (!sneaking && pose == EntityPose.CROUCHING)
                                {
                                    playerEntity.setPose(EntityPose.STANDING);
                                }
                            }

                            player.fallDistance = replay.props.fall.evaluateAt(replayTick).floatValue();
                        }
                    }
                }
            }
        }
    }

    protected void updateEntityAndForm(IEntity entity, int tick)
    {
        entity.update();

        if (entity.getForm() != null)
        {
            entity.getForm().update(entity);
        }
    }

    /**
     * Port of vanilla's Entity.spawnSprintingParticles() for replays without an actor entity.
     * Motion comes from the position delta, because a paused or scrubbed film keeps prev = current.
     */
    protected void spawnSprintingParticles(Replay replay, IEntity entity)
    {
        World world = entity.getWorld();

        if (world == null || replay.actor.get() || entity.getForm() == null || !entity.isSprinting() || entity.isSneaking())
        {
            return;
        }

        double dx = entity.getX() - entity.getPrevX();
        double dz = entity.getZ() - entity.getPrevZ();
        double step = dx * dx + dz * dz;

        if (step < 0.00001D || step > MAX_SPRINT_STEP * MAX_SPRINT_STEP)
        {
            return;
        }

        BlockPos feet = BlockPos.ofFloored(entity.getX(), entity.getY(), entity.getZ());
        BlockPos landing = BlockPos.ofFloored(entity.getX(), entity.getY() - 0.2D, entity.getZ());
        BlockState state = world.getBlockState(landing);

        if (!world.getFluidState(feet).isEmpty() || state.getRenderType() == BlockRenderType.INVISIBLE)
        {
            return;
        }

        Form form = entity.getForm();
        double width = form.hitbox.get() ? form.hitboxWidth.get() : 0.6D;
        double x = entity.getX() + (world.random.nextDouble() - 0.5D) * width;
        double z = entity.getZ() + (world.random.nextDouble() - 0.5D) * width;

        world.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, state), x, entity.getY() + 0.1D, z, dx * -4D, 1.5D, dz * -4D);
    }

    protected void applyReplay(Replay replay, int ticks, IEntity entity)
    {
        replay.props.apply(replay.getTick(ticks), entity);
        replay.applyClientActions(ticks, entity, this.film);
    }

    public void startRenderFrame(float transition)
    {
        for (Map.Entry<Integer, IEntity> entry : this.entities.entrySet())
        {
            int i = entry.getKey();
            IEntity entity = entry.getValue();
            Replay replay = this.film.replays.getList().get(i);

            float delta = this.getTransition(entity, transition);
            float filmTick = this.getTick() + delta;
            boolean enabled = replay.isEnabled(filmTick);

            this.updateActorVisibility(replay, enabled);

            if (!enabled || !this.canUpdate(i, replay, entity, UpdateMode.PROPERTIES))
            {
                continue;
            }

            int tick = replay.getTick(this.getTick());

            Form form1 = entity.getForm();
            replay.applyAnimation(form1, filmTick);
            this.applyTargetOverrides(replay, form1, tick + delta, delta);

            Map<String, Integer> actors = this.getActors();

            if (actors != null)
            {
                Integer entityId = actors.get(replay.getId());

                if (entityId != null)
                {
                    Entity anEntity = MinecraftClient.getInstance().world.getEntityById(entityId);

                    if (anEntity instanceof ActorEntity actor)
                    {
                        Form form = actor.getForm();
                        replay.applyAnimation(form, filmTick);
                        this.applyTargetOverrides(replay, form, tick + delta, delta);
                        actor.setNameTag(replay.relative.get() ? "" : replay.nameTag.get());
                    }
                    else if (anEntity instanceof PlayerEntity player)
                    {
                        Morph morph = Morph.getMorph(player);

                        if (morph != null)
                        {
                            Form form = morph.getForm();
                            replay.applyAnimation(form, filmTick);
                            this.applyTargetOverrides(replay, form, tick + delta, delta);
                        }

                        float yawHead = replay.props.headYaw.evaluateAt(tick + delta).floatValue();
                        float yawBody = replay.props.bodyYaw.evaluateAt(tick + delta).floatValue();
                        float pitch = replay.props.pitch.evaluateAt(tick + delta).floatValue();

                        player.setYaw(yawHead);
                        player.setHeadYaw(yawHead);
                        player.setPitch(pitch);
                        player.setBodyYaw(yawBody);
                        player.prevYaw = yawHead;
                        player.prevHeadYaw = yawHead;
                        player.prevPitch = pitch;
                        player.prevBodyYaw = yawBody;
                    }
                }
            }
        }
    }

    private void updateActorVisibility(Replay replay, boolean enabled)
    {
        Map<String, Integer> actors = this.getActors();

        if (actors == null)
        {
            return;
        }

        Integer entityId = actors.get(replay.getId());

        if (entityId != null && MinecraftClient.getInstance().world.getEntityById(entityId) instanceof ActorEntity actor)
        {
            actor.setInvisible(!enabled);
        }
    }

    public void update(Replay replay, Form root, float tick, float transition)
    {
        if (!replay.isEnabled(tick))
        {
            return;
        }

        replay.applyAnimation(root, tick);
        this.applyTargetOverrides(replay, root, replay.getTick(tick), transition);
    }

    private void applyTargetOverrides(Replay replay, Form root, float tick, float transition)
    {
        if (replay == null || root == null)
        {
            return;
        }

        this.clearTargetOverrides(root);
        this.applyFormTargetOverrides(root, tick, transition);
    }

    private void applyFormTargetOverrides(Form form, float tick, float transition)
    {
        if (form instanceof ModelForm modelForm)
        {
            if (modelForm.ikControls.getRuntimeValue() != null)
            {
                IKControls controls = modelForm.ikControls.get();

                for (Map.Entry<String, IKControl> entry : controls.controls.entrySet())
                {
                    modelForm.ikControlOverrides.computeIfAbsent(entry.getKey(), (k) -> new IKControl()).copy(entry.getValue());
                }
            }

            if (modelForm.physicsControls.getRuntimeValue() != null)
            {
                PhysicsControls controls = modelForm.physicsControls.get();

                for (Map.Entry<String, PhysicsControl> entry : controls.controls.entrySet())
                {
                    modelForm.physicsControlOverrides.computeIfAbsent(entry.getKey(), (k) -> new PhysicsControl()).copy(entry.getValue());
                }
            }

            if (modelForm.windControl.getRuntimeValue() != null)
            {
                if (modelForm.windControlOverride == null)
                {
                    modelForm.windControlOverride = new WindControl();
                }

                modelForm.windControlOverride.copy(modelForm.windControl.get());
            }

            for (ValueAnchor target : modelForm.ikTargets.getAnchors())
            {
                this.applyOverride(modelForm, target, tick, transition, TargetKind.IK);
            }

            for (ValueAnchor target : modelForm.poleTargets.getAnchors())
            {
                this.applyOverride(modelForm, target, tick, transition, TargetKind.POLE);
            }

            for (ValueAnchor target : modelForm.physicsTargets.getAnchors())
            {
                this.applyPhysicsTarget(modelForm, target, tick, transition);
            }
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            Form child = part.getForm();

            if (child != null)
            {
                this.applyFormTargetOverrides(child, tick, transition);
            }
        }
    }

    private void applyOverride(ModelForm modelForm, ValueAnchor target, float tick, float transition, TargetKind kind)
    {
        if (target.getRuntimeValue() == null)
        {
            return;
        }

        Anchor anchor = target.get();

        if (anchor == null)
        {
            return;
        }

        String targetId = target.getId();
        Map<String, Vector3f> overrides = switch (kind)
        {
            case IK -> modelForm.ikTargetOverrides;
            case POLE -> modelForm.poleTargetOverrides;
        };
        Map<String, Float> weights = switch (kind)
        {
            case IK -> modelForm.ikTargetWeights;
            case POLE -> modelForm.poleTargetWeights;
        };

        Anchor resolve;
        float weight;

        if (anchor.previous != null && anchor.isFadeIn())
        {
            resolve = anchor.copy();
            weight = anchor.x;
        }
        else if (anchor.previous != null && anchor.isFadeOut())
        {
            resolve = anchor.previous;
            weight = 1F - anchor.x;
        }
        else
        {
            resolve = anchor;
            weight = 1F;
        }

        if (weight <= 0F || resolve.replay == Anchor.NO_ATTACHMENT || this.entities.get(resolve.replay) == null)
        {
            return;
        }

        Pair<Matrix4f, Float> matrix = getTotalMatrix(this.entities, resolve, IDENTITY, 0D, 0D, 0D, transition, 0, true);
        Matrix4f resolved = matrix.a != null ? matrix.a : IDENTITY;
        Vector3f position = resolved.getTranslation(TEMP_VECTOR);

        overrides.computeIfAbsent(targetId, (k) -> new Vector3f()).set(position);
        weights.put(targetId, weight);
    }

    private void applyPhysicsTarget(ModelForm modelForm, ValueAnchor target, float tick, float transition)
    {
        if (target.getRuntimeValue() == null)
        {
            return;
        }

        Anchor anchor = target.get();

        if (anchor == null)
        {
            return;
        }

        String rootBone = target.getId();

        /* Pick the bound side and how present it is. Fade in/out blends to/from "no target"; a straight switch
         * between two real targets keeps the anchor's own lerp at full weight. */
        Anchor resolve;
        float weight;

        if (anchor.previous != null && anchor.isFadeIn())
        {
            resolve = anchor.copy();
            weight = anchor.x;
        }
        else if (anchor.previous != null && anchor.isFadeOut())
        {
            resolve = anchor.previous;
            weight = 1F - anchor.x;
        }
        else
        {
            resolve = anchor;
            weight = 1F;
        }

        if (weight <= 0F || resolve.replay == Anchor.NO_ATTACHMENT || this.entities.get(resolve.replay) == null)
        {
            return;
        }

        Pair<Matrix4f, Float> matrix = getTotalMatrix(this.entities, resolve, IDENTITY, 0D, 0D, 0D, transition, 0, true);
        Matrix4f resolved = matrix.a != null ? matrix.a : IDENTITY;
        Vector3f position = resolved.getTranslation(TEMP_VECTOR);

        modelForm.physicsTargetOverrides.computeIfAbsent(rootBone, (k) -> new Vector3f()).set(position);
        modelForm.physicsTargetWeights.put(rootBone, weight);
    }

    private void clearTargetOverrides(Form form)
    {
        if (form instanceof ModelForm modelForm)
        {
            modelForm.ikTargetOverrides.clear();
            modelForm.poleTargetOverrides.clear();
            modelForm.ikTargetWeights.clear();
            modelForm.poleTargetWeights.clear();
            modelForm.ikControlOverrides.clear();
            modelForm.physicsTargetOverrides.clear();
            modelForm.physicsTargetWeights.clear();
            modelForm.physicsControlOverrides.clear();
            modelForm.windControlOverride = null;
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            Form child = part.getForm();

            if (child != null)
            {
                this.clearTargetOverrides(child);
            }
        }
    }

    protected float getTransition(IEntity entity, float transition)
    {
        return this.paused ? 0F : transition;
    }

    protected boolean canUpdate(int i, Replay replay, IEntity entity, UpdateMode updateMode)
    {
        if (this.paused && (updateMode == UpdateMode.UPDATE))
        {
            return false;
        }

        return i != this.exception;
    }

    public void render(WorldRenderContext context)
    {
        RenderSystem.enableDepthTest();

        FrameMatrixCache.begin();

        /* The Iris shadow pass has no late pass, so late replays still cast shadows */
        boolean deferLate = !BBSRendering.isIrisShadowPass();

        try
        {
            for (Map.Entry<Integer, IEntity> entry : this.entities.entrySet())
            {
                int i = entry.getKey();
                IEntity entity = entry.getValue();
                Replay replay = this.film.replays.getList().get(i);

                if (!replay.isEnabled(this.getTick() + this.getTransition(entity, context.tickCounter().getTickDelta(false))) || !this.canUpdate(i, replay, entity, UpdateMode.RENDER))
                {
                    continue;
                }

                if (deferLate && replay.renderLate.get())
                {
                    LATE_RENDERS.add((late) -> this.renderEntity(late, replay, entity));
                }
                else
                {
                    this.renderEntity(context, replay, entity);
                }
            }
        }
        finally
        {
            FrameMatrixCache.end();
        }
    }

    protected void renderEntity(WorldRenderContext context, Replay replay, IEntity entity)
    {
        if (!replay.actor.get())
        {
            FilmControllerContext filmContext = getFilmControllerContext(context, replay, entity);

            filmContext.transition = getTransition(entity, context.tickCounter().getTickDelta(false));

            renderEntity(filmContext);
        }
    }

    protected FilmControllerContext getFilmControllerContext(WorldRenderContext context, Replay replay, IEntity entity)
    {
        return FilmControllerContext.instance
            .setup(this.entities, entity, replay, context)
            .shadow(replay.shadow.get(), replay.shadowSize.get())
            .nameTag(replay.nameTag.get())
            .relative(replay.relative.get());
    }

    public void shutdown()
    {}

    private class ReplayEntity extends StubEntity
    {
        private final Replay replay;

        public ReplayEntity(World world, Replay replay)
        {
            super(world);

            this.replay = replay;
        }

        @Override
        public boolean isVisible(float transition)
        {
            BaseFilmController controller = BaseFilmController.this;

            return this.replay.isEnabled(controller.getTick() + controller.getTransition(this, transition));
        }
    }

    public static enum UpdateMode
    {
        UPDATE, RENDER, PROPERTIES;
    }

    private enum TargetKind
    {
        IK, POLE
    }
}
