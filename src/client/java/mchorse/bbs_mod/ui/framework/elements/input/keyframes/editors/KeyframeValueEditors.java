package mchorse.bbs_mod.ui.framework.elements.input.keyframes.editors;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.events.register.RegisterKeyframeValueEditorsEvent;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.ParticleSettings;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.math.Operation;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.utils.UIParticleSettings;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.shapes.UIShapeKeys;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Registry of quick keyframe value editors, keyed by keyframe factory, or by the
 * sheets a predicate accepts (a particular property, registered by addons), which
 * go first. Keyframe editors open them on a double-click of a selected keyframe;
 * sheets without an editor are not editable this way.
 */
public class KeyframeValueEditors
{
    public static final Map<IKeyframeFactory, IKeyframeValueEditor> EDITORS = new HashMap<>();
    public static final List<Pair<Predicate<UIKeyframeSheet>, IKeyframeValueEditor>> SHEET_EDITORS = new ArrayList<>();

    private static final int TRANSFORM_WIDTH = 200;

    public static void register(IKeyframeFactory factory, IKeyframeValueEditor editor)
    {
        EDITORS.put(factory, editor);
    }

    public static void register(Predicate<UIKeyframeSheet> sheets, IKeyframeValueEditor editor)
    {
        SHEET_EDITORS.add(new Pair<>(sheets, editor));
    }

    public static boolean has(UIKeyframeSheet sheet)
    {
        return get(sheet) != null;
    }

    public static void open(UIContext context, UIKeyframeSheet sheet, Object value, Consumer<Object> callback)
    {
        IKeyframeValueEditor editor = get(sheet);

        if (editor != null)
        {
            editor.open(context, sheet, value, callback);
        }
    }

    private static IKeyframeValueEditor get(UIKeyframeSheet sheet)
    {
        for (Pair<Predicate<UIKeyframeSheet>, IKeyframeValueEditor> pair : SHEET_EDITORS)
        {
            if (pair.a.test(sheet))
            {
                return pair.b;
            }
        }

        return EDITORS.get(sheet.channel.getFactory());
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

    private static void openTransform(UIContext context, UIKeyframeSheet sheet, Transform value, Consumer<Transform> callback)
    {
        Transform edited = value.copy();

        context.replaceContextMenu(new UIKeyframeValueContextMenu(TRANSFORM_WIDTH, createTransform(edited, callback)));
    }

    private static void openPoseTransform(UIContext context, UIKeyframeSheet sheet, PoseTransform value, Consumer<PoseTransform> callback)
    {
        PoseTransform edited = (PoseTransform) value.copy();
        UITrackpad fix = new UITrackpad((v) ->
        {
            edited.fix = v.floatValue();
            callback.accept(edited);
        });
        UIIcon lighting = new UIIcon(Icons.LIGHT, (b) ->
        {
            edited.lighting = isLightingEnabled(edited) ? 1F : 0F;
            callback.accept(edited);
        });
        UIColor color = new UIColor((c) ->
        {
            edited.color.set(c, true);
            callback.accept(edited);
        });

        fix.limit(0D, 1D).increment(1D).values(0.1, 0.05D, 0.2D);
        fix.tooltip(UIKeys.POSE_CONTEXT_FIX_TOOLTIP);
        fix.setValue(edited.fix);
        lighting.tooltip(UIKeys.FORMS_EDITORS_GENERAL_LIGHTING);
        lighting.highlight(() -> isLightingEnabled(edited) ? Direction.BOTTOM : null);
        lighting.wh(20, UIConstants.CONTROL_HEIGHT);
        color.withAlpha().setColor(edited.color.getARGBColor());

        UIElement transform = createTransform(edited, (t) -> callback.accept(edited));

        context.replaceContextMenu(new UIKeyframeValueContextMenu(TRANSFORM_WIDTH, UI.label(UIKeys.POSE_CONTEXT_FIX), fix, UI.row(lighting, color), transform));
    }

    private static UIPropTransform createTransform(Transform edited, Consumer<Transform> callback)
    {
        UIPropTransform transform = new UIPropTransform();

        transform.callbacks(null, () -> callback.accept(edited));
        transform.setTransform(edited);

        return transform;
    }

    private static boolean isLightingEnabled(PoseTransform transform)
    {
        return Operation.equals(transform.lighting, 0F);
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
        EDITORS.put(KeyframeFactories.TRANSFORM, (IKeyframeValueEditor<Transform>) KeyframeValueEditors::openTransform);
        EDITORS.put(KeyframeFactories.POSE_TRANSFORM, (IKeyframeValueEditor<PoseTransform>) KeyframeValueEditors::openPoseTransform);

        BBSMod.events.post(new RegisterKeyframeValueEditorsEvent());
    }
}
