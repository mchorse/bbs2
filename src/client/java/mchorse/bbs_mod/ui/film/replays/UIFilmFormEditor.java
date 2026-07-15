package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.states.StateProperties;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.forms.editors.IFormEditorHost;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.UIAnchorFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIGeneralFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIIKFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIModelFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIPhysicsFormPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.utils.Pair;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.Supplier;

/**
 * Inline form editor of the film editor: owns a headless {@link UIForm} for the
 * selected replay's live form and serves as the film-side {@link IFormEditorHost}.
 * The {@link UIForm} carries the category panels (pose, IK, physics, …) and their
 * lifecycle (startEdit/finishEdit); the unified parameters panel presents each
 * panel's options column as its own tab. Editing happens against the film's own
 * preview viewport: the form renders in the scene, the film viewport gizmo drags
 * the form/bone, and viewport picking focuses bones here.
 *
 * As the host, it supplies the replay's scene entity, gizmo drags built from the
 * film camera and the composite bone matrix (entity placement × bone) — mirroring
 * {@code UIReplaysEditorUtils.buildFilmGizmoDrag} — and the field binding that
 * auto-keys panel edits at the playhead.
 */
public class UIFilmFormEditor implements IFormEditorHost
{
    private final UIFilmPanel filmPanel;
    private final FilmFormFieldBinding fieldBinding;

    public UIForm editor;

    public UIFilmFormEditor(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;
        this.fieldBinding = new FilmFormFieldBinding(filmPanel);
    }

    @Override
    public IFormFieldBinding getFieldBinding()
    {
        return this.fieldBinding;
    }

    private Form getRootForm()
    {
        /* The selected replay comes straight from the editor state — syncEditor
         * reconciles the editor against it on demand */
        return this.filmPanel.getEditorState().getForm();
    }

    /**
     * The bone (matrix-cache key + transform space) the film viewport gizmo should
     * target in replay mode, or null when there's nothing to drag.
     */
    public Pair<String, TransformSpace> getBone()
    {
        this.syncEditor();

        if (this.editor == null)
        {
            return null;
        }

        /* The anchor tab has no model bone: its transform parents the whole form, so
         * the gizmo goes through the anchor path instead (see isAnchorGizmoActive) */
        if (this.isAnchorPanelActive())
        {
            return null;
        }

        /* The General tab edits the form's own transform, so the gizmo sits at the form's
         * root frame rather than a model bone (which UIModelForm forces via getGizmoBonePath). */
        if (this.isGeneralPanelActive())
        {
            return new Pair<>(FormUtils.getPath(this.editor.form), this.editor.generalPanel.transform.getSpace());
        }

        UIPropTransform transform = this.editor.getGizmoTransform();
        String path = this.editor.getGizmoBonePath();

        if (transform == null || path == null)
        {
            return null;
        }

        return new Pair<>(path, transform.getSpace());
    }

    public UIPropTransform getGizmoTransform()
    {
        this.syncEditor();

        if (this.editor == null)
        {
            return null;
        }

        if (this.isAnchorPanelActive())
        {
            return this.editor.anchorPanel.transform;
        }

        if (this.isGeneralPanelActive())
        {
            return this.editor.generalPanel.transform;
        }

        return this.editor.getGizmoTransform();
    }

    /** Whether the anchor editor tab is the active form tab, so the gizmo drives its offset transform. */
    public boolean isAnchorPanelActive()
    {
        this.syncEditor();

        if (this.editor == null || this.editor.anchorPanel == null)
        {
            return false;
        }

        UIFormPanel<?> active = this.filmPanel.parameters.getActiveFormPanel();

        return active instanceof UIAnchorFormPanel;
    }

    /**
     * Whether the General tab is the active form tab, so the gizmo drives the form's
     * own transform (form.transform) positioned at the form root — instead of the model's
     * selected pose bone, which UIModelForm's gizmo overrides would otherwise force.
     */
    public boolean isGeneralPanelActive()
    {
        this.syncEditor();

        if (this.editor == null || this.editor.generalPanel == null)
        {
            return false;
        }

        UIFormPanel<?> active = this.filmPanel.parameters.getActiveFormPanel();

        return active instanceof UIGeneralFormPanel;
    }

    /** The transform space the anchor gizmo should be oriented in (mirrors the anchor tab's toggle). */
    public TransformSpace getAnchorSpace()
    {
        return this.isAnchorPanelActive() ? this.editor.anchorPanel.transform.getSpace() : TransformSpace.PARENT;
    }

