package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.cubic.IModel;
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
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UILabelOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.pose.UIPoseEditor;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.pose.PoseTransform;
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
public class UIModelConfigEditor extends UIScrollView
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
    private UIStringList armorTypes;
    private UISlotEditor armorSlot;

    /* Held items */
    private UICirculate itemsHand;
    private UIStringList itemsList;
    private UISlotEditor itemSlot;

    /* First person */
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
    private UISection poseSection;
    private UISneakingPoseEditor poseEditor;

    /* External animations */
    private UIStringList animations;

    private ModelEditorData data;

    public UIModelConfigEditor(UIModelEditorPanel panel)
    {
        super();

        this.panel = panel;

        this.column(UIConstants.MARGIN).vertical().stretch().scroll().padding(UIConstants.SCROLL_PADDING);
        this.scroll.cancelScrolling().opposite();

        this.createGeneral();
        this.createArmor();
        this.createItems();
        this.createFirstPerson();
        this.createLookAt();
        this.createBones();
        this.createSneakingPose();
        this.createAnimations();
    }

    /* Section construction */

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

        UISection section = this.section("general", UIKeys.MODEL_EDITOR_CONFIG_GENERAL);

        section.fields.add(this.procedural, this.culling, this.onCpu);
        section.fields.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_POSE_GROUP), this.poseGroup);
        section.fields.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_ANCHOR), this.anchor);
        section.fields.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_TEXTURE), this.texture);
        section.fields.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_SCALE), UI.row(this.scaleX, this.scaleY, this.scaleZ));
        section.fields.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_UI_SCALE), this.uiScale);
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

        UISection section = this.section("armor", UIKeys.MODEL_EDITOR_CONFIG_ARMOR);

        section.fields.add(this.armorTypes, this.armorSlot);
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

        UISection section = this.section("items", UIKeys.MODEL_EDITOR_CONFIG_ITEMS);

        section.fields.add(this.itemsHand, this.itemsList, this.itemSlot);
    }

    private void createFirstPerson()
    {
        this.fpHand = new UICirculate((b) -> this.fillFirstPerson());
        this.fpHand.addLabel(UIKeys.MODEL_EDITOR_CONFIG_MAIN_HAND);
        this.fpHand.addLabel(UIKeys.MODEL_EDITOR_CONFIG_OFF_HAND);

        this.fpSlot = new UISlotEditor(true);

        UISection section = this.section("first_person", UIKeys.MODEL_EDITOR_CONFIG_FIRST_PERSON);

        section.fields.add(this.fpHand, this.fpSlot);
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

        UISection section = this.section("look_at", UIKeys.MODEL_EDITOR_CONFIG_LOOK_AT);

        section.fields.add(this.lookAtEnabled);
        section.fields.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_LOOK_AT_BONE), this.lookAtBone);
        section.fields.add(this.lookAtPitch);
        section.fields.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_LOOK_AT_LIMIT), this.lookAtLimit);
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

        UISection section = this.section("bones", UIKeys.MODEL_EDITOR_CONFIG_BONES);

        section.fields.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_DISABLED_BONES), this.disabledBones);
        section.fields.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_FLIPPED_PARTS), this.flippedParts);
        section.fields.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_PICKING_OVERRIDES), this.pickingOverrides);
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

        this.poseSection = this.section("sneaking_pose", UIKeys.MODEL_EDITOR_CONFIG_SNEAKING_POSE);
        this.poseSection.setExpanded(false);
        this.poseSection.fields.add(this.poseEditor);
    }

    private void createAnimations()
    {
        this.animations = new UIStringList(null);
        this.animations.background().h(UIStringList.DEFAULT_HEIGHT * 4);
        this.animations.context((menu) ->
        {
            menu.action(Icons.ADD, UIKeys.GENERAL_ADD, () ->
            {
                UIPromptOverlayPanel panel = new UIPromptOverlayPanel(
                    UIKeys.MODEL_EDITOR_CONFIG_ANIMATIONS,
                    UIKeys.MODEL_EDITOR_CONFIG_ANIMATIONS_PROMPT,
                    (path) ->
                    {
                        if (!path.trim().isEmpty())
                        {
                            this.editConfig((config) -> config.animations.get().add(path.trim()));
                            this.fillAnimations();
                        }
                    }
                );

                UIOverlay.addOverlay(this.getContext(), panel);
            });

            String current = this.animations.getCurrentFirst();

            if (current != null)
            {
                menu.action(Icons.REMOVE, UIKeys.GENERAL_REMOVE, () ->
                {
                    this.editConfig((config) -> config.animations.get().remove(current));
                    this.fillAnimations();
                });
            }
        });

        UISection section = this.section("animations", UIKeys.MODEL_EDITOR_CONFIG_ANIMATIONS);

        section.fields.add(this.animations);
    }

    private UISection section(String id, IKey title)
    {
        UISection section = new UISection(title);

        section.rememberAs("model_editor_config_" + id);
        this.add(section);

        return section;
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

        UILabelOverlayPanel<String> panel = new UILabelOverlayPanel<>(UIKeys.MODEL_EDITOR_CONFIG_PICK_BONE, labels, (label) -> callback.accept(label.value));

        panel.set(current);
        UIOverlay.addOverlay(this.getContext(), panel);
    }

    public boolean isPoseSectionExpanded()
    {
        return this.poseSection.isExpanded();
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
        this.fillAnimations();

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

    private void fillAnimations()
    {
        this.animations.clear();

        if (this.data != null)
        {
            this.animations.add(this.config().animations.get());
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

            this.column(UIConstants.MARGIN).vertical().stretch();

            if (toggleable)
            {
                this.add(this.enabled);
            }

            this.add(this.bone, this.transform);
        }

        private ArmorSlot getSlot()
        {
            return this.getter == null ? null : this.getter.get();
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
        }
    }

    /**
     * The sneaking pose editor: a plain pose editor whose edits mark the
     * document dirty (the pose object itself is shared with the config value,
     * so no copying is involved).
     */
    private class UISneakingPoseEditor extends UIPoseEditor
    {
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