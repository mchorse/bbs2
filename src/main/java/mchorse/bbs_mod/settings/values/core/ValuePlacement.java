package mchorse.bbs_mod.settings.values.core;

import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;

public class ValuePlacement extends ValueGroup
{
    public final ValueFloat windowX;
    public final ValueFloat windowY;
    public final ValueFloat anchorX;
    public final ValueFloat anchorY;
    public final ValueFloat offsetX;
    public final ValueFloat offsetY;
    public final ValueFloat scaleX;
    public final ValueFloat scaleY;
    public final ValueFloat rotation;
    public final ValueBoolean uniformScale;

    private final Placement placement = new Placement();

    public ValuePlacement(String id, Placement value)
    {
        super(id);

        this.windowX = new ValueFloat("windowX", value.windowX);
        this.windowY = new ValueFloat("windowY", value.windowY);
        this.anchorX = new ValueFloat("anchorX", value.anchorX);
        this.anchorY = new ValueFloat("anchorY", value.anchorY);
        this.offsetX = new ValueFloat("offsetX", value.offsetX);
        this.offsetY = new ValueFloat("offsetY", value.offsetY);
        this.scaleX = new ValueFloat("scaleX", value.scaleX);
        this.scaleY = new ValueFloat("scaleY", value.scaleY);
        this.rotation = new ValueFloat("rotation", value.rotation);
        this.uniformScale = new ValueBoolean("uniformScale", true);

        this.add(this.windowX);
        this.add(this.windowY);
        this.add(this.anchorX);
        this.add(this.anchorY);
        this.add(this.offsetX);
        this.add(this.offsetY);
        this.add(this.scaleX);
        this.add(this.scaleY);
        this.add(this.rotation);
        this.add(this.uniformScale);
    }

    public Placement get()
    {
        this.placement.windowX = this.windowX.get();
        this.placement.windowY = this.windowY.get();
        this.placement.anchorX = this.anchorX.get();
        this.placement.anchorY = this.anchorY.get();
        this.placement.offsetX = this.offsetX.get();
        this.placement.offsetY = this.offsetY.get();
        this.placement.scaleX = this.scaleX.get();
        this.placement.scaleY = this.uniformScale.get() ? this.placement.scaleX : this.scaleY.get();
        this.placement.rotation = this.rotation.get();

        return this.placement;
    }

    public Placement evaluateAt(float tick)
    {
        this.placement.windowX = this.windowX.evaluateAt(tick);
        this.placement.windowY = this.windowY.evaluateAt(tick);
        this.placement.anchorX = this.anchorX.evaluateAt(tick);
        this.placement.anchorY = this.anchorY.evaluateAt(tick);
        this.placement.offsetX = this.offsetX.evaluateAt(tick);
        this.placement.offsetY = this.offsetY.evaluateAt(tick);
        this.placement.scaleX = this.scaleX.evaluateAt(tick);
        this.placement.scaleY = this.uniformScale.evaluateAt(tick) ? this.placement.scaleX : this.scaleY.evaluateAt(tick);
        this.placement.rotation = this.rotation.evaluateAt(tick);

        return this.placement;
    }

    @Override
    public void fromData(BaseType data)
    {
        super.fromData(data);

        if (BaseType.isMap(data) && !data.asMap().has(this.uniformScale.getId()))
        {
            /* Data from before the toggle existed: keep separate axes only where they differ */
            this.uniformScale.fromData(this.uniformScale.getFactory().toData(this.scaleX.equals(this.scaleY)));
        }
    }
}
