package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.editor.ModelEditorData;
import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.cubic.model.View;
import mchorse.bbs_mod.cubic.model.config.ValueArmorSlot;
import mchorse.bbs_mod.cubic.model.config.ValueArmorSlots;
import mchorse.bbs_mod.cubic.model.config.ValueModelConfig;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIPanelBase;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.pose.UIPoseEditor;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Configuration mode's sidebar: a form over every {@code config.json}
 * property of the opened model ({@link ValueModelConfig}). Every edit writes
 * into the document's config values, marks the document dirty and re-applies
 * the config onto the working copy so the viewport previews it live.
 */
public class UIModelConfigEditor extends UIPanelBase<UIScrollView>
{
    private final UIModelEditorPanel panel;

    /* General */
    private UIToggle procedural;
    private UIToggle culling;
    private UIToggle onCpu;
    private UITextbox poseGroup;
    private UIButton anchor;
    private UIButton texture;
    private UITrackpad scaleX;
    private UITrackpad scaleY;
    private UITrackpad scaleZ;
    private UITrackpad uiScale;

    /* Armor */
    private UIScrollView armorView;
    private UIStringList armorTypes;
    private UISlotEditor armorSlot;

    /* Held items */
    private UIScrollView itemsView;
    private UICirculate itemsHand;
    private UIStringList itemsList;
    private UISlotEditor itemSlot;

    /* First person */
    private UIScrollView fpView;
    private UICirculate fpHand;
    private UISlotEditor fpSlot;

    /* Look at */
    private UIToggle lookAtEnabled;
    private UIButton lookAtBone;
    private UIToggle lookAtPitch;
    private UITrackpad lookAtLimit;

    /* Bones */
    private UIStringList disabledBones;
    private UIStringList flippedParts;
    private UIStringList pickingOverrides;

    /* Sneaking pose */
    private UIScrollView poseView;
    private UISneakingPoseEditor poseEditor;

    private ModelEditorData data;

    public UIModelConfigEditor(UIModelEditorPanel panel)
    {
        super(Direction.TOP);

        this.panel = panel;

        this.createGeneral();
        this.createArmor();
        this.createItems();
        this.createFirstPerson();
        this.createLookAt();
        this.createBones();
        this.createSneakingPose();

        /* Open the general tab by default; fill() deliberately leaves the current
         * selection alone, so switching models keeps you on the same tab */
        this.setPanel(this.panels.get(0));
    }

    @Override
    protected void renderBackground(UIContext context, int x, int y, int w, int h)
    {
        context.batcher.box(x, y, x + w, y + h, BBSColors.a75());
    }

    @Override
    public void render(UIContext context)
    {
        /* The tabs' fields sit on the deep sidebar surface, so their inputs render as
         * the raised (light) surface to stay legible — the same treatment the film
         * editor gives its inputs on its dark panels. */
        boolean lightInputs = BBSColors.lightInputs;

        BBSColors.lightInputs = true;

        try
        {
            super.render(context);
        }
        finally
        {
            BBSColors.lightInputs = lightInputs;
        }
    }

    /* Tab construction */

