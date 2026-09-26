package mchorse.bbs_mod.ui.forms.editors.states.keyframes;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.IBoneHierarchy;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.IPosedForm;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.states.AnimationState;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIAddKeyframeUtils;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeGroup;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.pose.PoseBones;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
public class UIAnimationStateEditor extends UIElement
{
    public UIKeyframeEditor keyframeEditor;

    public UIFormEditor editor;

    private AnimationState state;
    private int builtTracksRevision = -1;

    /** Re-select, on the freshly built rows, the keyframes that were selected before the rebuild. */
    private static void restoreSelection(Map<KeyframeChannel, List<Keyframe>> selection, List<UIKeyframeSheet> sheets)
    {
        for (UIKeyframeSheet sheet : sheets)
        {
            List<Keyframe> keyframes = selection.get(sheet.channel);

            if (keyframes != null)
            {
                for (Keyframe keyframe : keyframes)
                {
                    sheet.selection.add(keyframe);
                }
            }
        }
    }

    /** Separate different forms' runs of tracks within a group with a divider line. */
    private static void markFormSeparators(List<UIKeyframeSheet> sheets)
    {
        Form lastForm = null;
        boolean first = true;

        for (UIKeyframeSheet sheet : sheets)
        {
            Form form = UIReplaysEditor.getSheetForm(sheet);

            if (!first && !Objects.equals(lastForm, form))
            {
                sheet.separator = true;
            }

            lastForm = form;
            first = false;
        }
    }

    public UIAnimationStateEditor(UIFormEditor editor)
    {
        this.editor = editor;

        this.keys().register(Keys.KEYFRAMES_ADD_KEYFRAME, this::openAddKeyframeMenu).inside().active(() -> this.keyframeEditor != null && !Gizmo.INSTANCE.isEditing()).category(UIKeys.KEYFRAMES_KEYS_CATEGORY);

        /* Drag the strip's top edge to resize its height */
        UIDraggable draggable = new UIDraggable((context) ->
        {
            UIElement parent = this.getParent();
            float fy = -(context.mouseY - parent.area.ey()) / (float) parent.area.h;

            BBSSettings.editorLayoutSettings.setStateEditorSizeV(MathUtils.clamp(fy, 0.15F, 0.9F));
            this.editor.refreshStateLayout();
        });
        draggable.cursors(GLFW.GLFW_VRESIZE_CURSOR, GLFW.GLFW_VRESIZE_CURSOR);
        draggable.relative(this).x(0.5F).y(0F).w(40).h(6).anchor(0.5F, 0.5F);

        this.add(draggable);
    }

    @Override
    public void render(UIContext context)
    {
        this.reconcile();
        this.area.render(context.batcher, BBSColors.a0());

        super.render(context);
    }

    public AnimationState getState()
    {
        return this.state;
    }

    public void setState(AnimationState state)
    {
        this.state = state;
        this.build();
    }

    private void reconcile()
    {
        if (this.editor.tracksRevision() != this.builtTracksRevision)
        {
            this.build();
        }
    }

    private void focusPickedKeyframe(Keyframe keyframe)
    {
        if (keyframe == null || this.keyframeEditor == null)
        {
            return;
        }

        UIKeyframeSheet sheet = this.keyframeEditor.view.getGraph().getSheet(keyframe);

        if (sheet != null)
        {
            this.editor.focusSheet(sheet);
        }
    }

    private void build()
    {
        UIKeyframes lastEditor = null;
        Map<KeyframeChannel, List<Keyframe>> selection = this.captureSelection();

        if (this.keyframeEditor != null)
        {
            lastEditor = this.keyframeEditor.view;

            this.keyframeEditor.removeFromParent();
            this.keyframeEditor = null;
        }

        this.builtTracksRevision = this.editor.tracksRevision();

        if (this.state == null)
        {
            this.resize();

            return;
        }

        List<UIKeyframeSheet> formSheets = new ArrayList<>();
        List<UIKeyframeSheet> poseSheets = new ArrayList<>();

        this.collectSheets(this.editor.form, formSheets, poseSheets);

        restoreSelection(selection, poseSheets);
        restoreSelection(selection, formSheets);

        markFormSeparators(poseSheets);
        markFormSeparators(formSheets);

        /* The editor exists even with no tracks: its context menu is where the
         * first keyframe track gets added */
        this.keyframeEditor = new UIKeyframeEditor((consumer) -> new UIAnimationStateKeyframes(this.editor, consumer), this::focusPickedKeyframe);
        this.keyframeEditor.full(this);
        this.keyframeEditor.setUndoId("form_animation_state_keyframe_editor");

        if (lastEditor != null)
        {
            this.keyframeEditor.view.copyViewport(lastEditor);
        }

        this.keyframeEditor.view.duration(() -> this.state.duration.get());
        this.keyframeEditor.view.context((menu) -> menu.action(Icons.ADD, UIKeys.FILM_ADD_KEYFRAME, this::openAddKeyframeMenu).order(-2));

        this.addGroup(UIReplaysEditor.TimelineSection.POSE.label, UIReplaysEditor.TimelineSection.POSE.color, "state_timeline_pose", poseSheets);
        this.addGroup(UIReplaysEditor.TimelineSection.FORM.label, UIReplaysEditor.TimelineSection.FORM.color, "state_timeline_form", formSheets);

        this.add(this.keyframeEditor);
        this.resize();

        if (lastEditor == null)
        {
            this.keyframeEditor.view.resetView();
        }
    }

