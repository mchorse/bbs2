package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayLayer;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.states.StateProperties;
import mchorse.bbs_mod.forms.values.ValueAnchor;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.forms.editors.IFormEditorHost;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.UIAnchorFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIGeneralFormPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.utils.Pair;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.function.Supplier;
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

    public BaseKeyframeFactoryValue<?> getEditedProperty()
    {
        if (this.editor == null)
        {
            return null;
        }

        UIFormPanel<?> active = this.filmPanel.parameters.getActiveFormPanel();

        if (active == null)
        {
            return null;
        }

        if (active instanceof UIAnchorFormPanel)
        {
            return this.editor.form.anchor;
        }

        if (active instanceof UIGeneralFormPanel)
        {
            return this.editor.form.transform;
        }

        return this.editor.getGizmoProperty();
    }

    /**
     * Pin the edited property's runtime to the gizmo transform. Apply would
     * otherwise interpolate toward later keys and pull the limb off the gizmo.
     * The live value is folded into the composite (live base plus layers, or
     * interpolated base plus the live layer offset) so the rest of the pose
     * is not dropped.
     */
    public void holdEditedGizmoPose()
    {
        UIPropTransform transform = this.getGizmoTransform();
        BaseKeyframeFactoryValue<?> property = this.getEditedProperty();

        if (transform == null || !transform.isEditing() || property == null || transform.getTransform() == null)
        {
            return;
        }

        /* The gizmo writes a Transform. The anchor property is the wrapping
         * Anchor that owns that transform; pin that same Anchor so render still
         * sees an Anchor (not the nested Transform). */
        if (property instanceof ValueAnchor valueAnchor)
        {
            Anchor live = this.editor != null && this.editor.anchorPanel != null
                ? this.editor.anchorPanel.getEditAnchor() : null;

            if (live != null)
            {
                this.pinRuntime(valueAnchor, live);

                return;
            }
        }

        this.pinRuntime(property, transform.getTransform());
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

        this.filmPanel.parameters.focusFormTab(UIReplaysEditorUtils.panelClassForTrack(form, sheet.id));
    }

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
         * bone. Pin the live Anchor the gizmo writes; applying the animation cluster
         * here would replace runtime with a copy and freeze the drag. */
        if (this.isAnchorPanelActive() && replay != null && entity != null)
        {
            this.editor.anchorPanel.prepareForGizmo();

            ValueAnchor property = this.editor.form.anchor;
            Anchor live = this.editor.anchorPanel.getEditAnchor();
            Supplier<Matrix4f> matrixSampler = () ->
            {
                if (live != null)
                {
                    this.pinRuntime(property, live);
                }

                Matrix4f m = BaseFilmController.getGizmoAnchorCompositeMatrix(
                    this.filmPanel.getController().getEntities(),
                    entity,
                    replay,
                    camera.position.x,
                    camera.position.y,
                    camera.position.z,
                    transition
                );

                return m == null ? new Matrix4f() : m;
            };

            drag.setRotateAxes(GizmoDrag.computeRotateAxes(transform.getTransform(), matrixSampler));
            drag.setJacobian(GizmoDrag.computeTranslateJacobian(
                transform.getTransform(),
                () -> matrixSampler.get().getTranslation(new Vector3f())
            ));

            if (live != null)
            {
                this.pinRuntime(property, live);
            }

            return drag;
        }

        boolean general = this.isGeneralPanelActive();
        String bonePath = this.editor == null ? null : (general ? FormUtils.getPath(this.editor.form) : this.editor.getGizmoBonePath());

        if (replay == null || entity == null || bonePath == null)
        {
            return drag;
        }

        BaseKeyframeFactoryValue<?> gizmoProperty = general ? this.editor.form.transform : this.editor.getGizmoProperty();

        /* Each sample pins the live offset onto the rest of the composite
         * (static pose, base animation, other layers). Pointing runtime at the
         * offset itself would drop that composite. */
        Supplier<Matrix4f> matrixSampler = () ->
        {
            if (gizmoProperty != null)
            {
                this.pinRuntime(gizmoProperty, transform.getTransform());
            }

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

        drag.setRotateAxes(GizmoDrag.computeRotateAxes(transform.getTransform(), matrixSampler));
        drag.setJacobian(GizmoDrag.computeTranslateJacobian(
            transform.getTransform(),
            () -> matrixSampler.get().getTranslation(new Vector3f())
        ));

        if (gizmoProperty != null)
        {
            this.pinRuntime(gizmoProperty, transform.getTransform());
        }

        return drag;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void pinRuntime(BaseKeyframeFactoryValue property, Object live)
    {
        Replay replay = this.filmPanel.getEditorState().getReplay();

        if (replay == null)
        {
            pointRuntimeAt(property, live);

            return;
        }

        List<ReplayLayer> layers = replay.layers.getList();
        int index = this.filmPanel.getEditorState().getActiveLayer();
        ReplayLayer layer = index >= 0 && index < layers.size() ? layers.get(index) : null;

        replay.layers.applyLive(property, FormUtils.getPropertyPath(property), this.getApplyTick(), replay.animation, layer, live);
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
        return this.getApplyTick();
    }

    private float getApplyTick()
    {
        Replay replay = this.filmPanel.getEditorState().getReplay();
        float delta = this.getTransition();
        int tick = this.filmPanel.getCursor();

        return (replay == null ? tick : replay.getTick(tick)) + delta;
    }

    private float getTransition()
    {
        UIContext context = this.filmPanel.getContext();

        return this.filmPanel.isRunning() && context != null ? context.getTransition() : 0F;
    }
}