    /**
     * Focus a form/bone picked in the film viewport: switch the category panels to
     * the picked (sub)form, route the bone into the panel that can select it
     * (mirroring {@code UIFormEditor.pickFormBone}), and bring the matching
     * category tab up.
     */
    public void pickFormBone(Form form, String bone)
    {
        this.syncEditor();

        Form root = this.getRootForm();

        if (root == null || form == null || FormUtils.getRoot(form) != root)
        {
            return;
        }

        Class<?> activePanel = this.editor == null ? null : this.editor.getActivePanelClass();

        if (this.editor == null || this.editor.form != form)
        {
            this.switchEditor(form, activePanel);
        }

        if (this.editor != null && bone != null && !bone.isEmpty())
        {
            this.editor.pickBoneFromViewport(bone, activePanel);
            this.filmPanel.parameters.focusFormTab(this.editor.getActivePanelClass());
        }
    }

    /**
     * Focus the form properties tab that edits the given dope sheet track: switch the
     * inline editor onto the track's owning (sub)form, then bring up the matching
     * category tab - the pose editor (with the bone selected) for a per-bone or whole
     * pose track, the anchor / IK / physics tabs for those clusters, the model tab for
     * material tracks, and the form's default tab for anything else. Replay-level tracks
     * (entity transform, curated props) have no owning form and are ignored.
     */
    public void focusSheet(UIKeyframeSheet sheet)
    {
        this.syncEditor();

        Form root = this.getRootForm();
        /* Property-backed tracks resolve their form from the leaf; property-less
         * tracks (IK/physics controls, material) carry it on the sheet directly. */
        Form form = sheet.property != null ? FormUtils.getForm(sheet.property) : sheet.form;

        if (root == null || form == null || FormUtils.getRoot(form) != root)
        {
            return;
        }

        this.editForm(form);

        if (this.editor == null)
        {
            return;
        }

        StateProperties.ParsedPath bone = StateProperties.parseBoneKey(sheet.id);

        if (bone != null)
        {
            /* Per-bone pose track: select the bone in the pose editor. A null preferred
             * panel forces the pose tab rather than keeping a bone-list tab (IK/physics). */
            this.editor.pickBoneFromViewport(bone.name(), null);
            this.filmPanel.parameters.focusFormTab(this.editor.getActivePanelClass());

            return;
        }

        this.filmPanel.parameters.focusFormTab(panelClassForTrack(form, sheet.id));
    }

    /** Map a non-bone dope sheet track id to the form category tab that edits it (null = the form's default tab). */
    private static Class<?> panelClassForTrack(Form form, String id)
    {
        /* Whole-pose and per-material texture tracks are edited in the model tab */
        if (StateProperties.isWholePoseKey(id) || StateProperties.parseMaterialKey(id) != null)
        {
            return UIModelFormPanel.class;
        }

        if (form instanceof ModelForm model)
        {
            if (id.equals(FormUtils.getPropertyPath(model.ikControls)))
            {
                return UIIKFormPanel.class;
            }

            if (id.equals(FormUtils.getPropertyPath(model.physicsControls)) || id.equals(FormUtils.getPropertyPath(model.windControl)))
            {
                return UIPhysicsFormPanel.class;
            }
        }

        /* Anchor is a base-form property with its own film-only tab */
        if (id.equals(FormUtils.getPropertyPath(form.anchor)))
        {
            return UIAnchorFormPanel.class;
        }

        /* Base form properties (transform, visibility, lighting, ...) are edited in General */
        if (isGeneralFormProperty(form, id))
        {
            return UIGeneralFormPanel.class;
        }

        return null;
    }

    /** The animatable base-Form properties edited by the General tab, common to every form type. */
    private static boolean isGeneralFormProperty(Form form, String id)
    {
        return id.equals(FormUtils.getPropertyPath(form.transform))
            || id.equals(FormUtils.getPropertyPath(form.visible))
            || id.equals(FormUtils.getPropertyPath(form.lighting))
            || id.equals(FormUtils.getPropertyPath(form.shaderShadow))
            || id.equals(FormUtils.getPropertyPath(form.additiveColor))
            || id.equals(FormUtils.getPropertyPath(form.uiScale));
    }

    /**
     * Switch the inline editor to a (sub)form of the current replay's form tree —
     * the body-part navigator's entry point. Only descends into a form that
     * actually belongs to the edited replay, keeping the user's active category.
     */
    public void editForm(Form form)
    {
        this.syncEditor();

        Form root = this.getRootForm();

        if (root == null || form == null || FormUtils.getRoot(form) != root)
        {
            return;
        }

        if (this.editor == null || this.editor.form != form)
        {
            this.switchEditor(form, this.editor == null ? null : this.editor.getActivePanelClass());
        }
    }

