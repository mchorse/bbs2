package mchorse.bbs_mod.ui.model_editor.config;

import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.model.config.BoneConfig;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.CollectionUtils;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Configuration mode's Bones tab: pick a bone out of the model's hierarchy and
 * edit everything the config says about it &mdash; whether the editors hide it,
 * whether it is a phantom selection proxy (and in which color), which bone a
 * click on it selects instead, and its mirrored counterpart.
 *
 * <p>This replaced four parallel lists (disabled bones, phantom groups, flipped
 * parts, picking overrides) that each held their own bone names: one bone is
 * picked once &mdash; in the list, or by clicking it in the viewport &mdash; and
 * all of its properties are edited in place. Bones with nothing configured are
 * never stored, so the list is the model's, not the config's (see
 * {@link BoneConfig}).</p>
 */
class UIBoneConfigEditor extends UIElement
{
    private final UIModelConfigEditor editor;

    private final UIStringList bones;
    private final UIToggle hidden;
    private final UIColor phantomColor;
    private final UIToggle phantom;
    private final UIButton picking;
    private final UIButton opposite;

    /** The bone being edited; empty when the model has none (or none is picked). */
    private String bone = "";

    public UIBoneConfigEditor(UIModelConfigEditor editor)
    {
        this.editor = editor;

        this.bones = new UIStringList(this::pickBones);
        this.bones.background().h(UIStringList.DEFAULT_HEIGHT * 10);

        this.hidden = new UIToggle(UIKeys.MODEL_EDITOR_CONFIG_BONE_HIDDEN, (b) -> this.edit((config) -> config.hidden = b.getValue()));
        this.hidden.tooltip(UIKeys.MODEL_EDITOR_CONFIG_BONE_HIDDEN_TOOLTIP);

        /* no alpha on this swatch, so the picker hands back (and takes) a plain RGB int */
        this.phantomColor = new UIColor((color) -> this.edit((config) -> config.phantomColor = color));

        /* label-less and fixed width, so the swatch fills the row and the switch sits at
         * its right edge — the clip panel's title row treatment */
        this.phantom = new UIToggle(IKey.EMPTY, (b) -> this.edit((config) -> config.phantom = b.getValue()));
        this.phantom.w(26).tooltip(UIKeys.MODEL_EDITOR_CONFIG_BONE_PHANTOM_TOOLTIP);

        this.picking = new UIButton(UIKeys.GENERAL_PICK_BONE, (b) -> this.pickTarget((config) -> config.picking, (config, target) -> config.picking = target));
        this.opposite = new UIButton(UIKeys.GENERAL_PICK_BONE, (b) -> this.pickTarget((config) -> config.opposite, (config, target) -> config.opposite = target));

        this.column(UIConstants.MARGIN).vertical().stretch();
        this.add(this.bones, this.hidden);
        this.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_BONE_PHANTOM).tooltip(UIKeys.MODEL_EDITOR_CONFIG_BONE_PHANTOM_TOOLTIP));
        this.add(UI.row(this.phantomColor, this.phantom));
        this.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_BONE_PICKING).tooltip(UIKeys.MODEL_EDITOR_CONFIG_BONE_PICKING_TOOLTIP), this.picking);
        this.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_BONE_OPPOSITE).tooltip(UIKeys.MODEL_EDITOR_CONFIG_BONE_OPPOSITE_TOOLTIP), this.opposite);

        this.bones.expandUntil(this);
    }

    /** The edited bone's configuration, or null when it has none stored yet. */
    private BoneConfig get()
    {
        return this.editor.getData() == null ? null : this.editor.config().bones.getBone(this.bone);
    }

    /**
     * Apply an edit to the picked bone's configuration, creating its entry on
     * demand and dropping it again when the edit left it at its defaults.
     */
    private void edit(Consumer<BoneConfig> edit)
    {
        if (this.bone.isEmpty())
        {
            return;
        }

        this.editor.editConfig((config) ->
        {
            edit.accept(config.bones.getOrCreate(this.bone));
            config.bones.clean(this.bone);
        });
    }

    /**
     * Pick the bone one of the picked bone's properties points at, out of a searchable
     * menu scrolled to the current target ("None" clears it).
     */
    private void pickTarget(Function<BoneConfig, String> current, BiConsumer<BoneConfig, String> apply)
    {
        if (this.bone.isEmpty())
        {
            return;
        }

        BoneConfig config = this.get();

        this.editor.pickBone(config == null ? "" : current.apply(config), true, (target) ->
        {
            this.edit((edited) -> apply.accept(edited, target));
            this.fillFields();
        });
    }

    /** Select a bone in the list &mdash; a viewport bone click on this tab routes here. */
    public void selectBone(String bone)
    {
        this.bones.setCurrentScroll(bone);
        this.pickBones(this.bones.getCurrent());
    }

    private void pickBones(List<String> bones)
    {
        this.bone = bones.isEmpty() ? "" : bones.get(0);

        this.fillFields();
    }

    /**
     * Repopulate the bone list from the model: hierarchy order with alphabetically
     * sorted siblings, labels indented by depth (the pose editors' reading order),
     * keeping the picked bone selected when it survived.
     */
    public void fill()
    {
        this.bones.clear();

        IModel model = this.editor.getData() == null ? null : this.editor.model();

        this.bones.displayNames(model == null ? null : model::getGroupDisplayName);

        if (model != null)
        {
            this.bones.add(model.getSortedGroupKeysInHierarchyOrder());
        }

        List<String> list = this.bones.getList();

        this.selectBone(list.contains(this.bone) ? this.bone : CollectionUtils.getSafe(list, 0));
    }

    /** Push the picked bone's stored properties (or the defaults) into the fields. */
    private void fillFields()
    {
        BoneConfig config = this.get();
        boolean enabled = !this.bone.isEmpty();

        this.hidden.setEnabled(enabled);
        this.phantomColor.setEnabled(enabled);
        this.phantom.setEnabled(enabled);
        this.picking.setEnabled(enabled);
        this.opposite.setEnabled(enabled);

        this.hidden.setValue(config != null && config.hidden);
        this.phantom.setValue(config != null && config.phantom);
        this.phantomColor.setColor(config == null ? BoneConfig.DEFAULT_PHANTOM_COLOR : config.phantomColor);
        this.picking.label = this.targetLabel(config == null ? "" : config.picking);
        this.opposite.label = this.targetLabel(config == null ? "" : config.opposite);
    }

    private IKey targetLabel(String target)
    {
        return target.isEmpty() ? UIKeys.GENERAL_NONE : IKey.raw(target);
    }
}
