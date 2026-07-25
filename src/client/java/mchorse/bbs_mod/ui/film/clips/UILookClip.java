package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.modifiers.LookClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.AnchorPickers;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.RayTracing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

public class UILookClip extends UIClip<LookClip>
{
    public UIButton selector;
    public UIToggle relative;
    public UITrackpad offsetX;
    public UITrackpad offsetY;
    public UITrackpad offsetZ;
    public UIToggle atBlock;
    public UITrackpad blockX;
    public UITrackpad blockY;
    public UITrackpad blockZ;
    public UIToggle forward;

    public UILookClip(LookClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.selector = new UIButton(UIKeys.CAMERA_PANELS_TARGET_TITLE, (b) ->
        {
            UIFilmPanel panel = this.getParent(UIFilmPanel.class);

            if (panel != null)
            {
                AnchorPickers.displayActors(this.getContext(), panel.getController().getEntities(), this.clip.selector.get(), (i) -> this.clip.selector.set(i));
            }
        });
        this.selector.tooltip(UIKeys.CAMERA_PANELS_TARGET_TOOLTIP);

        UITrackpad[] offset = UIFieldBinding.pointFields(this.editor, this.clip.offset);

        this.offsetX = offset[0];
        this.offsetY = offset[1];
        this.offsetZ = offset[2];

        UITrackpad[] block = UIFieldBinding.pointFields(this.editor, this.clip.block);

        this.blockX = block[0];
        this.blockY = block[1];
        this.blockZ = block[2];

        this.relative = this.view(new UIToggle(UIKeys.CAMERA_PANELS_RELATIVE, false, (b) -> this.clip.relative.set(b.getValue())), this.clip.relative);
        this.relative.tooltip(UIKeys.CAMERA_PANELS_RELATIVE_TOOLTIP);

        this.atBlock = this.view(new UIToggle(UIKeys.CAMERA_PANELS_AT_BLOCK, false, (b) -> this.clip.atBlock.set(b.getValue())), this.clip.atBlock);

        this.forward = this.view(new UIToggle(UIKeys.CAMERA_PANELS_FORWARD, false, (b) -> this.clip.forward.set(b.getValue())), this.clip.forward);
        this.forward.tooltip(UIKeys.CAMERA_PANELS_FORWARD_TOOLTIP);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_TARGET, this.selector, this.relative));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_OFFSET, this.offsetX, this.offsetY, this.offsetZ));
        this.panels.add(this.atBlock);

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_BLOCK, this.blockX, this.blockY, this.blockZ));
        this.panels.add(this.forward);
    }

    /**
     * The two ways of reading the look target out of the world sit on the viewport's
     * right-click menu: they are aimed with the camera, so they belong where the user is
     * aiming rather than on the block fields they happen to write into.
     */
    @Override
    public void fillViewportContextMenu(ContextMenuManager menu, float u, float v)
    {
        menu.action(Icons.VISIBLE, UIKeys.CAMERA_PANELS_CONTEXT_LOOK_COORDS, () -> this.rayTrace(false, u, v));
        menu.action(Icons.BLOCK, UIKeys.CAMERA_PANELS_CONTEXT_LOOK_BLOCK, () -> this.rayTrace(true, u, v));
    }

    /**
     * Cast a ray through the clicked point of the viewport and store what it hits — the
     * center of the block for a block hit, the exact point for an entity hit.
     */
    private void rayTrace(boolean center, float u, float v)
    {
        /* Not getWorldCamera(): only this one carries the frame's actual view and projection
         * (UIFilmPreview refreshes them from the panel's last render matrices), and it copies its
         * pose off the world camera anyway. The world camera's own matrices are left at identity,
         * which unprojects the cursor into a direction with no camera orientation in it at all. */
        Camera camera = this.editor.getCamera();
        World world = MinecraftClient.getInstance().world;

        /* Normalized viewport coordinates (top-left origin) to the NDC the camera ray expects */
        Vector3f direction = camera.getMouseDirectionNormalized(2F * u - 1F, 1F - 2F * v);
        HitResult result = RayTracing.rayTraceEntity(world, RayTracing.fromVector3d(camera.position), RayTracing.fromVector3f(direction), 128);

        /* The ray trace hits world coordinates, while the clip's target point is
         * stored relative to the film's relative coordinates */
        Film film = this.editor.getFilm();
        Point relative = film == null ? Point.ZERO : film.relativeCoordinates.get();

        if (center && result instanceof BlockHitResult bhr && bhr.getType() != HitResult.Type.MISS)
        {
            BlockPos pos = bhr.getBlockPos();

            /* Route through the auto-key choke point (keyframe at the playhead when the point is animated) */
            UIFieldBinding.set(this.editor, this.clip.block.x, pos.getX() + 0.5 - relative.x);
            UIFieldBinding.set(this.editor, this.clip.block.y, pos.getY() + 0.5 - relative.y);
            UIFieldBinding.set(this.editor, this.clip.block.z, pos.getZ() + 0.5 - relative.z);
        }
        else if (!center && result instanceof EntityHitResult ehr && ehr.getType() != HitResult.Type.MISS)
        {
            Vec3d vec = ehr.getPos();

            UIFieldBinding.set(this.editor, this.clip.block.x, vec.x - relative.x);
            UIFieldBinding.set(this.editor, this.clip.block.y, vec.y - relative.y);
            UIFieldBinding.set(this.editor, this.clip.block.z, vec.z - relative.z);
        }
    }
}
