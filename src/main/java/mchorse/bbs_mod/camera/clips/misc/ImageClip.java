package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValueTransform;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.ArrayList;
import java.util.List;

public class ImageClip extends CameraClip
{
    public ValueLink texture = new ValueLink("texture", null);
    public ValueColor color = new ValueColor("color", Color.white());
    public ValueTransform transform = new ValueTransform("transform", new Transform());
    public ValueFloat anchorX = new ValueFloat("anchorX", 0.5F);
    public ValueFloat anchorY = new ValueFloat("anchorY", 0.5F);
    public ValueFloat windowX = new ValueFloat("windowX", 0.5F);
    public ValueFloat windowY = new ValueFloat("windowY", 0.5F);

    private Image image = new Image();

    public static List<Image> getImages(ClipContext context)
    {
        return context.clipData.get("images", ArrayList::new);
    }

    public ImageClip()
    {
        this.add(this.texture);
        this.add(this.color);
        this.add(this.transform);
        this.add(this.anchorX);
        this.add(this.anchorY);
        this.add(this.windowX);
        this.add(this.windowY);
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        float factor = this.envelope.factorEnabled(this.duration.get(), context.relativeTick + context.transition);
        int c = this.color.get().getARGBColor();
        int color = Colors.setA(c, factor * Colors.getA(c));

        this.image.update(
            this.texture.get(), color, this.transform.get(),
            this.anchorX.get(), this.anchorY.get(),
            this.windowX.get(), this.windowY.get()
        );

        getImages(context).add(this.image);
    }

    @Override
    protected Clip create()
    {
        return new ImageClip();
    }
}