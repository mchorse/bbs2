package mchorse.bbs_mod.ui.framework.elements.input.keyframes.editors;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.ParticleSettings;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.utils.UIParticleSettings;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.shapes.UIShapeKeys;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Registry of quick keyframe value editors, keyed by keyframe factory. Keyframe
 * editors open them on a double-click of a selected keyframe; factories without
 * a registered editor are not editable this way.
 */
public class KeyframeValueEditors
{
    public static final Map<IKeyframeFactory, IKeyframeValueEditor> EDITORS = new HashMap<>();

    public static boolean has(IKeyframeFactory factory)
    {
        return EDITORS.containsKey(factory);
    }

    public static void open(UIContext context, UIKeyframeSheet sheet, Object value, Consumer<Object> callback)
    {
        IKeyframeValueEditor editor = EDITORS.get(sheet.channel.getFactory());

        if (editor != null)
        {
            editor.open(context, sheet, value, callback);
        }
    }

    private static IKeyframeValueEditor<Object> number(boolean integer)
    {
        return (context, sheet, value, callback) ->
        {
            IKeyframeFactory factory = sheet.channel.getFactory();
            UITrackpad trackpad = new UITrackpad((v) -> callback.accept(factory.yToValue(v)));

            if (integer)
            {
                trackpad.integer();
            }

            trackpad.setValue(factory.getY(value));
            context.replaceContextMenu(new UIKeyframeValueContextMenu(trackpad));
        };
    }

    private static void openBoolean(UIContext context, UIKeyframeSheet sheet, Boolean value, Consumer<Boolean> callback)
    {
        UIToggle toggle = new UIToggle(UIKeys.KEYFRAMES_ENABLED, value, (t) -> callback.accept(t.getValue()));

        context.replaceContextMenu(new UIKeyframeValueContextMenu(toggle));
    }

    private static void openColor(UIContext context, UIKeyframeSheet sheet, Color value, Consumer<Color> callback)
    {
        UIColor color = new UIColor((c) -> callback.accept(Color.rgba(c)));

        color.withAlpha().setColor(value.getARGBColor());
        context.replaceContextMenu(new UIKeyframeValueContextMenu(color));
    }

    private static void openString(UIContext context, UIKeyframeSheet sheet, String value, Consumer<String> callback)
    {
        UITextbox textbox = new UITextbox(10000, callback);

        textbox.setText(value);
        context.replaceContextMenu(new UIKeyframeValueContextMenu(textbox));
        context.focus(textbox);
    }

    private static void openLink(UIContext context, UIKeyframeSheet sheet, Link value, Consumer<Link> callback)
    {
        UITexturePicker.open(context, value, callback);
    }

    private static void openShapeKeys(UIContext context, UIKeyframeSheet sheet, ShapeKeys value, Consumer<ShapeKeys> callback)
    {
        Form form = sheet.form != null ? sheet.form : (sheet.property == null ? null : FormUtils.getForm(sheet.property));
        ModelInstance model = form instanceof ModelForm modelForm ? ModelFormRenderer.getModel(modelForm) : null;
        Set<String> keys = new HashSet<>(value.shapeKeys.keySet());
        UIShapeKeys shapeKeys = new UIShapeKeys(callback);

        if (model != null)
        {
            keys.addAll(model.model.getShapeKeys());
        }

        shapeKeys.title.removeFromParent();
        shapeKeys.setShapeKeys(model == null ? "" : model.getPoseGroup(), keys, value);
        context.replaceContextMenu(new UIKeyframeValueContextMenu(shapeKeys));
    }

    private static void openParticleSettings(UIContext context, UIKeyframeSheet sheet, ParticleSettings value, Consumer<ParticleSettings> callback)
    {
        UIParticleSettings settings = new UIParticleSettings(callback);

        settings.setSettings(value);
        context.replaceContextMenu(new UIKeyframeValueContextMenu(settings));
    }

    static
    {
        IKeyframeValueEditor<Object> decimal = number(false);
        IKeyframeValueEditor<Object> integer = number(true);

        EDITORS.put(KeyframeFactories.FLOAT, decimal);
        EDITORS.put(KeyframeFactories.DOUBLE, decimal);
        EDITORS.put(KeyframeFactories.INTEGER, integer);
        EDITORS.put(KeyframeFactories.LONG, integer);
        EDITORS.put(KeyframeFactories.BOOLEAN, (IKeyframeValueEditor<Boolean>) KeyframeValueEditors::openBoolean);
        EDITORS.put(KeyframeFactories.COLOR, (IKeyframeValueEditor<Color>) KeyframeValueEditors::openColor);
        EDITORS.put(KeyframeFactories.STRING, (IKeyframeValueEditor<String>) KeyframeValueEditors::openString);
        EDITORS.put(KeyframeFactories.LINK, (IKeyframeValueEditor<Link>) KeyframeValueEditors::openLink);
        EDITORS.put(KeyframeFactories.SHAPE_KEYS, (IKeyframeValueEditor<ShapeKeys>) KeyframeValueEditors::openShapeKeys);
        EDITORS.put(KeyframeFactories.PARTICLE_SETTINGS, (IKeyframeValueEditor<ParticleSettings>) KeyframeValueEditors::openParticleSettings);
    }
}
