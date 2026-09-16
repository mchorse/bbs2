package mchorse.bbs_mod.ui.forms.editors.panels;

import io.netty.util.collection.IntObjectMap;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.film.AnchorRebase;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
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
import mchorse.bbs_mod.ui.utils.AnchorPickers;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.List;
import java.util.function.Consumer;
public class UIAnchorFormPanel extends UIFormPanel<Form>
{
    public UIButton actor;
    public UIButton attachment;
    public UIToggle keepTransform;
    public UIToggle translate;
    public UIToggle scale;
    public UIPropTransform transform;

    private Anchor editAnchor;

    public UIAnchorFormPanel(UIForm editor)
    {
        super(editor);

        this.actor = new UIButton(UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ACTOR, (b) -> this.displayActors());
        this.decorateAnimatable(this.actor, () -> this.form.anchor);
        this.attachment = new UIButton(UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ATTACHMENT, (b) -> this.displayAttachments());
        this.decorateAnimatable(this.attachment, () -> this.form.anchor);

        this.keepTransform = new UIToggle(UIKeys.GENERIC_KEYFRAMES_ANCHOR_KEEP_TRANSFORM, BBSSettings.anchorKeepTransform.get(), (b) -> BBSSettings.anchorKeepTransform.set(b.getValue()));
        this.keepTransform.tooltip(UIKeys.GENERIC_KEYFRAMES_ANCHOR_KEEP_TRANSFORM_TOOLTIP);

        this.translate = new UIToggle(UIKeys.TRANSFORMS_TRANSLATE, (b) -> this.retarget((anchor) -> anchor.translate = b.getValue()));
        this.animate(this.translate, () -> this.form.anchor, () -> false, (Anchor anchor) -> this.translate.setValue(anchor.translate));
        this.scale = new UIToggle(UIKeys.TRANSFORMS_SCALE, (b) -> this.retarget((anchor) -> anchor.scale = b.getValue()));
        this.animate(this.scale, () -> this.form.anchor, () -> false, (Anchor anchor) -> this.scale.setValue(anchor.scale));

        this.transform = new UIPropTransform();
        this.transform.enableHotkeys();
        this.decorateAnimatable(this.transform, () -> this.form.anchor);
        this.transform.callbacks(
            () ->
            {
                this.retargetTransform();
                this.form.anchor.preNotify();
            },
            this::commitTransform
        );
        this.transform.editStart(this::retargetTransform);
        this.transform.editEnd(this::finishGizmo);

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

        target.fields.add(this.actor, this.attachment, this.keepTransform, this.translate, this.scale);
        target.rememberAs("form_anchor_target");

        UISection transform = new UISection(UIKeys.FORMS_EDITORS_GENERAL_SECTION_TRANSFORM);

        transform.fields.add(this.transform);
        transform.rememberAs("form_anchor_transform");

        this.options.add(target, transform);
    }

    public void prepareForGizmo()
    {
        this.retargetTransform();
    }

    public Anchor getEditAnchor()
    {
        return this.editAnchor;
    }

    private void retargetTransform()
    {
        IFormFieldBinding binding = this.getFieldBinding();

        if (binding == null || this.form == null)
        {
            return;
        }

        this.editAnchor = binding.editTarget(this.form.anchor);

        if (this.editAnchor != null)
        {
            this.transform.setTransform(this.editAnchor.transform);
        }
    }

    private void commitTransform()
    {
        if (this.form == null)
        {
            return;
        }

        Transform live = this.transform.getTransform();

        if (live == null)
        {
            this.form.anchor.postNotify();

            return;
        }

        this.editValue(this.form.anchor, (anchor) ->
        {
            if (anchor != null && anchor.transform != live)
            {
                anchor.transform.copy(live);
            }
        });
    }

    private void finishGizmo()
    {
        this.commitTransform();

        if (this.form != null)
        {
            this.form.anchor.setRuntimeValue(null);
        }
    }

    private void displayActors()
    {
        UIFilmPanel panel = this.getFilmPanel();

        if (panel != null)
        {
            AnchorPickers.displayActors(this.getContext(), panel.getController().getEntities(), this.currentAnchor().replay, this::setActor);
        }
    }

    private void displayAttachments()
    {
        UIFilmPanel panel = this.getFilmPanel();

        if (panel != null)
        {
            Anchor anchor = this.currentAnchor();

            AnchorPickers.displayAttachments(panel, anchor.replay, anchor.attachment, this::setAttachment);
        }
    }

    private void setActor(int actor)
    {
        this.retarget((anchor) -> anchor.replay = actor);
    }

    private void setAttachment(String attachment)
    {
        this.retarget((anchor) -> anchor.attachment = attachment);
    }

    private void retarget(Consumer<Anchor> change)
    {
        Anchor from = this.currentAnchor().copy();
        Anchor to = from.copy();

        change.accept(to);

        boolean rebased = BBSSettings.anchorKeepTransform.get() && !from.hasSameTarget(to) && this.rebase(from, to);

        this.editValue(this.form.anchor, (anchor) ->
        {
            change.accept(anchor);

            if (rebased)
            {
                anchor.transform.copy(to.transform);
            }
        });

        if (rebased)
        {
            this.transform.setTransform(this.currentAnchor().transform);
        }
    }

    private boolean rebase(Anchor from, Anchor to)
    {
        UIFilmPanel panel = this.getFilmPanel();
        Replay replay = panel == null ? null : panel.getEditorState().getReplay();

        if (replay == null)
        {
            return false;
        }

        IntObjectMap<IEntity> entities = panel.getController().getEntities();
        IEntity entity = entities.get(panel.getData().replays.getList().indexOf(replay));

        return AnchorRebase.keepWorldTransform(entities, entity, replay, 0F, from, to);
    }

    private Anchor currentAnchor()
    {
        IFormFieldBinding binding = this.getFieldBinding();

        return binding != null ? binding.displayTarget(this.form.anchor) : this.form.anchor.get();
    }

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

        this.transform.setTransform(anchor.transform);

        this.options.resize();
    }
}
