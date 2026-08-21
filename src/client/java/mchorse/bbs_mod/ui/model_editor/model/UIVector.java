package mchorse.bbs_mod.ui.model_editor.model;

import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import org.joml.Vector3f;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Three trackpads editing a vector's components in place. Shared by the model
 * mode's element sections (group / cube / mesh) for their numeric vector rows.
 */
public class UIVector
{
    public final UIElement row;

    private final UITrackpad x;
    private final UITrackpad y;
    private final UITrackpad z;

    private Supplier<Vector3f> target;

    public UIVector(Runnable changed)
    {
        this.x = this.trackpad((v) -> this.get().x = v, changed);
        this.y = this.trackpad((v) -> this.get().y = v, changed);
        this.z = this.trackpad((v) -> this.get().z = v, changed);
        this.row = UI.row(this.x, this.y, this.z);
    }

    private UITrackpad trackpad(Consumer<Float> apply, Runnable changed)
    {
        UITrackpad trackpad = new UITrackpad((v) ->
        {
            if (this.target != null)
            {
                apply.accept(v.floatValue());
                changed.run();
            }
        });

        trackpad.increment(1D);

        return trackpad;
    }

    /** Set the drag/scroll increment on all three components. */
    public void increment(double increment)
    {
        this.x.increment(increment);
        this.y.increment(increment);
        this.z.increment(increment);
    }

    private Vector3f get()
    {
        return this.target.get();
    }

    public void bind(Supplier<Vector3f> target)
    {
        this.target = target;

        this.refresh();
    }

    /** Re-read the bound vector into the trackpads (e.g. after a gizmo edit). */
    public void refresh()
    {
        if (this.target == null)
        {
            return;
        }

        Vector3f vector = this.target.get();

        this.x.setValue(vector.x);
        this.y.setValue(vector.y);
        this.z.setValue(vector.z);
    }
}
