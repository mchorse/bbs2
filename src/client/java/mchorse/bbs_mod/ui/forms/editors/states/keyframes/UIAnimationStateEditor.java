package mchorse.bbs_mod.ui.forms.editors.states.keyframes;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.states.AnimationState;
import mchorse.bbs_mod.forms.states.StateProperties;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeGroup;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIListOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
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

/**
 * The animation-state dope sheet: a bottom strip listing the active state's
 * animated tracks, split into collapsible <b>Pose</b> (bone) and <b>Form</b>
 * (property) groups. Value editing is done in the form's own property panels
 * (which key the state at the playhead via {@link StateFormFieldBinding}); this
 * strip is a pure timeline for selecting, moving and baking keyframes.
 *
 * <p>Mirrors the film's replays editor: nothing is present up front — a property
 * shows a row only once a track is inserted (right-click a field, the field
 * insert-frame key, or the timeline's "Add keyframe track" menu), and by default
 * field edits touch the static value. New/removed tracks bump
 * {@link UIFormEditor#tracksRevision()}, which {@link #reconcile()} watches to
 * rebuild the rows.</p>
 */
public class UIAnimationStateEditor extends UIElement
{
    public UIKeyframeEditor keyframeEditor;

    public UIFormEditor editor;

    private AnimationState state;
    private int builtTracksRevision = -1;

    public UIAnimationStateEditor(UIFormEditor editor)
    {
        this.editor = editor;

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

    /** Rebuild the rows when a track was inserted or removed since the last build. */
    private void reconcile()
    {
        if (this.editor.tracksRevision() != this.builtTracksRevision)
        {
            this.build();
        }
    }

    /**
     * Clicking a keyframe (without dragging it) brings up the form properties tab that edits
     * the clicked track, reusing the form editor's shared dispatch — the same behaviour as the
     * film's replay dope sheet.
     */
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
        /* The rows are recreated on every rebuild (a track added/removed, a body part navigated
         * to), but the channels persist, so remember which keyframes were selected and re-select
         * them on the new rows — clicking a keyframe to open its tab must not deselect it. */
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
        this.keyframeEditor.view.context((menu) ->
            menu.action(Icons.ADD, UIKeys.FILM_PROPERTY_TRACK_ADD, this::openAddTrackOverlay).order(-2)
        );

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

        if (form instanceof ModelForm modelForm)
        {
            UIReplaysEditorUtils.addBoneTrackSheets(modelForm, this.state.properties, poseSheets);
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

    /**
     * Offer every property the state could animate but doesn't yet; picking one
     * inserts a keyframe track (seeded at the playhead so nothing visibly changes)
     * and its row appears on the next rebuild.
     */
    private void openAddTrackOverlay()
    {
        IFormFieldBinding binding = this.editor.getFieldBinding();

        if (this.state == null || binding == null)
        {
            return;
        }

        Map<String, Runnable> candidates = new LinkedHashMap<>();

        this.collectCandidates(this.editor.form, binding, candidates);

        if (candidates.isEmpty())
        {
            return;
        }

        UIListOverlayPanel overlay = new UIListOverlayPanel(UIKeys.FILM_PROPERTY_TRACK_ADD, (label) ->
        {
            Runnable add = candidates.get(label);

            if (add != null)
            {
                add.run();
            }
        });

        overlay.addValues(candidates.keySet());
        overlay.list.list.sort();

        UIOverlay.addOverlay(this.getContext(), overlay);
    }

    /**
     * Every not-yet-animated animatable property in the form tree, keyed by its
     * label. Bones are listed by name and materialized only when picked, so merely
     * opening the overlay doesn't create leaves.
     */
    private void collectCandidates(Form form, IFormFieldBinding binding, Map<String, Runnable> out)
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

            if (value instanceof BaseKeyframeFactoryValue<?> property && !binding.isAnimated(property))
            {
                out.put(FormUtils.getPropertyPath(property), () -> binding.addTrack(property));
            }
        }

        if (form instanceof ModelForm modelForm)
        {
            ModelInstance model = ModelFormRenderer.getModel(modelForm);

            if (model != null)
            {
                String path = FormUtils.getPath(modelForm);

                for (String bone : model.model.getGroupKeysInHierarchyOrder())
                {
                    if (PoseBones.isHidden(model.config.disabledBones.get(), bone))
                    {
                        continue;
                    }

                    String boneKey = StateProperties.toBoneKey(path, bone);

                    if (!this.state.properties.isAnimated(boneKey))
                    {
                        String label = path.isEmpty() ? "pose/" + bone : path + "/pose/" + bone;

                        out.put(label, () -> binding.addTrack(modelForm.pose.getOrCreateQuiet(bone)));
                    }
                }
            }
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            this.collectCandidates(part.getForm(), binding, out);
        }
    }
}
