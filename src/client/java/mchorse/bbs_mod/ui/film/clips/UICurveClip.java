package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.clips.misc.CurveClip;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.clips.shader.UIShaderOptionPicker;
import mchorse.bbs_mod.ui.film.utils.FilmBindings;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.iris.ShaderCurves;
import mchorse.bbs_mod.utils.iris.ShaderMenu;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public class UICurveClip extends UIClip<CurveClip>
{
    public UIButton addCurve;
    public UIElement rows;

    private List<String> builtCurves = new ArrayList<>();

    /** Human readable label for a curve id (translated shader option, or the built-in name). */
    public static IKey curveLabel(String id)
    {
        if (id.equals(ShaderCurves.BRIGHTNESS)) return UIKeys.CAMERA_PANELS_CURVES_BRIGHTNESS;
        if (id.equals(ShaderCurves.SUN_ROTATION)) return UIKeys.CAMERA_PANELS_CURVES_SUN_ROTATION;
        if (id.equals(ShaderCurves.SUN_HORIZONTAL_ROTATION)) return UIKeys.CAMERA_PANELS_CURVES_SUN_HORIZONTAL_ROTATION;
        if (id.equals(ShaderCurves.WEATHER)) return UIKeys.CAMERA_PANELS_CURVES_WEATHER;
        if (id.equals(CurveClip.CHROMA_SKY_COLOR)) return UIKeys.CAMERA_PANELS_CURVES_CHROMA_SKY_COLOR;

        if (id.startsWith(CurveClip.SHADER_CURVES_PREFIX))
        {
            String name = id.substring(CurveClip.SHADER_CURVES_PREFIX.length());
            Map<String, String> languageMap = BBSRendering.getShadersLanguageMap(BBSModClient.getLanguageKey());
            String translated = languageMap.get("option." + name);

            return IKey.constant(translated != null ? translated + " (" + name + ")" : name);
        }

        return IKey.constant(id);
    }

    public static void offerCurveKeys(UIContext context, List<String> existing, Consumer<String> callback)
    {
        List<Label<String>> list = new ArrayList<>();

        for (ShaderCurves.ShaderVariable value : ShaderCurves.variableMap.values())
        {
            String id = CurveClip.SHADER_CURVES_PREFIX + value.name;

            if (!existing.contains(id))
            {
                list.add(new Label<>(curveLabel(id), id));
            }
        }

        if (!existing.contains(ShaderCurves.BRIGHTNESS)) list.add(new Label<>(UIKeys.CAMERA_PANELS_CURVES_BRIGHTNESS, ShaderCurves.BRIGHTNESS));
        if (!existing.contains(ShaderCurves.SUN_ROTATION)) list.add(new Label<>(UIKeys.CAMERA_PANELS_CURVES_SUN_ROTATION, ShaderCurves.SUN_ROTATION));
        if (!existing.contains(ShaderCurves.SUN_HORIZONTAL_ROTATION)) list.add(new Label<>(UIKeys.CAMERA_PANELS_CURVES_SUN_HORIZONTAL_ROTATION, ShaderCurves.SUN_HORIZONTAL_ROTATION));
        if (!existing.contains(ShaderCurves.WEATHER)) list.add(new Label<>(UIKeys.CAMERA_PANELS_CURVES_WEATHER, ShaderCurves.WEATHER));
        if (!existing.contains(CurveClip.CHROMA_SKY_COLOR)) list.add(new Label<>(UIKeys.CAMERA_PANELS_CURVES_CHROMA_SKY_COLOR, CurveClip.CHROMA_SKY_COLOR));

        UISearchListContextMenu<String> menu = new UISearchListContextMenu<>(UIKeys.CAMERA_PANELS_PICK_KEY, list, (label) -> callback.accept(label.value));

        context.replaceContextMenu(menu);
    }

    /**
     * A freshly added curve applies its static value immediately, so seed it
     * with a neutral default: the shader variable's own default for shader
     * curves, or a sensible constant for the built-ins.
     */
    private static double defaultCurveValue(String id)
    {
        if (id.equals(ShaderCurves.BRIGHTNESS)) return 1D;

        if (id.startsWith(CurveClip.SHADER_CURVES_PREFIX))
        {
            ShaderCurves.ShaderVariable variable = ShaderCurves.variableMap.get(id.substring(CurveClip.SHADER_CURVES_PREFIX.length()));

            if (variable != null)
            {
                return variable.defaultValue;
            }
        }

        return 0D;
    }

    public UICurveClip(CurveClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.addCurve = new UIButton(UIKeys.CAMERA_PANELS_CURVE_ADD, (b) -> this.pickCurve());

        this.rows = new UIElement();
        this.rows.column(UIConstants.MARGIN).vertical().stretch();
        this.rows.setVisible(false);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.C_CLIP.get("bbs:curve"), this.addCurve, this.rows));
    }

    private void pickCurve()
    {
        if (!this.openShaderPicker())
        {
            offerCurveKeys(this.getContext(), this.currentCurveIds(), this::addCurveById);
        }
    }

    private boolean openShaderPicker()
    {
        ShaderMenu menu = BBSRendering.buildShaderMenu();

        if (menu == null)
        {
            return false;
        }

        Map<String, String> languageMap = BBSRendering.getShadersRawLanguageMap(BBSModClient.getLanguageKey());
        Consumer<String> onAdd = (optionId) -> this.addCurveById(CurveClip.SHADER_CURVES_PREFIX + optionId);
        Runnable openLegacy = () -> offerCurveKeys(this.getContext(), this.currentCurveIds(), this::addCurveById);

        UIShaderOptionPicker picker = new UIShaderOptionPicker(menu, languageMap, this.addedShaderOptionIds(), onAdd, openLegacy);

        UIOverlay.addOverlay(this.getContext(), picker, picker.preferredWidth(), picker.preferredHeight());

        return true;
    }

    /** Bare option ids (prefix stripped) of the shader curves already present, so the picker can mark them added. */
    private Set<String> addedShaderOptionIds()
    {
        Set<String> added = new HashSet<>();

        for (String id : this.currentCurveIds())
        {
            if (id.startsWith(CurveClip.SHADER_CURVES_PREFIX))
            {
                added.add(id.substring(CurveClip.SHADER_CURVES_PREFIX.length()));
            }
        }

        return added;
    }

    private void addCurveById(String id)
    {
        if (CurveClip.isColorChannelId(id))
        {
            this.clip.curves.addColorCurve(id, new Color(0F, 1F, 0F, 1F));
        }
        else
        {
            this.clip.curves.addCurve(id, defaultCurveValue(id));
        }

        UIFieldBinding.markTracksChanged(this.editor);
        this.rebuildRows();
    }

    private void removeCurve(BaseKeyframeFactoryValue<?> curve)
    {
        this.clip.curves.removeCurve(curve);

        UIFieldBinding.markTracksChanged(this.editor);
        this.rebuildRows();
    }

    @Override
    public void fillData()
    {
        super.fillData();

        if (this.curveSetChanged())
        {
            this.rebuildRows();
        }
    }

    private boolean curveSetChanged()
    {
        return !this.currentCurveIds().equals(this.builtCurves);
    }

    private List<String> currentCurveIds()
    {
        List<String> ids = new ArrayList<>();

        for (BaseKeyframeFactoryValue<?> curve : this.clip.curves.getAllCurves())
        {
            ids.add(curve.getId());
        }

        return ids;
    }

    private void rebuildRows()
    {
        this.rows.removeAll();

        for (BaseKeyframeFactoryValue<?> curve : this.clip.curves.getAllCurves())
        {
            this.rows.add(this.curveRow(curve));
        }

        this.builtCurves = this.currentCurveIds();
        this.rows.setVisible(!this.builtCurves.isEmpty());

        this.panels.resize();
    }

    private UIElement curveRow(BaseKeyframeFactoryValue<?> curve)
    {
        UIIcon remove = new UIIcon(Icons.REMOVE, (b) -> this.removeCurve(curve));
        remove.tooltip(UIKeys.CAMERA_PANELS_CURVE_REMOVE);

        UIElement field;

        if (curve instanceof ValueColor color)
        {
            UIColor picker = new UIColor(null).withAlpha();

            picker.bind(FilmBindings.color(this.editor, color));
            this.decorateBound(picker, color);

            field = picker;
        }
        else
        {
            field = this.bind(new UITrackpad(), (ValueDouble) curve);
        }

        UIElement row = new UIElement();

        row.column(UIConstants.MARGIN).vertical().stretch();
        row.marginTop(UIConstants.SECTION_GAP);
        row.add(UI.label(curveLabel(curve.getId())), UI.row(field, remove.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT)));

        return row;
    }
}
