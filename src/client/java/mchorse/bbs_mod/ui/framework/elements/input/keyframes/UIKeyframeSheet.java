package mchorse.bbs_mod.ui.framework.elements.input.keyframes;

import com.github.bsideup.jabel.Desugar;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.math.Operation;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public class UIKeyframeSheet extends UIKeyframeElement
{
    /* Meta data */
    public final String id;
    private Icon icon;

    public final KeyframeChannel channel;
    public final KeyframeSelection selection;
    public final BaseValueBasic property;
    public final boolean isBoneTrack;

    /** Set for sheets that have no backing form property (e.g. the IK controls track), so the editor can find the owning form. */
    public Form form;

    /** Extra label indent depth (e.g. a bone's depth in the model hierarchy), on top of any group nesting. */
    public int indent;
    public Supplier<Object> seed;

    /** A collapsible group within its section this sheet is nested in, null for none */
    public SubGroup subGroup;

    /**
     * Read-only keyframe channels from other animation layers, drawn dimmed on
     * this row as an onion-skin reference. They are never picked or edited (only
     * {@link #channel} is), so they stay out of selection and hit-testing.
     */
    public final List<KeyframeChannel> ghosts = new ArrayList<>();

    private static ShapeKeys addShapeKeys(ShapeKeys current, ShapeKeys edited, ShapeKeys original)
    {
        ShapeKeys result = current.copy();
        Set<String> keys = new HashSet<>(edited.shapeKeys.keySet());

        keys.addAll(original.shapeKeys.keySet());

        for (String key : keys)
        {
            float delta = edited.shapeKeys.getOrDefault(key, 0F) - original.shapeKeys.getOrDefault(key, 0F);

            if (delta != 0F)
            {
                result.shapeKeys.put(key, result.shapeKeys.getOrDefault(key, 0F) + delta);
            }
        }

        return result;
    }

    private static Transform addTransform(Transform current, Transform edited, Transform original)
    {
        Transform result = current.copy();

        for (int i = 0; i < Transform.COMPONENTS; i++)
        {
            float delta = edited.getComponent(i) - original.getComponent(i);

            if (delta != 0F)
            {
                result.setComponent(i, result.getComponent(i) + delta);
            }
        }

        if (
            result instanceof PoseTransform pose &&
            edited instanceof PoseTransform editedPose &&
            original instanceof PoseTransform originalPose
        ) {
            pose.fix = MathUtils.clamp(pose.fix + editedPose.fix - originalPose.fix, 0F, 1F);

            if (!editedPose.color.equals(originalPose.color))
            {
                pose.color.copy(editedPose.color);
            }

            if (editedPose.lighting != originalPose.lighting)
            {
                pose.lighting = Operation.equals(pose.lighting, 0F) ? 1F : 0F;
            }
        }

        return result;
    }

    public UIKeyframeSheet(int color, boolean separator, KeyframeChannel channel, BaseValueBasic property)
    {
        this(channel.getId(), IKey.constant(channel.getId()), color, separator, channel, property, false);
    }

    public UIKeyframeSheet(String id, IKey title, int color, boolean separator, KeyframeChannel channel, BaseValueBasic property)
    {
        this(id, title, color, separator, channel, property, false);
    }

    public UIKeyframeSheet(String id, IKey title, int color, boolean separator, KeyframeChannel channel, BaseValueBasic property, boolean isBoneTrack)
    {
        super(title, color);

        this.id = id;
        this.separator = separator;

        this.channel = channel;
        this.selection = new KeyframeSelection(channel);
        this.property = property;
        this.isBoneTrack = isBoneTrack;
    }

    public UIKeyframeSheet icon(Icon icon)
    {
        this.icon = icon;

        return this;
    }

    public UIKeyframeSheet form(Form form)
    {
        this.form = form;

        return this;
    }

    public UIKeyframeSheet indent(int indent)
    {
        this.indent = indent;

        return this;
    }

    public UIKeyframeSheet subGroup(SubGroup subGroup)
    {
        this.subGroup = subGroup;

        return this;
    }

    public UIKeyframeSheet seed(Supplier<Object> seed)
    {
        this.seed = seed;

        return this;
    }

    public Icon getIcon()
    {
        return this.icon;
    }

    public List<Integer> sort()
    {
        List<Keyframe> selected = this.selection.getSelected();
        List<Integer> lastSelection = new ArrayList<>(this.selection.getIndices());

        this.channel.sort();
        this.selection.clear();

        List keyframes = this.channel.getKeyframes();

        for (Keyframe keyframe : selected)
        {
            this.selection.add(keyframes.indexOf(keyframe));
        }

        return lastSelection;
    }

    public void addToSelection(Keyframe keyframe, boolean inserted)
    {
        int index = this.channel.getKeyframes().indexOf(keyframe);

        if (index < 0)
        {
            return;
        }

        if (inserted)
        {
            this.selection.shiftForInsert(index);
        }

        this.selection.add(index);
    }

    public void setTickBy(float diff, boolean dirty)
    {
        for (Keyframe keyframe : this.selection.getSelected())
        {
            keyframe.setTick(keyframe.getTick() + diff, dirty);
        }
    }

    public void setDuration(float duration)
    {
        this.setDuration(duration, true);
    }

    public void setDuration(float duration, boolean dirty)
    {
        for (Keyframe keyframe : this.selection.getSelected())
        {
            keyframe.setDuration(duration, dirty);
        }
    }

    public void setValue(Object value, Object selectedValue, boolean dirty)
    {
        Number valueNumber = value instanceof Number ? (Number) value : 0D;

        for (Keyframe keyframe : this.selection.getSelected())
        {
            if (selectedValue instanceof Double)
            {
                keyframe.setValue((double) keyframe.getValue() + valueNumber.doubleValue() - (double) selectedValue, dirty);
            }
            else if (selectedValue instanceof Float)
            {
                keyframe.setValue((float) keyframe.getValue() + valueNumber.floatValue() - (float) selectedValue, dirty);
            }
            else if (selectedValue instanceof Integer)
            {
                keyframe.setValue((int) keyframe.getValue() + valueNumber.intValue() - (int) selectedValue, dirty);
            }
            else if (selectedValue instanceof Long)
            {
                keyframe.setValue((long) keyframe.getValue() + valueNumber.longValue() - (long) selectedValue, dirty);
            }
            else if (value instanceof Boolean edited && selectedValue instanceof Boolean original)
            {
                if (!edited.equals(original))
                {
                    keyframe.setValue(!((Boolean) keyframe.getValue()), dirty);
                }
            }
            else if (value instanceof ShapeKeys edited && selectedValue instanceof ShapeKeys original)
            {
                keyframe.setValue(addShapeKeys((ShapeKeys) keyframe.getValue(), edited, original), dirty);
            }
            else if (value instanceof Transform edited && selectedValue instanceof Transform original)
            {
                keyframe.setValue(addTransform((Transform) keyframe.getValue(), edited, original), dirty);
            }
            else
            {
                keyframe.setValue(this.channel.getFactory().copy(value), dirty);
            }
        }
    }

    public void setInterpolation(Interpolation interpolation)
    {
        for (Keyframe keyframe : this.selection.getSelected())
        {
            keyframe.getInterpolation().copy(interpolation);
        }
    }

    public void remove(Keyframe keyframe)
    {
        int index = this.channel.getKeyframes().indexOf(keyframe);

        if (index >= 0)
        {
            this.selection.remove(index);
            this.channel.remove(index);
        }
    }

    /**
     * A collapsible group of consecutive sheets within a timeline section, e.g. the
     * sections of an addon form's panel. The id is also the key its folded state is
     * remembered under, so it should carry the form's path.
     */
    @Desugar
    public static record SubGroup(String id, IKey title, int color, boolean expanded)
    {}
}
