package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.forms.editors.IFormEditorHost;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIAnchorKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.UI;

import java.util.List;

/**
 * Film-only, root-form-only editor for the form's {@code anchor} property (the
 * {@link mchorse.bbs_mod.forms.values.ValueAnchor} track that re-parents the whole
 * form to another replay's attachment point). It mirrors the fields of
 * {@link UIAnchorKeyframeFactory} — the actor/attachment pickers, the
 * translate/scale toggles and the offset transform — but instead of editing a
 * single selected keyframe it edits {@code form.anchor} at the playhead through
 * the {@link IFormFieldBinding} auto-key choke point, so every field carries the
 * replay-level track menu, the keyframe accent and the insert-frame ("I") key.
 *
 * <p>The whole {@code Anchor} is one keyframable value, so all fields drive the
 * same property: the actor/attachment/toggle edits mutate the playhead anchor
 * in place, and the transform edits the anchor's own offset transform (with the
 * film viewport gizmo wired through the host — see {@code UIFilmFormEditor}).</p>
 *
 * <p>This panel is registered only on the film's inline editor (via
 * {@link UIForm#registerFilmAnchorPanel()}) and only for the replay's root form,
 * since only the root form's anchor drives the entity's scene placement. It never
 * appears in the standalone form editor.</p>
 */
public class UIAnchorFormPanel extends UIFormPanel<Form>
{
    public UIButton actor;
    public UIButton attachment;
    public UIToggle translate;
    public UIToggle scale;
    public UIPropTransform transform;

    public UIAnchorFormPanel(UIForm editor)
    {
        super(editor);

        this.actor = new UIButton(UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ACTOR, (b) -> this.displayActors());
        this.decorateAnimatable(this.actor, () -> this.form.anchor);
        this.attachment = new UIButton(UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ATTACHMENT, (b) -> this.displayAttachments());
        this.decorateAnimatable(this.attachment, () -> this.form.anchor);

        this.translate = new UIToggle(UIKeys.TRANSFORMS_TRANSLATE, (b) -> this.editValue(this.form.anchor, (anchor) -> anchor.translate = b.getValue()));
        this.animate(this.translate, () -> this.form.anchor, () -> false, (Anchor anchor) -> this.translate.setValue(anchor.translate));
        this.scale = new UIToggle(UIKeys.TRANSFORMS_SCALE, (b) -> this.editValue(this.form.anchor, (anchor) -> anchor.scale = b.getValue()));
        this.animate(this.scale, () -> this.form.anchor, () -> false, (Anchor anchor) -> this.scale.setValue(anchor.scale));

        this.transform = new UIPropTransform().barBackground();
        this.transform.enableHotkeys();
        this.decorateAnimatable(this.transform, () -> this.form.anchor);
        this.transform.callbacks(
            () ->
            {
                this.retargetTransform();
                this.form.anchor.preNotify();
            },
            () -> this.form.anchor.postNotify()
        );
        this.transform.editStart(this::retargetTransform);

        /* Playhead-following display: point the editor at whatever the anchor's
         * transform is at the cursor right now, unless the user is editing it */
        this.transform.add(new UIRenderable((context) ->
        {
            IFormFieldBinding binding = this.getFieldBinding();

            if (binding != null && !this.transform.isEditing() && !this.transform.isInteracting())
            {
                Anchor anchor = binding.displayTarget(this.form.anchor);

                if (anchor != null)
                {
                    this.transform.setTransform(anchor.transform);
                }
            }
        }));

        /* The film viewport gizmo (and G/S/R hotkeys) drive the anchor offset
         * through the host, which samples the resolved anchor matrix */
        this.transform.hotkeyDrag(() ->
        {
            IFormEditorHost host = this.editor == null ? null : this.editor.editor;

            return host == null ? null : host.buildHotkeyDrag(this.transform);
        });

        UISection target = new UISection(UIKeys.GENERIC_KEYFRAMES_ANCHOR_TITLE);

        target.fields.add(this.actor, this.attachment, this.translate, this.scale);

        UISection transform = new UISection(UIKeys.FORMS_EDITORS_GENERAL_SECTION_TRANSFORM);

        transform.fields.add(this.transform);

        this.options.add(target, transform);
    }

    /**
     * Ensure the offset transform points at the object the gizmo must edit before a
     * drag starts: the playhead anchor keyframe when animated (auto-keyed on demand),
     * or the live static anchor otherwise (already shown by the display sync). Called
     * by the film host when it starts an anchor gizmo drag.
     */
    public void prepareForGizmo()
    {
        this.retargetTransform();
    }

    /** Re-point the transform editor at the anchor keyframe its edit must write into (animated only). */
    private void retargetTransform()
    {
        IFormFieldBinding binding = this.getFieldBinding();

        if (binding != null && this.form.anchor.isAnimated())
        {
            Anchor anchor = binding.editTarget(this.form.anchor);

            if (anchor != null && this.transform.getTransform() != anchor.transform)
            {
                this.transform.setTransform(anchor.transform);
            }
        }
    }

    private void displayActors()
    {
        UIFilmPanel panel = this.getFilmPanel();

        if (panel != null)
        {
            UIAnchorKeyframeFactory.displayActors(this.getContext(), panel.getController().getEntities(), this.currentAnchor().replay, this::setActor);
        }
    }

    private void displayAttachments()
    {
        UIFilmPanel panel = this.getFilmPanel();

        if (panel != null)
        {
            Anchor anchor = this.currentAnchor();

            UIAnchorKeyframeFactory.displayAttachments(panel, anchor.replay, anchor.attachment, this::setAttachment);
        }
    }

    private void setActor(int actor)
    {
        this.editValue(this.form.anchor, (anchor) -> anchor.replay = actor);
    }

    private void setAttachment(String attachment)
    {
        this.editValue(this.form.anchor, (anchor) -> anchor.attachment = attachment);
    }

    /** The anchor value shown at the playhead (a keyframe or interpolated copy in the film). */
    private Anchor currentAnchor()
    {
        IFormFieldBinding binding = this.getFieldBinding();

        return binding != null ? binding.displayTarget(this.form.anchor) : this.form.anchor.get();
    }

    /**
     * The owning film panel, resolved from the menu root like
     * {@link mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIKeyframePropTransform}
     * — this panel is headless in the film editor (only its options column is mounted as a tab).
     */
    private UIFilmPanel getFilmPanel()
    {
        UIContext context = this.getContext();

        if (context == null)
        {
            return null;
        }

        List<UIFilmPanel> panels = context.menu.main.getChildren(UIFilmPanel.class);

        return panels.isEmpty() ? null : panels.get(0);
    }

    @Override
    public void startEdit(Form form)
    {
        super.startEdit(form);

        Anchor anchor = form.anchor.get();

        this.translate.setValue(anchor.translate);
        this.scale.setValue(anchor.scale);
        this.transform.setTransform(anchor.transform);

        this.options.resize();
    }
}