    /**
     * Rebuild the editor for the given (sub)form. The {@link UIForm} is used
     * headless: it owns the panels, their lifecycle (startEdit/finishEdit) and the
     * host wiring, while the parameters panel presents the panels as tabs.
     * {@code preferredPanel} keeps the user's category across (sub)form switches.
     */
    private void switchEditor(Form form, Class<?> preferredPanel)
    {
        if (this.editor != null)
        {
            this.editor.finishEdit();
            this.editor = null;
        }

        UIForm editor = form == null ? null : UIFormEditor.createPanel(form);

        if (editor != null)
        {
            this.editor = editor;

            /* The UIForm stays detached (only the panels' options attach as tabs),
             * so it carries no undo id — the widgets participate through the tabs */
            editor.setEditor(this);
            editor.registerFilmPanels(form);
            editor.startEdit(form, preferredPanel);
        }
    }

    /**
     * Rebuild the editor when the edited form no longer belongs to the current
     * replay's form tree. Covers replay switches, form swaps through the picker, and
     * undo/redo replacing the form instance. Public so undo application can sync
     * eagerly before stale UI undo data reaches the panel widgets (see
     * {@code UIFilmPanel.applyUndoData}).
     */
    public void syncEditor()
    {
        Form root = this.getRootForm();
        Form editingRoot = this.editor == null ? null : FormUtils.getRoot(this.editor.form);

        if (root != editingRoot)
        {
            this.switchEditor(root, this.editor == null ? null : this.editor.getActivePanelClass());
        }
    }

    public GizmoDrag buildGizmoDrag(UIPropTransform transform, float transition)
    {
        Camera camera = this.filmPanel.getCamera();
        GizmoDrag drag = GizmoDrag.fromRenderedGizmo(camera, this.filmPanel.preview.getViewport());

        if (drag == null || transform == null || transform.getTransform() == null)
        {
            return drag;
        }

        Replay replay = this.filmPanel.getEditorState().getReplay();
        IEntity entity = this.getTargetEntity();

        /* The anchor tab moves the whole form: point the transform at the playhead
         * anchor keyframe and sample the form's resolved anchor matrix instead of a
         * bone (mirrors the dope sheet anchor track's gizmo in UIReplaysEditorUtils). */
        if (this.isAnchorPanelActive() && replay != null && entity != null)
        {
            this.editor.anchorPanel.prepareForGizmo();
            UIReplaysEditorUtils.buildAnchorGizmoDrag(this.filmPanel, camera, drag, transform, replay, entity, transition);

            return drag;
        }

        boolean general = this.isGeneralPanelActive();
        String bonePath = this.editor == null ? null : (general ? FormUtils.getPath(this.editor.form) : this.editor.getGizmoBonePath());

        if (replay == null || entity == null || bonePath == null)
        {
            return drag;
        }

        /* Static form edits reach the bone matrices through collectMatrices re-applying
         * the live form state, so sampling the composite directly sees the perturbation. */
        Supplier<Matrix4f> matrixSampler = () ->
        {
            Matrix4f m = BaseFilmController.getGizmoBoneCompositeMatrix(
                this.filmPanel.getController().getEntities(),
                entity,
                replay,
                camera.position.x,
                camera.position.y,
                camera.position.z,
                transition,
                bonePath,
                true
            );

            return m == null ? new Matrix4f() : m;
        };

        /* collectMatrices renders the pose from the leaves' runtime values, so an
         * animated bone's runtime (a stale interpolated copy) hides the perturbations
         * the axis/Jacobian sampling applies to the transform — and the extracted axes
         * collapse to world. Point the runtime at the very object being perturbed so the
         * sampling sees it; the drag's own edits still auto-key through the transform's
         * callbacks, and the evaluator restores the runtime next frame. */
        BaseKeyframeFactoryValue<?> gizmoProperty = general ? this.editor.form.transform : this.editor.getGizmoProperty();

        /* Any cluster driving this bone (base or an additive layer) leaves a composite
         * runtime value on the leaf, so gate on that rather than a single cluster. */
        if (gizmoProperty != null && gizmoProperty.getRuntimeValue() != null)
        {
            pointRuntimeAt(gizmoProperty, transform.getTransform());
        }

        drag.setRotateAxes(GizmoDrag.computeRotateAxes(transform.getTransform(), matrixSampler));
        drag.setJacobian(GizmoDrag.computeTranslateJacobian(
            transform.getTransform(),
            () -> matrixSampler.get().getTranslation(new Vector3f())
        ));

        return drag;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void pointRuntimeAt(BaseKeyframeFactoryValue property, Object value)
    {
        property.setRuntimeValue(value);
    }

    /* IFormEditorHost implementation */

    @Override
    public IEntity getTargetEntity()
    {
        return this.filmPanel.getController().getCurrentEntity();
    }

    @Override
    public GizmoDrag buildHotkeyDrag(UIPropTransform transform)
    {
        return this.buildGizmoDrag(transform, this.getTransition());
    }

    @Override
    public float getSamplingTick()
    {
        return this.filmPanel.getCursor() + this.getTransition();
    }

    private float getTransition()
    {
        UIContext context = this.filmPanel.getContext();

        return this.filmPanel.isRunning() && context != null ? context.getTransition() : 0F;
    }
}
