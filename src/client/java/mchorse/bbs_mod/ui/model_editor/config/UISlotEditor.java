package mchorse.bbs_mod.ui.model_editor.config;

import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.utils.UIConstants;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Edits one armor/item attachment slot: whether it exists (for nullable
 * hosts), which bone it hangs off, and its transform.
 */
class UISlotEditor extends UIElement
{
    private final UIModelConfigEditor uiModelConfigEditor;
    public UIToggle enabled;
    public UIButton bone;
    public UIPropTransform transform;
    public UIGizmoTransformEditor gizmo;

    private Supplier<ArmorSlot> getter;
    private Consumer<ArmorSlot> setter;

    public UISlotEditor(UIModelConfigEditor uiModelConfigEditor, boolean toggleable)
    {
        this.uiModelConfigEditor = uiModelConfigEditor;
        this.enabled = new UIToggle(UIKeys.MODEL_EDITOR_CONFIG_ENABLED, (b) ->
        {
            if (this.setter != null)
            {
                uiModelConfigEditor.editConfig((config) -> this.setter.accept(b.getValue() ? new ArmorSlot() : null));
                this.fill();
            }
        });
        this.bone = new UIButton(UIKeys.MODEL_EDITOR_CONFIG_PICK_BONE, (b) ->
        {
            ArmorSlot slot = this.getSlot();

            if (slot != null)
            {
                uiModelConfigEditor.pickBone(slot.group, false, (bone) ->
                {
                    uiModelConfigEditor.editConfig((config) -> slot.group = bone);
                    this.fill();
                });
            }
        });
        this.transform = new UIPropTransform();
        this.transform.callbacks(() -> {}, uiModelConfigEditor.panel::configChanged);

        /* The slot's transform can be dragged in 3D through the viewport gizmo. Its
         * proxy IS the slot transform (translate in blocks, rotate in radians —
         * exactly what the equipment renderer applies), so a drag edits it in place.
         * Gated on the slot having a bone so the gizmo has somewhere to sit; added
         * after the trackpad so it wins G/S/R in the reverse-add key dispatch. */
        this.gizmo = new UIGizmoTransformEditor();
        /* Only the slot editor the viewport is actually driving (the open armor / held-items
         * tab's) answers G/S/R — so the first-person tab's editor, which shares this class but
         * has no viewport gizmo, doesn't grab the keys. */
        this.gizmo.enableHotkeys(() -> uiModelConfigEditor.getActiveSlotEditor() == this && this.hasBoundBone());
        this.gizmo.callbacks(() -> {
        }, this::gizmoChanged);
        this.gizmo.hotkeyDrag(() -> uiModelConfigEditor.panel.renderer.buildGizmoDrag());

        this.column(UIConstants.MARGIN).vertical().stretch();

        if (toggleable)
        {
            this.add(this.enabled);
        }

        this.add(this.bone, this.transform, this.gizmo);
    }

    public ArmorSlot getSlot()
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

        uiModelConfigEditor.panel.configChanged();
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
