package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.modifiers.LookClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.clips.widgets.UIValueGroup;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.RayTracing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

public class UILookClip extends UIClip<LookClip>
{
    public UIValueGroup block;

    public UILookClip(LookClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.block = new UIValueGroup(UIKeys.CAMERA_PANELS_BLOCK, this.editor,
            new ValueDouble[] {this.clip.x, this.clip.y, this.clip.z},
            new IKey[] {UIKeys.GENERAL_X, UIKeys.GENERAL_Y, UIKeys.GENERAL_Z});
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.block);
    }

    @Override
    public void editClip(Position position)
    {
        super.editClip(position);

        this.rayTrace(false, 0.5F, 0.5F);
    }

    @Override
    public void fillViewportContextMenu(ContextMenuManager menu, float u, float v)
    {
        menu.action(Icons.VISIBLE, UIKeys.CAMERA_PANELS_CONTEXT_LOOK_COORDS, () -> this.rayTrace(false, u, v));
        menu.action(Icons.BLOCK, UIKeys.CAMERA_PANELS_CONTEXT_LOOK_BLOCK, () -> this.rayTrace(true, u, v));
    }

    private void rayTrace(boolean center, float u, float v)
    {
        Camera camera = this.editor.getCamera();
        World world = MinecraftClient.getInstance().world;

        Vector3f direction = camera.getMouseDirectionNormalized(2F * u - 1F, 1F - 2F * v);
        HitResult result = RayTracing.rayTraceEntity(world, RayTracing.fromVector3d(camera.position), RayTracing.fromVector3f(direction), 128);
        Film film = this.editor.getFilm();
        Point relative = film == null ? Point.ZERO : film.relativeCoordinates.get();

        if (center && result instanceof BlockHitResult bhr && bhr.getType() != HitResult.Type.MISS)
        {
            BlockPos pos = bhr.getBlockPos();

            UIFieldBinding.set(this.editor, this.clip.x, pos.getX() + 0.5 - relative.x);
            UIFieldBinding.set(this.editor, this.clip.y, pos.getY() + 0.5 - relative.y);
            UIFieldBinding.set(this.editor, this.clip.z, pos.getZ() + 0.5 - relative.z);
        }
        else if (!center && result != null && result.getType() != HitResult.Type.MISS)
        {
            Vec3d vec = result.getPos();

            UIFieldBinding.set(this.editor, this.clip.x, vec.x - relative.x);
            UIFieldBinding.set(this.editor, this.clip.y, vec.y - relative.y);
            UIFieldBinding.set(this.editor, this.clip.z, vec.z - relative.z);
        }
    }
}