    /** Mount one collapsible group of sheets (skipped when empty), its collapse state persisted under {@code id}. */
    private void addGroup(IKey title, int color, String id, List<UIKeyframeSheet> sheets)
    {
        if (sheets.isEmpty())
        {
            return;
        }

        UIKeyframeGroup group = new UIKeyframeGroup(title, color);

        group.collapsed = false;
        group.rememberAs(id);

        for (UIKeyframeSheet sheet : sheets)
        {
            group.add(sheet);
        }

        this.keyframeEditor.view.addElement(group);
    }

    /**
     * Gather the active state's animated tracks across the form tree: a form
     * property leaf gets a row only when the state has a channel for it, and a
     * model form contributes its animated bone tracks (see
     * {@link UIReplaysEditorUtils#addBoneTrackSheets}).
     */
    private void collectSheets(Form form, List<UIKeyframeSheet> formSheets, List<UIKeyframeSheet> poseSheets)
    {
        if (form == null)
        {
            return;
        }

        boolean nested = form.getParentForm() != null;

        for (BaseValue value : form.getAll())
        {
            /* There is no need to animate body part anchor properties */
            if (!value.isVisible() || (nested && value.getId().equals("anchor")))
            {
                continue;
            }

            if (value instanceof BaseKeyframeFactoryValue<?> property)
            {
                String key = FormUtils.getPropertyPath(property);
                KeyframeChannel channel = this.state.properties.getChannel(key);

                if (channel != null)
                {
                    formSheets.add(new UIKeyframeSheet(key, IKey.constant(key), UIReplaysEditor.getColor(key), false, channel, property).icon(UIReplaysEditor.getIcon(key)));
                }
            }
        }

        if (form instanceof IPosedForm)
        {
            UIReplaysEditorUtils.addBoneTrackSheets(form, this.state.properties, poseSheets);
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            this.collectSheets(part.getForm(), formSheets, poseSheets);
        }
    }

    /** Snapshot the selected keyframes of the current rows, keyed by their channel (which survives the rebuild). */
    private Map<KeyframeChannel, List<Keyframe>> captureSelection()
    {
        Map<KeyframeChannel, List<Keyframe>> selection = new HashMap<>();

        if (this.keyframeEditor != null)
        {
            for (UIKeyframeSheet sheet : this.keyframeEditor.view.getGraph().getSheets())
            {
                if (sheet.selection.hasAny())
                {
                    selection.put(sheet.channel, new ArrayList<>(sheet.selection.getSelected()));
                }
            }
        }

        return selection;
    }

    private void openAddKeyframeMenu()
    {
        if (this.state == null || this.editor.getFieldBinding() == null)
        {
            return;
        }

        Map<String, Runnable> candidates = new LinkedHashMap<>();

        this.collectCandidates(this.editor.form, candidates);
        UIAddKeyframeUtils.openMenu(this.getContext(), "animation_state_add_keyframe", candidates.entrySet(), Map.Entry::getKey, (candidate) -> candidate.getValue().run());
    }

    private void addKeyframe(BaseKeyframeFactoryValue<?> property)
    {
        IFormFieldBinding binding = this.editor.getFieldBinding();

        if (this.state == null || binding == null || property == null)
        {
            return;
        }

        if (!binding.isAnimated(property))
        {
            binding.addTrack(property);
        }

        this.reconcile();

        Keyframe keyframe = UIAddKeyframeUtils.insertAndReveal(this.keyframeEditor, FormUtils.getPropertyPath(property), this.editor.getCursor());

        this.focusPickedKeyframe(keyframe);
    }

    private void collectCandidates(Form form, Map<String, Runnable> out)
    {
        if (form == null)
        {
            return;
        }

        boolean nested = form.getParentForm() != null;

        for (BaseValue value : form.getAll())
        {
            if (!value.isVisible() || (nested && value.getId().equals("anchor")))
            {
                continue;
            }

            if (value instanceof BaseKeyframeFactoryValue<?> property)
            {
                out.put(FormUtils.getPropertyPath(property), () -> this.addKeyframe(property));
            }
        }

        if (form instanceof IPosedForm posedForm)
        {
            ModelInstance model = form instanceof ModelForm modelForm ? ModelFormRenderer.getModel(modelForm) : null;
            IBoneHierarchy hierarchy = FormUtilsClient.getBoneHierarchy(form);

            if (hierarchy != null)
            {
                String path = FormUtils.getPath(form);

                for (String bone : hierarchy.getGroupKeysInHierarchyOrder())
                {
                    if (PoseBones.isHidden(model == null ? null : model.config.bones, bone))
                    {
                        continue;
                    }

                    String label = path.isEmpty() ? "pose/" + bone : path + "/pose/" + bone;

                    out.put(label, () -> this.addKeyframe(posedForm.getPose().getOrCreateQuiet(bone)));
                }
            }
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            this.collectCandidates(part.getForm(), out);
        }
    }
}
