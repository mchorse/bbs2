package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.values.ValueAnchor;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.AnchorPickers;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Shared scaffolding for the film's inline IK ({@link UIIKFormPanel}) and physics
 * ({@link UIPhysicsFormPanel}) editors — the tabs that keyframe a model form's
 * animatable controls and rebind its per-limb targets at the playhead, mimicking
 * the removed IK/physics keyframe value panels. Both are film-only: they edit
 * through the {@link IFormFieldBinding} auto-key choke point (so every field
 * carries the replay-level track menu, the keyframe accent and the insert-frame
 * "I" key) and are never registered on the standalone form editor.
 *
 * <p>This base owns the two pieces both tabs need: resolving the owning
 * {@link UIFilmPanel} (the panel is headless in the film — only its options
 * column mounts as a tab, so it can't reach the menu through the parent chain),
 * and the reusable {@link TargetSection}, a rebindable target-anchor editor used
 * for IK targets, pole targets and physics targets alike.</p>
 */
public abstract class UIModelAnimationFormPanel extends UIFormPanel<ModelForm>
{
    public UIModelAnimationFormPanel(UIForm editor)
    {
        super(editor);
    }

    /** These tabs animate/rebind; they SHOW in the film (unlike the config panels), so they aren't advanced. */
    @Override
    public boolean isAdvancedFormPanel()
    {
        return false;
    }

    /**
     * The owning film panel, resolved from the menu root rather than the parent
     * chain — this panel is headless in the film editor (only its options column
     * is mounted as a tab).
     */
    protected UIFilmPanel getFilmPanel()
    {
        UIContext context = this.getContext();

        if (context == null)
        {
            return null;
        }

        List<UIFilmPanel> panels = context.menu.main.getChildren(UIFilmPanel.class);

        return panels.isEmpty() ? null : panels.get(0);
    }

    /**
     * A rebindable per-limb target-anchor editor (IK target / pole target /
     * physics target): actor + attachment pickers, translate/scale toggles and a
     * numeric offset transform, all editing the {@link ValueAnchor} of the
     * currently selected chain at the playhead through the auto-key choke point.
     *
     * <p>Mirrors {@link UIAnchorFormPanel} minus the viewport gizmo — a target only
     * binds a limb to another replay's attachment, it doesn't re-parent the whole
     * form. The anchor is resolved live from the outer panel's selection, so one
     * instance serves every chain; the supplier returns {@code null} when there's
     * no selection and every decoration idles.</p>
     */
    protected class TargetSection
    {
        public final UISection section;
        public final UIButton actor;
        public final UIButton attachment;
        public final UIToggle translate;
        public final UIToggle scale;
        public final UIPropTransform transform;

        /** Resolves (materializing quietly) the selected chain's target anchor, or null when nothing's selected. */
        private final Supplier<ValueAnchor> anchor;

        public TargetSection(IKey title, String rememberId, Supplier<ValueAnchor> anchor)
        {
            this.anchor = anchor;

            this.actor = new UIButton(IKey.EMPTY, (b) -> this.displayActors());
            UIModelAnimationFormPanel.this.animate(this.actor, anchor, () -> false, (Anchor a) ->
                this.actor.label = UIKeys.FILM_PROPERTIES_TARGET_ACTOR.format(a == null || a.replay < 0 ? "-" : String.valueOf(a.replay)));

            this.attachment = new UIButton(IKey.EMPTY, (b) -> this.displayAttachments());
            UIModelAnimationFormPanel.this.animate(this.attachment, anchor, () -> false, (Anchor a) ->
                this.attachment.label = UIKeys.FILM_PROPERTIES_TARGET_ATTACHMENT.format(a == null || a.attachment.isEmpty() ? "-" : a.attachment));

            this.translate = new UIToggle(UIKeys.TRANSFORMS_TRANSLATE, (b) -> this.edit((a) -> a.translate = b.getValue()));
            UIModelAnimationFormPanel.this.animate(this.translate, anchor, () -> false, (Anchor a) -> this.translate.setValue(a != null && a.translate));

            this.scale = new UIToggle(UIKeys.TRANSFORMS_SCALE, (b) -> this.edit((a) -> a.scale = b.getValue()));
            UIModelAnimationFormPanel.this.animate(this.scale, anchor, () -> false, (Anchor a) -> this.scale.setValue(a != null && a.scale));

            /* No viewport gizmo (targets don't re-parent the form): numeric offset only, so no enableHotkeys/hotkeyDrag */
            this.transform = new UIPropTransform();
            UIModelAnimationFormPanel.this.decorateAnimatable(this.transform, anchor);
            this.transform.callbacks(
                () ->
                {
                    this.retargetTransform();

                    ValueAnchor resolved = anchor.get();

                    if (resolved != null)
                    {
                        resolved.preNotify();
                    }
                },
                () ->
                {
                    ValueAnchor resolved = anchor.get();

                    if (resolved != null)
                    {
                        resolved.postNotify();
                    }
                }
            );
            this.transform.editStart(this::retargetTransform);

            /* Playhead-following display: show whatever the anchor's offset is at the cursor, unless being edited */
            this.transform.add(new UIRenderable((context) ->
            {
                IFormFieldBinding binding = UIModelAnimationFormPanel.this.getFieldBinding();
                ValueAnchor resolved = anchor.get();

                if (binding != null && resolved != null && !this.transform.isEditing() && !this.transform.isInteracting())
                {
                    Anchor display = binding.displayTarget(resolved);

                    if (display != null)
                    {
                        this.transform.setTransform(display.transform);
                    }
                }
            }));

            this.section = new UISection(title);
            this.section.fields.add(this.actor, this.attachment, this.translate, this.scale, this.transform);
            this.section.rememberAs(rememberId);
        }

        public void setSectionEnabled(boolean enabled)
        {
            this.actor.setEnabled(enabled);
            this.attachment.setEnabled(enabled);
            this.translate.setEnabled(enabled);
            this.scale.setEnabled(enabled);
            this.transform.setEnabled(enabled);
        }

        private void edit(Consumer<Anchor> mutator)
        {
            ValueAnchor resolved = this.anchor.get();

            if (resolved != null)
            {
                UIModelAnimationFormPanel.this.editValue(resolved, mutator);
            }
        }

        /**
         * Re-point the transform editor at the anchor its edit must write into: the keyframe at
         * the playhead when animated or auto-keying, the authored static anchor otherwise. That
         * choice is {@link IFormFieldBinding#editTarget}'s alone — see {@link UIFormPanel#retarget}.
         */
        private void retargetTransform()
        {
            IFormFieldBinding binding = UIModelAnimationFormPanel.this.getFieldBinding();
            ValueAnchor resolved = this.anchor.get();

            if (binding == null || resolved == null)
            {
                return;
            }

            Anchor target = binding.editTarget(resolved);

            if (target != null && this.transform.getTransform() != target.transform)
            {
                this.transform.setTransform(target.transform);
            }
        }

        /** The anchor value shown at the playhead (a keyframe or interpolated copy in the film). */
        private Anchor current()
        {
            IFormFieldBinding binding = UIModelAnimationFormPanel.this.getFieldBinding();
            ValueAnchor resolved = this.anchor.get();

            if (resolved == null)
            {
                return null;
            }

            return binding != null ? binding.displayTarget(resolved) : resolved.get();
        }

        private void displayActors()
        {
            UIFilmPanel panel = UIModelAnimationFormPanel.this.getFilmPanel();
            Anchor a = this.current();

            if (panel != null && a != null)
            {
                AnchorPickers.displayActors(UIModelAnimationFormPanel.this.getContext(), panel.getController().getEntities(), a.replay, (actor) -> this.edit((an) -> an.replay = actor));
            }
        }

        private void displayAttachments()
        {
            UIFilmPanel panel = UIModelAnimationFormPanel.this.getFilmPanel();
            Anchor a = this.current();

            if (panel != null && a != null)
            {
                AnchorPickers.displayAttachments(panel, a.replay, a.attachment, (attachment) -> this.edit((an) -> an.attachment = attachment));
            }
        }
    }
}