    private void createGeneral()
    {
        this.procedural = new UIToggle(UIKeys.MODEL_EDITOR_CONFIG_PROCEDURAL, (b) -> this.editConfig((config) -> config.procedural.set(b.getValue())));
        this.culling = new UIToggle(UIKeys.MODEL_EDITOR_CONFIG_CULLING, (b) -> this.editConfig((config) -> config.culling.set(b.getValue())));
        this.onCpu = new UIToggle(UIKeys.MODEL_EDITOR_CONFIG_ON_CPU, (b) -> this.editConfig((config) -> config.onCpu.set(b.getValue())));
        this.poseGroup = new UITextbox(1000, (string) -> this.editConfig((config) -> config.poseGroup.set(string)));
        this.anchor = new UIButton(UIKeys.MODEL_EDITOR_CONFIG_PICK_BONE, (b) ->
        {
            this.pickBone(this.config().anchor.get(), true, (bone) -> this.editConfig((config) -> config.anchor.set(bone)));
        });
        this.anchor.context((menu) ->
        {
            menu.action(Icons.REFRESH, UIKeys.MODEL_EDITOR_CONFIG_RESET, () -> this.editConfig((config) -> config.anchor.set("")));
        });
        this.texture = new UIButton(UIKeys.MODEL_EDITOR_CONFIG_PICK_TEXTURE, (b) ->
        {
            UITexturePicker.open(this.getContext(), this.config().texture.get(), (link) -> this.editConfig((config) -> config.texture.set(link)));
        });
        this.texture.context((menu) ->
        {
            menu.action(Icons.REFRESH, UIKeys.MODEL_EDITOR_CONFIG_RESET, () -> this.editConfig((config) -> config.texture.set(null)));
        });

        this.scaleX = this.scaleTrackpad((v) -> this.config().scale.get().x = v.floatValue());
        this.scaleY = this.scaleTrackpad((v) -> this.config().scale.get().y = v.floatValue());
        this.scaleZ = this.scaleTrackpad((v) -> this.config().scale.get().z = v.floatValue());
        this.uiScale = new UITrackpad((v) -> this.editConfig((config) -> config.uiScale.set(v.floatValue())));
        this.uiScale.limit(0D).increment(0.1D);

        UIScrollView view = this.tab(UIKeys.MODEL_EDITOR_CONFIG_GENERAL, Icons.GEAR);

        view.add(this.procedural, this.culling, this.onCpu);
        view.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_POSE_GROUP), this.poseGroup);
        view.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_ANCHOR), this.anchor);
        view.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_TEXTURE), this.texture);
        view.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_SCALE), UI.row(this.scaleX, this.scaleY, this.scaleZ));
        view.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_UI_SCALE), this.uiScale);
    }

    private UITrackpad scaleTrackpad(Consumer<Double> callback)
    {
        UITrackpad trackpad = new UITrackpad((v) -> this.editConfig((config) -> callback.accept(v)));

        trackpad.increment(0.1D);

        return trackpad;
    }

    private void createArmor()
    {
        this.armorTypes = new UIStringList((list) -> this.pickArmorType());
        this.armorTypes.background().h(UIStringList.DEFAULT_HEIGHT * 5);

        for (ArmorType type : ArmorType.values())
        {
            this.armorTypes.add(type.name().toLowerCase());
        }

        this.armorSlot = new UISlotEditor(true);

        this.armorView = this.tab(UIKeys.MODEL_EDITOR_CONFIG_ARMOR, Icons.USER);

        this.armorView.add(this.armorTypes, this.armorSlot);
    }

    private void createItems()
    {
        this.itemsHand = new UICirculate((b) -> this.fillItems());
        this.itemsHand.addLabel(UIKeys.MODEL_EDITOR_CONFIG_MAIN_HAND);
        this.itemsHand.addLabel(UIKeys.MODEL_EDITOR_CONFIG_OFF_HAND);

        this.itemsList = new UIStringList((list) -> this.pickItem());
        this.itemsList.background().h(UIStringList.DEFAULT_HEIGHT * 4);
        this.itemsList.context((menu) ->
        {
            menu.action(Icons.ADD, UIKeys.GENERAL_ADD, () ->
            {
                this.editConfig((config) -> this.getItems().addSlot(new ArmorSlot()));
                this.fillItems();
            });

            int index = this.itemsList.getIndex();

            if (index >= 0)
            {
                menu.action(Icons.REMOVE, UIKeys.GENERAL_REMOVE, () ->
                {
                    this.editConfig((config) -> this.getItems().removeSlot(index));
                    this.fillItems();
                });
            }
        });

        this.itemSlot = new UISlotEditor(false);

        this.itemsView = this.tab(UIKeys.MODEL_EDITOR_CONFIG_ITEMS, Icons.BLOCK);

        this.itemsView.add(this.itemsHand, this.itemsList, this.itemSlot);
    }

    private void createFirstPerson()
    {
        this.fpHand = new UICirculate((b) -> this.fillFirstPerson());
        this.fpHand.addLabel(UIKeys.MODEL_EDITOR_CONFIG_MAIN_HAND);
        this.fpHand.addLabel(UIKeys.MODEL_EDITOR_CONFIG_OFF_HAND);

        this.fpSlot = new UISlotEditor(true);

        this.fpView = this.tab(UIKeys.MODEL_EDITOR_CONFIG_FIRST_PERSON, Icons.CAMERA);

        this.fpView.add(this.fpHand, this.fpSlot);
    }

    private void createLookAt()
    {
        this.lookAtEnabled = new UIToggle(UIKeys.MODEL_EDITOR_CONFIG_ENABLED, (b) ->
        {
            this.editConfig((config) -> config.lookAt.set(b.getValue() ? new View() : null));
            this.fillLookAt();
        });
        this.lookAtBone = new UIButton(UIKeys.MODEL_EDITOR_CONFIG_PICK_BONE, (b) ->
        {
            View view = this.config().lookAt.get();

            if (view != null)
            {
                this.pickBone(view.headBone, false, (bone) ->
                {
                    this.editConfig((config) -> view.headBone = bone);
                    this.fillLookAt();
                });
            }
        });
        this.lookAtPitch = new UIToggle(UIKeys.MODEL_EDITOR_CONFIG_LOOK_AT_PITCH, (b) ->
        {
            View view = this.config().lookAt.get();

            if (view != null)
            {
                this.editConfig((config) -> view.pitch = b.getValue());
            }
        });
        this.lookAtLimit = new UITrackpad((v) ->
        {
            View view = this.config().lookAt.get();

            if (view != null)
            {
                this.editConfig((config) -> view.constraint = v.floatValue());
            }
        });
        this.lookAtLimit.limit(0D, 180D);

        UIScrollView view = this.tab(UIKeys.MODEL_EDITOR_CONFIG_LOOK_AT, Icons.LOOKING);

        view.add(this.lookAtEnabled);
        view.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_LOOK_AT_BONE), this.lookAtBone);
        view.add(this.lookAtPitch);
        view.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_LOOK_AT_LIMIT), this.lookAtLimit);
    }

    private void createBones()
    {
        this.disabledBones = new UIStringList(null);
        this.disabledBones.background().h(UIStringList.DEFAULT_HEIGHT * 4);
        this.disabledBones.context((menu) ->
        {
            menu.action(Icons.ADD, UIKeys.GENERAL_ADD, () ->
            {
                this.pickBone("", false, (bone) ->
                {
                    List<String> bones = this.config().disabledBones.get();

                    if (!bones.contains(bone))
                    {
                        this.editConfig((config) -> bones.add(bone));
                        this.fillBones();
                    }
                });
            });

            String current = this.disabledBones.getCurrentFirst();

            if (current != null)
            {
                menu.action(Icons.REMOVE, UIKeys.GENERAL_REMOVE, () ->
                {
                    this.editConfig((config) -> config.disabledBones.get().remove(current));
                    this.fillBones();
                });
            }
        });

        this.flippedParts = this.mapList(() -> this.config().flippedParts.get());
        this.pickingOverrides = this.mapList(() -> this.config().pickingOverrides.get());

        UIScrollView view = this.tab(UIKeys.MODEL_EDITOR_CONFIG_BONES, Icons.LIMB);

        view.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_DISABLED_BONES), this.disabledBones);
        view.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_FLIPPED_PARTS), this.flippedParts);
        view.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_PICKING_OVERRIDES), this.pickingOverrides);
    }

    /**
     * A list editing a bone to bone string map: entries display as
     * {@code a → b}, adding picks the two bones in sequence.
     */
    private UIStringList mapList(Supplier<Map<String, String>> map)
    {
        UIStringList list = new UIStringList(null);

        list.background().h(UIStringList.DEFAULT_HEIGHT * 4);
        list.context((menu) ->
        {
            menu.action(Icons.ADD, UIKeys.GENERAL_ADD, () ->
            {
                this.pickBone("", false, (from) -> this.pickBone("", false, (to) ->
                {
                    this.editConfig((config) -> map.get().put(from, to));
                    this.fillBones();
                }));
            });

            String current = list.getCurrentFirst();

            if (current != null)
            {
                menu.action(Icons.REMOVE, UIKeys.GENERAL_REMOVE, () ->
                {
                    this.editConfig((config) -> map.get().remove(this.mapKey(current)));
                    this.fillBones();
                });
            }
        });

        return list;
    }

    private String mapKey(String entry)
    {
        int arrow = entry.indexOf(" → ");

        return arrow < 0 ? entry : entry.substring(0, arrow);
    }

    private void createSneakingPose()
    {
        this.poseEditor = new UISneakingPoseEditor();

        this.poseView = this.tab(UIKeys.MODEL_EDITOR_CONFIG_SNEAKING_POSE, Icons.POSE);
        this.poseView.add(this.poseEditor);
    }

    /**
     * Build one configuration tab: a scroll view registered with {@link UIPanelBase}
     * under the given icon (its title becomes the tab's tooltip). Only one tab is ever
     * open, so the viewport can react to exactly which one is active — see
     * {@link #isSneakingPoseSelected()}.
     */
    private UIScrollView tab(IKey title, Icon icon)
    {
        UIScrollView view = new UIScrollView();

        view.column(UIConstants.MARGIN).vertical().stretch().scroll().padding(UIConstants.SCROLL_PADDING);
        view.scroll.cancelScrolling().opposite();
        this.registerPanel(view, title, icon);

        return view;
    }

    /* Editing plumbing */

    private ValueModelConfig config()
    {
        return this.data.config;
    }

    private IModel model()
    {
        return this.data.getModelInstance().getModel();
    }

    /**
     * Route every form edit through one place: apply the change, mark the
     * document dirty and re-apply the config onto the working copy so the
     * viewport reflects it immediately.
     */
    private void editConfig(Consumer<ValueModelConfig> edit)
    {
        if (this.data == null)
        {
            return;
        }

        edit.accept(this.config());
        this.panel.configChanged();
    }

    private void pickBone(String current, boolean allowNone, Consumer<String> callback)
    {
        List<Label<String>> labels = new ArrayList<>();

        if (allowNone)
        {
            labels.add(new Label<>(UIKeys.GENERAL_NONE, ""));
        }

        for (String key : this.model().getGroupKeysInHierarchyOrder())
        {
            labels.add(new Label<>(IKey.raw(key), key));
        }

        UISearchListContextMenu<String> menu = new UISearchListContextMenu<>(UIKeys.MODEL_EDITOR_CONFIG_PICK_BONE, labels, (label) -> callback.accept(label.value));

        this.getContext().replaceContextMenu(menu);
        menu.set(current);
    }

    /**
     * Whether the sneaking pose tab is the open one. The viewport previews the
     * sneaking pose only while it is — exactly one tab is ever open, so this is a
     * plain identity check (the reason the config sidebar is a {@link UIPanelBase}).
     */
    public boolean isSneakingPoseSelected()
    {
        return this.view == this.poseView;
    }

    /**
     * The sneaking pose gizmo controller the viewport drives — non-null only
     * while the sneaking pose tab is open, so the gizmo has a target (and shows)
     * exactly there. Posing a bone in 3D goes through it.
     */
    public UIGizmoTransformEditor getPoseGizmo()
    {
        return this.isSneakingPoseSelected() ? this.poseEditor.getGizmo() : null;
    }

    /** The group the sneaking pose gizmo edits (the selected pose bone), or null off the tab / with nothing picked. */
    public ModelGroup getPoseGizmoGroup()
    {
        return this.isSneakingPoseSelected() ? this.poseEditor.getGizmoGroup() : null;
    }

    /** Select a bone for sneaking pose editing — a viewport bone click routes here in configuration mode. */
    public void selectPoseBone(String bone)
    {
        this.poseEditor.selectBone(bone);
    }

    /** Whether the armor tab is open — the viewport previews sample armor on the configured slots while it is. */
    public boolean isArmorSelected()
    {
        return this.view == this.armorView;
    }

    /** Whether the held items tab is open — the viewport previews sample held items on the configured slots while it is. */
    public boolean isItemsSelected()
    {
        return this.view == this.itemsView;
    }

    /** Whether the first-person tab is the open one — the viewport shows the first-person arm preview while it is. */
    public boolean isFirstPersonSelected()
    {
        return this.view == this.fpView;
    }

    /** The attachment slot for the hand currently selected in the first-person tab (main or off), or null when none is set. */
    public ArmorSlot getFirstPersonSlot()
    {
        if (this.data == null)
        {
            return null;
        }

        return (this.isFirstPersonMainHand() ? this.config().fpMain : this.config().fpOffhand).get();
    }

    /** Whether the first-person tab's hand switch is on the main hand (its arm is the right one, mirrored for the off hand). */
    public boolean isFirstPersonMainHand()
    {
        return this.fpHand.getValue() == 0;
    }

    /**
     * The slot editor whose gizmo the viewport drives: the armor or held-items tab's
     * (both preview sample gear the gizmo can drag), or null off those tabs.
     */
    private UISlotEditor getActiveSlotEditor()
    {
        if (this.isArmorSelected())
        {
            return this.armorSlot;
        }

        if (this.isItemsSelected())
        {
            return this.itemSlot;
        }

        return null;
    }

    /** The armor/item slot gizmo controller the viewport drives — meaningful only on those tabs with a bone-bound slot. */
    public UIGizmoTransformEditor getSlotGizmo()
    {
        UISlotEditor editor = this.getActiveSlotEditor();

        return editor == null ? null : editor.getGizmo();
    }

    /** The bone group the active slot gizmo edits (where the gear hangs), or null off those tabs / with no bone picked. */
    public ModelGroup getSlotGizmoGroup()
    {
        UISlotEditor editor = this.getActiveSlotEditor();

        if (editor == null)
        {
            return null;
        }

        ArmorSlot slot = editor.getSlot();

        if (slot == null || slot.group.isEmpty())
        {
            return null;
        }

        return this.model() instanceof Model model ? model.getGroup(slot.group) : null;
    }

    /** Whether the viewport gizmo should edit an armor/item slot right now (its tab is open and its slot has a bone). */
    public boolean isSlotGizmoActive()
    {
        return this.getSlotGizmoGroup() != null;
    }

    /** A viewport bone click on the armor/held-items tab attaches the active slot to that bone. */
    public void selectSlotBone(String bone)
    {
        UISlotEditor editor = this.getActiveSlotEditor();

        if (editor == null)
        {
            return;
        }

        ArmorSlot slot = editor.getSlot();

        if (slot != null)
        {
            this.editConfig((config) -> slot.group = bone);
            editor.fill();
        }
    }

    /* Filling */

    public void fill(ModelEditorData data)
    {
        this.data = data;

        if (data == null)
        {
            return;
        }

        ValueModelConfig config = this.config();

        this.procedural.setValue(config.procedural.get());
        this.culling.setValue(config.culling.get());
        this.onCpu.setValue(config.onCpu.get());
        this.poseGroup.setText(config.poseGroup.get());
        this.poseGroup.placeholder(IKey.raw(data.getId()));
        this.scaleX.setValue(config.scale.get().x);
        this.scaleY.setValue(config.scale.get().y);
        this.scaleZ.setValue(config.scale.get().z);
        this.uiScale.setValue(config.uiScale.get());

        this.pickArmorType();
        this.fillAnchor();
        this.fillTexture();
        this.fillItems();
        this.fillFirstPerson();
        this.fillLookAt();
        this.fillBones();

        this.poseEditor.setPose(config.sneakingPose.get(), this.data.getModelInstance().getPoseGroup());
        this.poseEditor.fillGroups(this.model(), config.flippedParts.get(), true);

        this.resize();
    }

    private void fillAnchor()
    {
        String anchor = this.config().anchor.get();

        this.anchor.label = anchor.isEmpty() ? UIKeys.GENERAL_NONE : IKey.raw(anchor);
    }

    private void fillTexture()
    {
        Link texture = this.config().texture.get();

        this.texture.label = texture == null ? UIKeys.MODEL_EDITOR_CONFIG_PICK_TEXTURE : IKey.raw(texture.toString());
    }

    private ValueArmorSlots getItems()
    {
        return this.itemsHand.getValue() == 0 ? this.config().itemsMain : this.config().itemsOff;
    }

    private void pickArmorType()
    {
        int index = this.armorTypes.getIndex();

        if (index < 0 || this.data == null)
        {
            this.armorSlot.setTarget(null, null);

            return;
        }

        ArmorType type = ArmorType.values()[index];
        ValueArmorSlot value = this.config().armorSlots.getSlot(type);

        this.armorSlot.setTarget(value::get, value::set);
    }

    private void fillItems()
    {
        this.itemsList.clear();

        if (this.data == null)
        {
            this.itemSlot.setTarget(null, null);

            return;
        }

        List<ArmorSlot> slots = this.getItems().getSlots();

        for (int i = 0; i < slots.size(); i++)
        {
            ArmorSlot slot = slots.get(i);

            this.itemsList.add(i + ": " + (slot.group.isEmpty() ? "..." : slot.group));
        }

        this.itemSlot.setTarget(null, null);
    }

    private void pickItem()
    {
        int index = this.itemsList.getIndex();
        List<ArmorSlot> slots = this.getItems().getSlots();

        if (CollectionUtils.inRange(slots, index))
        {
            ArmorSlot slot = slots.get(index);

            this.itemSlot.setTarget(() -> slot, null);
        }
        else
        {
            this.itemSlot.setTarget(null, null);
        }
    }

    private void fillFirstPerson()
    {
        if (this.data == null)
        {
            this.fpSlot.setTarget(null, null);

            return;
        }

        ValueArmorSlot value = this.fpHand.getValue() == 0 ? this.config().fpMain : this.config().fpOffhand;

        this.fpSlot.setTarget(value::get, value::set);
    }

    private void fillLookAt()
    {
        View view = this.data == null ? null : this.config().lookAt.get();

        this.lookAtEnabled.setValue(view != null);
        this.lookAtBone.setEnabled(view != null);
        this.lookAtPitch.setEnabled(view != null);
        this.lookAtLimit.setEnabled(view != null);

        if (view != null)
        {
            this.lookAtBone.label = view.headBone.isEmpty() ? UIKeys.MODEL_EDITOR_CONFIG_PICK_BONE : IKey.raw(view.headBone);
            this.lookAtPitch.setValue(view.pitch);
            this.lookAtLimit.setValue(view.constraint);
        }
    }

    private void fillBones()
    {
        this.disabledBones.clear();
        this.flippedParts.clear();
        this.pickingOverrides.clear();

        if (this.data == null)
        {
            return;
        }

        this.disabledBones.add(this.config().disabledBones.get());

        for (Map.Entry<String, String> entry : this.config().flippedParts.get().entrySet())
        {
            this.flippedParts.add(entry.getKey() + " → " + entry.getValue());
        }

        for (Map.Entry<String, String> entry : this.config().pickingOverrides.get().entrySet())
        {
            this.pickingOverrides.add(entry.getKey() + " → " + entry.getValue());
        }
    }

    /**
     * Edits one armor/item attachment slot: whether it exists (for nullable
     * hosts), which bone it hangs off, and its transform.
     */
    private class UISlotEditor extends UIElement
    {
        public UIToggle enabled;
        public UIButton bone;
        public UIPropTransform transform;
        public UIGizmoTransformEditor gizmo;

        private Supplier<ArmorSlot> getter;
        private Consumer<ArmorSlot> setter;

        public UISlotEditor(boolean toggleable)
        {
            this.enabled = new UIToggle(UIKeys.MODEL_EDITOR_CONFIG_ENABLED, (b) ->
            {
                if (this.setter != null)
                {
                    UIModelConfigEditor.this.editConfig((config) -> this.setter.accept(b.getValue() ? new ArmorSlot() : null));
                    this.fill();
                }
            });
            this.bone = new UIButton(UIKeys.MODEL_EDITOR_CONFIG_PICK_BONE, (b) ->
            {
                ArmorSlot slot = this.getSlot();

                if (slot != null)
                {
                    UIModelConfigEditor.this.pickBone(slot.group, false, (bone) ->
                    {
                        UIModelConfigEditor.this.editConfig((config) -> slot.group = bone);
                        this.fill();
                    });
                }
            });
            this.transform = new UIPropTransform();
            this.transform.callbacks(() -> {}, UIModelConfigEditor.this.panel::configChanged);

            /* The slot's transform can be dragged in 3D through the viewport gizmo. Its
             * proxy IS the slot transform (translate in blocks, rotate in radians —
             * exactly what the equipment renderer applies), so a drag edits it in place.
             * Gated on the slot having a bone so the gizmo has somewhere to sit; added
             * after the trackpad so it wins G/S/R in the reverse-add key dispatch. */
            this.gizmo = new UIGizmoTransformEditor();
            /* Only the slot editor the viewport is actually driving (the open armor / held-items
             * tab's) answers G/S/R — so the first-person tab's editor, which shares this class but
             * has no viewport gizmo, doesn't grab the keys. */
            this.gizmo.enableHotkeys(() -> UIModelConfigEditor.this.getActiveSlotEditor() == this && this.hasBoundBone());
            this.gizmo.callbacks(() -> {}, this::gizmoChanged);
            this.gizmo.hotkeyDrag(() -> UIModelConfigEditor.this.panel.renderer.buildGizmoDrag());

            this.column(UIConstants.MARGIN).vertical().stretch();

            if (toggleable)
            {
                this.add(this.enabled);
            }

            this.add(this.bone, this.transform, this.gizmo);
        }

        private ArmorSlot getSlot()
        {
            return this.getter == null ? null : this.getter.get();
        }

        public UIGizmoTransformEditor getGizmo()
        {
            return this.gizmo;
        }

        private boolean hasBoundBone()
        {
            ArmorSlot slot = this.getSlot();

            return slot != null && !slot.group.isEmpty();
        }

        /**
         * A gizmo drag modified the slot's transform in place: mark the document dirty
         * (re-applies the config, so the previewed gear follows) and refresh the trackpad
         * rows to match.
         */
        private void gizmoChanged()
        {
            ArmorSlot slot = this.getSlot();

            if (slot == null)
            {
                return;
            }

            UIModelConfigEditor.this.panel.configChanged();
            this.transform.setTransform(slot.transform);
        }

        public void setTarget(Supplier<ArmorSlot> getter, Consumer<ArmorSlot> setter)
        {
            this.getter = getter;
            this.setter = setter;

            this.fill();
        }

        public void fill()
        {
            ArmorSlot slot = this.getSlot();

            this.enabled.setValue(slot != null);
            this.enabled.setEnabled(this.setter != null || slot != null);
            this.bone.setEnabled(slot != null);
            this.bone.label = slot == null || slot.group.isEmpty() ? UIKeys.MODEL_EDITOR_CONFIG_PICK_BONE : IKey.raw(slot.group);
            this.transform.setTransform(slot == null ? null : slot.transform);
            /* the gizmo needs a bone to hang the gear off of, so it's live only once one is picked */
            this.gizmo.setTransform(this.hasBoundBone() ? slot.transform : null);
        }
    }

    /**
     * The sneaking pose editor: a plain pose editor whose edits mark the
     * document dirty (the pose object itself is shared with the config value,
     * so no copying is involved).
     */
    private class UISneakingPoseEditor extends UIPoseEditor
    {
        /* The bone is posed in 3D through the viewport gizmo; this bare controller
         * drives it (no trackpad of its own — those rows are the pose editor's own).
         * It edits a proxy in the APPLIED frame (bind pose + pose offset), the same
         * frame buildGizmoDrag samples, so the gizmo sits on the posed bone and its
         * drag math stays consistent; gizmoChanged strips the bind pose back out. */
        private final UIGizmoTransformEditor gizmo;
        private final Transform gizmoProxy = new Transform();

        public UISneakingPoseEditor()
        {
            this.gizmo = new UIGizmoTransformEditor();
            this.gizmo.enableHotkeys(() -> this.getGizmoGroup() != null);
            this.gizmo.callbacks(() -> {}, this::gizmoChanged);
            this.gizmo.hotkeyDrag(() -> UIModelConfigEditor.this.panel.renderer.buildGizmoDrag());
            /* refresh the proxy at the start of every gesture, so it picks up any
             * trackpad edits made since the bone was selected */
            this.gizmo.editStart(this::refreshGizmoProxy);

            /* Added after the pose editor's own fields (incl. its trackpad transform),
             * so it wins G/S/R over them in the reverse-add key dispatch — posing goes
             * through the viewport gizmo, the trackpads stay for numeric input. */
            this.add(this.gizmo);
        }

        /** The gizmo controller the viewport drives (see {@link UIModelConfigEditor#getPoseGizmo()}). */
        public UIGizmoTransformEditor getGizmo()
        {
            return this.gizmo;
        }

        /** The selected (primary) pose bone's group, or null when nothing is picked or the model isn't a {@link Model}. */
        public ModelGroup getGizmoGroup()
        {
            String bone = this.getGroup();

            if (bone == null || UIModelConfigEditor.this.data == null)
            {
                return null;
            }

            return UIModelConfigEditor.this.data.getModelInstance().getModel() instanceof Model model ? model.getGroup(bone) : null;
        }

        @Override
        protected void pickBones(List<String> bones)
        {
            super.pickBones(bones);

            /* re-target the gizmo at the newly selected bone */
            this.refreshGizmoProxy();
        }

        /**
         * Load the selected bone's pose into the gizmo proxy in the APPLIED frame
         * (bind pose + pose offset). {@code applyPose} adds the pose translate
         * through the render's X-negating {@code translateGroup} (so, like an
         * animation channel, the gizmo runs in channel space), but adds the pose
         * rotation straight on top of the bind rotation with no sign flip — so the
         * rotation proxy is un-negated (unlike animation mode).
         */
        private void refreshGizmoProxy()
        {
            ModelGroup group = this.getGizmoGroup();

            if (group == null || this.getPose() == null)
            {
                this.gizmo.setTransform(null);

                return;
            }

            PoseTransform pose = this.getTransform(this.getGroup());
            Transform initial = group.initial;

            this.gizmoProxy.translate.set(
                initial.translate.x + pose.translate.x,
                initial.translate.y + pose.translate.y,
                initial.translate.z + pose.translate.z
            );
            this.gizmoProxy.scale.set(
                initial.scale.x + pose.scale.x - 1F,
                initial.scale.y + pose.scale.y - 1F,
                initial.scale.z + pose.scale.z - 1F
            );
            this.gizmoProxy.rotate.set(
                MathUtils.toRad(initial.rotate.x) + pose.rotate.x,
                MathUtils.toRad(initial.rotate.y) + pose.rotate.y,
                MathUtils.toRad(initial.rotate.z) + pose.rotate.z
            );

            this.gizmo.setTransform(this.gizmoProxy);
        }

        /**
         * A gizmo edit came in: strip the bind pose back out of the proxy to
         * recover the pose offset, write it into the selected bone's transform,
         * mark the document dirty and refresh the trackpad rows to match.
         */
        private void gizmoChanged()
        {
            ModelGroup group = this.getGizmoGroup();

            if (group == null || this.getPose() == null)
            {
                return;
            }

            PoseTransform pose = this.getTransform(this.getGroup());
            Transform initial = group.initial;

            pose.translate.set(
                this.gizmoProxy.translate.x - initial.translate.x,
                this.gizmoProxy.translate.y - initial.translate.y,
                this.gizmoProxy.translate.z - initial.translate.z
            );
            pose.scale.set(
                this.gizmoProxy.scale.x - initial.scale.x + 1F,
                this.gizmoProxy.scale.y - initial.scale.y + 1F,
                this.gizmoProxy.scale.z - initial.scale.z + 1F
            );
            pose.rotate.set(
                this.gizmoProxy.rotate.x - MathUtils.toRad(initial.rotate.x),
                this.gizmoProxy.rotate.y - MathUtils.toRad(initial.rotate.y),
                this.gizmoProxy.rotate.z - MathUtils.toRad(initial.rotate.z)
            );

            UIModelConfigEditor.this.panel.configChanged();

            /* keep the trackpad rows in step with the gizmo */
            this.transform.setTransform(pose);
        }

        @Override
        protected UIPropTransform createTransformEditor()
        {
            return super.createTransformEditor().callbacks(() -> {}, UIModelConfigEditor.this.panel::configChanged);
        }

        @Override
        protected void setFix(PoseTransform transform, float value)
        {
            super.setFix(transform, value);
            UIModelConfigEditor.this.panel.configChanged();
        }

        @Override
        protected void setColor(PoseTransform transform, int value)
        {
            super.setColor(transform, value);
            UIModelConfigEditor.this.panel.configChanged();
        }

        @Override
        protected void setLighting(PoseTransform poseTransform, boolean value)
        {
            super.setLighting(poseTransform, value);
            UIModelConfigEditor.this.panel.configChanged();
        }

        @Override
        protected void applyPoseData(MapType data)
        {
            super.applyPoseData(data);
            UIModelConfigEditor.this.panel.configChanged();
        }

        @Override
        protected void performFlip()
        {
            super.performFlip();
            UIModelConfigEditor.this.panel.configChanged();
        }
    }
}