package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.clips.IPlaceableClip;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValuePlacement;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;

public class ImageClip extends CameraClip implements IPlaceableClip
{
    public ValueLink texture = new ValueLink("texture", null);
    public ValueColor color = new ValueColor("color", Color.white());
    public ValuePlacement placement = new ValuePlacement("placement", new Placement());
    public ValueBoolean fullscreen = new ValueBoolean("fullscreen", false);
    public ValueBoolean smooth = new ValueBoolean("smooth", true);

    private Image image = new Image();

    public ImageClip()
    {
        this.add(this.texture);
        this.add(this.color);
        this.add(this.placement);
        this.add(this.fullscreen);
        this.add(this.smooth);
    }

    @Override
    public ValuePlacement getPlacement()
    {
        return this.image.fullscreen ? null : this.placement;
    }

    @Override
    public OverlayBox getOverlayBox()
    {
        return this.image.box;
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        float factor = this.envelope.factorEnabled(this.duration.get(), context.relativeTick + context.transition);
        int c = this.color.get().getARGBColor();
        int color = Colors.setA(c, factor * Colors.getA(c));

        this.image.update(this.texture.get(), this.placement.get(), color, this.fullscreen.get(), this.smooth.get());

        Overlay.get(context).add(this.image);
    }

    @Override
    protected Clip create()
    {
        return new ImageClip();
    }
}
