package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.WorldCamera;
import mchorse.bbs_mod.forms.ITickable;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.VanillaParticleForm;
import mchorse.bbs_mod.forms.forms.utils.ParticleSettings;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

public class VanillaParticleFormRenderer extends FormRenderer<VanillaParticleForm> implements ITickable
{
    public static final Link PARTICLE_PREVIEW = new Link("minecraft", "textures/particle/particles.png");

    private static final int PREVIEW_TEXTURE_INDEX = 48;

    private Vector3d pos = new Vector3d();
    private Vector3f vel = new Vector3f();
    private Matrix3f rot = new Matrix3f();
    private int tick;

    public VanillaParticleFormRenderer(VanillaParticleForm form)
    {
        super(form);
    }

    @Override
    protected void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        Texture texture = context.render.getTextures().getTexture(PARTICLE_PREVIEW);

        int size = Math.min(x2 - x1, y2 - y1) - 4;
        int x = (x1 + x2 - size) / 2;
        int y = (y1 + y2 - size) / 2;
        int u = PREVIEW_TEXTURE_INDEX % 16;
        int v = PREVIEW_TEXTURE_INDEX / 16;

        context.batcher.texturedBox(texture, Colors.WHITE, x, y, size, size, u, v, u + 1, v + 1, 16, 16);
    }

    @Override
    protected void render3D(FormRenderingContext context)
    {
        if (context.ui || context.modelRenderer || context.isPicking() || context.type == FormRenderType.ITEM_INVENTORY || BBSRendering.isShadowPass())
        {
            return;
        }

        WorldCamera camera = WorldCamera.get();
        Matrix4f matrix = new Matrix4f(camera.getInverseViewRotation());

        matrix.mul(RenderSystem.getModelViewMatrix()).mul(context.stack.peek().getPositionMatrix());

        this.pos.set(matrix.getTranslation(Vectors.TEMP_3F)).add(camera.getPos().x, camera.getPos().y, camera.getPos().z);
        this.vel.set(0F, 0F, 1F);
        this.rot.set(matrix).transform(this.vel);
    }

    @Override
    public void tick(IEntity entity)
    {
        World world = entity.getWorld();
        boolean paused = this.form.paused.get();
        Vector3f temp3f = new Vector3f();

        if (world != null && !paused)
        {
            float velocity = this.form.velocity.get();
            int count = this.form.count.get();
            int frequency = this.form.frequency.get();

            if (this.tick <= 0)
            {
                Matrix3f m = Matrices.TEMP_3F;
                Vector3f v = Vectors.TEMP_3F;
                ParticleSettings settings = this.form.settings.get();
                EnumParticleTypes effect = EnumParticleTypes.getByName(settings.particle.getPath());

                if (effect == null)
                {
                    effect = EnumParticleTypes.FLAME;
                }

                int[] arguments = new int[effect.getArgumentCount()];
                String[] values = settings.arguments.trim().split("\\s+");

                for (int i = 0; i < arguments.length && i < values.length; i++)
                {
                    try
                    {
                        arguments[i] = Integer.parseInt(values[i]);
                    }
                    catch (NumberFormatException ignored)
                    {}
                }

                for (int i = 0; i < count; i++)
                {
                    float velocityX = this.vel.x * velocity;
                    float velocityY = this.vel.y * velocity;
                    float velocityZ = this.vel.z * velocity;
                    float sh = MathUtils.toRad(this.form.scatteringYaw.get()) * (float) (Math.random() - 0.5D);
                    float sv = MathUtils.toRad(this.form.scatteringPitch.get()) * (float) (Math.random() - 0.5D);

                    m.identity()
                        .rotateY(sh)
                        .rotateX(sv)
                        .transform(v.set(velocityX, velocityY, velocityZ));

                    temp3f.set(
                        (Math.random() * 2F - 1F) * this.form.offsetX.get(),
                        (Math.random() * 2F - 1F) * this.form.offsetY.get(),
                        (Math.random() * 2F - 1F) * this.form.offsetZ.get()
                    );

                    if (this.form.local.get())
                    {
                        this.rot.transform(temp3f);
                    }

                    double x = this.pos.x + temp3f.x;
                    double y = this.pos.y + temp3f.y;
                    double z = this.pos.z + temp3f.z;

                    world.spawnParticle(effect, true, x, y, z, v.x, v.y, v.z, arguments);
                }

                this.tick = frequency;
            }

            this.tick -= 1;
        }
    }
}
