package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.graphics.OverlayTexture;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.ITickable;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.particles.ParticleScheme;
import mchorse.bbs_mod.particles.emitter.ParticleEmitter;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.Minecraft;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import net.minecraft.client.renderer.EntityRenderer;
import mchorse.bbs_mod.graphics.vertex.VertexFormat;
import mchorse.bbs_mod.graphics.vertex.VertexFormats;
import mchorse.bbs_mod.graphics.MatrixStack;
import net.minecraft.world.World;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3d;

import java.util.function.Supplier;

public class ParticleFormRenderer extends FormRenderer<ParticleForm> implements ITickable
{
    public static long lastUpdate = 0L;

    private ParticleEmitter emitter;
    private boolean checked;
    private boolean restart;
    private long lastParticleUpdate = lastUpdate;

    public ParticleFormRenderer(ParticleForm form)
    {
        super(form);
    }

    public ParticleEmitter getEmitter()
    {
        return this.emitter;
    }

    public void ensureEmitter(World world, float transition)
    {
        if (this.lastParticleUpdate < lastUpdate)
        {
            this.lastParticleUpdate = lastUpdate;
            this.checked = false;
        }

        if (!this.checked)
        {
            ParticleScheme scheme = BBSModClient.getParticles().load(this.form.effect.get());

            if (scheme != null)
            {
                this.emitter = new ParticleEmitter();
                this.emitter.setScheme(scheme);
                this.emitter.setWorld(world);
            }

            this.checked = true;
        }

        if (this.emitter != null && !BBSRendering.isShadowPass())
        {
            boolean lastPaused = this.emitter.paused;

            this.emitter.paused = this.form.paused.get();

            if (lastPaused != this.emitter.paused && !this.emitter.paused && this.emitter.age > 0 && !this.restart)
            {
                this.restart = true;
            }
        }
    }

    @Override
    public void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        this.ensureEmitter(Minecraft.getMinecraft().world, context.getTransition());

        ParticleEmitter emitter = this.emitter;

        if (emitter != null)
        {
            MatrixStack stack = context.batcher.getContext().getMatrices();
            int scale = (y2 - y1) / 2;

            stack.push();
            stack.translate((x2 + x1) / 2, (y2 + y1) / 2, 40);
            MatrixStackUtils.scaleStack(stack, scale, scale, scale);

            /* The film editor renders the same form in the world, where the next tick
             * spawns particles at the emitter's world position and rotation */
            Vector3d lastGlobal = new Vector3d(emitter.lastGlobal);
            Matrix3f rotation = new Matrix3f(emitter.rotation);

            this.updateTexture(context.getTransition());
            emitter.lastGlobal.set(0D, 0D, 0D);
            emitter.rotation.identity();
            emitter.renderUI(stack, context.getTransition());
            emitter.lastGlobal.set(lastGlobal);
            emitter.rotation.set(rotation);

            stack.pop();
        }
    }

    @Override
    public void render3D(FormRenderingContext context)
    {
        this.ensureEmitter(Minecraft.getMinecraft().world, context.transition);

        ParticleEmitter emitter = this.emitter;

        if (emitter != null && !BBSRendering.isShadowPass())
        {
            emitter.setUserVariables(
                this.form.user1.get(),
                this.form.user2.get(),
                this.form.user3.get(),
                this.form.user4.get(),
                this.form.user5.get(),
                this.form.user6.get()
            );

            this.updateTexture(context.getTransition());

            /* Block entity and entity renderers keep the camera view in the GL model-view, while
             * films and UI viewports keep it in the stack, so both are combined */
            Matrix4f view = RenderSystem.getModelViewMatrix();
            Matrix4f matrix = new Matrix4f(RenderSystem.getInverseViewRotationMatrix());

            matrix.mul(view).mul(context.stack.peek().getPositionMatrix());

            Vector3d translation = new Vector3d(matrix.getTranslation(Vectors.TEMP_3F));
            translation.add(context.camera.position.x, context.camera.position.y, context.camera.position.z);

            EntityRenderer entityRenderer = Minecraft.getMinecraft().entityRenderer;

            entityRenderer.enableLightmap();
            RenderSystem.setShaderTexture(1, OverlayTexture.getTexture());

            context.stack.push();
            context.stack.loadIdentity();
            context.stack.multiplyPositionMatrix(view.invert().mul(new Matrix4f(RenderSystem.getInverseViewRotationMatrix()).invert()));

            emitter.lastGlobal.set(translation);
            emitter.rotation.set(matrix);

            boolean shadersEnabled = BBSRendering.isShaderPackEnabled();

            VertexFormat format = shadersEnabled ? VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL : VertexFormats.POSITION_TEXTURE_COLOR_LIGHT;
            Supplier<ShaderProgram> shader = shadersEnabled
                ? this.getShader(context, BBSShaders::getRenderTypeEntityTranslucentProgram, BBSShaders::getPickerBillboardProgram)
                : this.getShader(context, BBSShaders::getParticleProgram, BBSShaders::getPickerParticlesProgram);

            emitter.setupCameraProperties(context.camera);
            emitter.render(format, shader, context.stack, context.overlay, context.getTransition());

            context.stack.pop();

            entityRenderer.disableLightmap();
            RenderSystem.setShaderTexture(1, 0);
        }
    }

    private void updateTexture(float transition)
    {
        if (this.emitter != null)
        {
            this.emitter.texture = this.form.texture.get();
        }
    }

    @Override
    public void tick(IEntity entity)
    {
        this.ensureEmitter(entity.getWorld(), 0F);

        if (this.emitter != null)
        {
            /* Rewind the emitter if it was paused and resumed in order to make
             * particle effects with once emitter */
            if (this.restart)
            {
                this.emitter.stop();
                this.emitter.start();

                this.restart = false;
            }

            this.emitter.update();
        }
    }
}