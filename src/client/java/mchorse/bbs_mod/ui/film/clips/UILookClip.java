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
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.RayTracing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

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

        /* Ray-trace "look at" actions sit on each block field's own context menu (next to
         * that field's keyframe-track actions) rather than on the block section as a whole */
        for (UITrackpad field : block)
        {
            field.context((menu) ->
            {
                menu.action(Icons.VISIBLE, UIKeys.CAMERA_PANELS_CONTEXT_LOOK_COORDS, () -> this.rayTrace(false));
                menu.action(Icons.BLOCK, UIKeys.CAMERA_PANELS_CONTEXT_LOOK_BLOCK, () -> this.rayTrace(true));
            });
        }

        this.relative = new UIToggle(UIKeys.CAMERA_PANELS_RELATIVE, false, (b) -> this.clip.relative.set(b.getValue()));
        this.relative.tooltip(UIKeys.CAMERA_PANELS_RELATIVE_TOOLTIP);

        this.atBlock = new UIToggle(UIKeys.CAMERA_PANELS_AT_BLOCK, false, (b) -> this.clip.atBlock.set(b.getValue()));

        this.forward = new UIToggle(UIKeys.CAMERA_PANELS_FORWARD, false, (b) -> this.clip.forward.set(b.getValue()));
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

    @Override
    public void fillData()
    {
        super.fillData();

        Point offset = this.clip.offset.get();

        this.offsetX.setValue((float) offset.x);
        this.offsetY.setValue((float) offset.y);
        this.offsetZ.setValue((float) offset.z);

        Point block = this.clip.block.get();

        this.blockX.setValue((float) block.x);
        this.blockY.setValue((float) block.y);
        this.blockZ.setValue((float) block.z);

        this.relative.setValue(this.clip.relative.get());
        this.atBlock.setValue(this.clip.atBlock.get());
        this.forward.setValue(this.clip.forward.get());
    }

    private void rayTrace(boolean center)
    {
        Camera camera = this.editor.getWorldCamera();
        World world = MinecraftClient.getInstance().world;

        HitResult result = RayTracing.rayTraceEntity(world, camera, 128);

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
            this.fillData();
        }
        else if (!center && result instanceof EntityHitResult ehr && ehr.getType() != HitResult.Type.MISS)
        {
            Vec3d vec = ehr.getPos();

            UIFieldBinding.set(this.editor, this.clip.block.x, vec.x - relative.x);
            UIFieldBinding.set(this.editor, this.clip.block.y, vec.y - relative.y);
            UIFieldBinding.set(this.editor, this.clip.block.z, vec.z - relative.z);
            this.fillData();
        }
    }
}
