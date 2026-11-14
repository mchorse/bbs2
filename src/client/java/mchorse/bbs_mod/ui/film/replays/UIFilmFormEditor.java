package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayLayer;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.states.StateProperties;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.forms.editors.IFormEditorHost;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.UIGeneralFormPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.function.Supplier;
public class UIFilmFormEditor implements IFormEditorHost
{
    private final UIFilmPanel filmPanel;
    private final FilmFormFieldBinding fieldBinding;

    public UIForm editor;

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void pointRuntimeAt(BaseKeyframeFactoryValue property, Object value)
    {
        property.setRuntimeValue(value);
    }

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

        if (this.editor == null || this.filmPanel.parameters.getActiveFormPanel() == null)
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

        if (this.editor == null || this.filmPanel.parameters.getActiveFormPanel() == null)
        {
            return null;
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

        this.pinRuntime(property, transform.getTransform());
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

    /**
     * Focus a form/bone picked in the film viewport: switch the category panels to
     * the picked (sub)form, route the bone into the panel that can select it
     * (mirroring {@code UIFormEditor.pickFormBone}), and bring the matching
     * category tab up. {@code additive} only applies within the same form.
     */
    public void pickFormBone(Form form, String bone, boolean additive)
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
            additive = false;

            this.switchEditor(form, activePanel);
        }

        if (this.editor != null && bone != null && !bone.isEmpty())
        {
            this.editor.pickBoneFromViewport(bone, activePanel, additive);
            this.filmPanel.parameters.focusFormTab(this.editor.getActivePanelClass());
        }
    }

    /**
     * Focus the form properties tab that edits the given dope sheet track: switch the
     * inline editor onto the track's owning (sub)form, then bring up the matching
     * category tab - the pose editor (with the bone selected) for a per-bone or whole
     * pose track, the IK / physics tabs for those clusters, the model tab for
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
            this.editor.pickBoneFromViewport(bone.name(), null, false);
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
            editor.registerFilmPanels();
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

        boolean general = this.isGeneralPanelActive();
        String bonePath = this.editor == null ? null : (general ? FormUtils.getPath(this.editor.form) : this.editor.getGizmoBonePath());

        if (replay == null || entity == null || bonePath == null)
        {
            return drag;
        }

        BaseKeyframeFactoryValue<?> gizmoProperty = general ? this.editor.form.transform : this.editor.getGizmoProperty();
        Supplier<Matrix4f> boneSampler = this.createBoneSampler(replay, entity, camera, transition, bonePath, gizmoProperty, transform.getTransform());
        Supplier<Matrix4f> matrixSampler = () -> MatrixStackUtils.stripScale(boneSampler.get());

        drag.setRotateAxes(GizmoDrag.computeRotateAxes(transform.getTransform(), matrixSampler));
        drag.setJacobian(GizmoDrag.computeTranslateJacobian(
            transform.getTransform(),
            () -> matrixSampler.get().getTranslation(new Vector3f())
        ));

        if (gizmoProperty != null)
        {
            this.pinRuntime(gizmoProperty, transform.getTransform());
            this.applyLayerBlend(drag, replay, gizmoProperty, transform.getTransform());
        }

        return drag;
    }

    /**
     * Layers make the shown value {@code offset + gain * live}. Read the offset off the
     * composite that {@link #pinRuntime} just wrote for the live value.
     */
    private void applyLayerBlend(GizmoDrag drag, Replay replay, BaseKeyframeFactoryValue<?> property, Transform live)
    {
        if (!(property.getRuntimeValue() instanceof Transform composite))
        {
            return;
        }

        float gain = replay.layers.gain(FormUtils.getPropertyPath(property), this.getApplyTick(), property.getFactory(), this.getActiveLayer(replay));
        Vector3f rotateOffset = new Vector3f(live.rotate).mul(-gain).add(composite.rotate);
        Vector3f scaleOffset = new Vector3f(live.scale).mul(-gain).add(composite.scale);

        drag.setBlend(gain, rotateOffset, scaleOffset);
    }

    /**
     * Each sample pins the live value onto the rest of the composite (static pose, base
     * animation, other layers). Pointing runtime at the live value itself would drop that
     * composite.
     */
    private Supplier<Matrix4f> createBoneSampler(Replay replay, IEntity entity, Camera camera, float transition, String bonePath, BaseKeyframeFactoryValue<?> property, Object live)
    {
        return () ->
        {
            if (property != null)
            {
                this.pinRuntime(property, live);
            }

            Matrix4f m = BaseFilmController.getBoneCompositeMatrix(this.filmPanel.getController().getEntities(), entity, replay, camera.position.x, camera.position.y, camera.position.z, transition, bonePath, true);

            return m == null ? new Matrix4f() : m;
        };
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

        replay.layers.applyLive(property, FormUtils.getPropertyPath(property), this.getApplyTick(), replay.animation, this.getActiveLayer(replay), live);
    }

    private ReplayLayer getActiveLayer(Replay replay)
    {
        List<ReplayLayer> layers = replay.layers.getList();
        int index = this.filmPanel.getEditorState().getActiveLayer();

        return index >= 0 && index < layers.size() ? layers.get(index) : null;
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

    @Override
    public Supplier<Matrix4f> getBoneSampler(String path, BaseKeyframeFactoryValue<?> property, Object live)
    {
        Replay replay = this.filmPanel.getEditorState().getReplay();
        IEntity entity = this.getTargetEntity();

        if (replay == null || entity == null)
        {
            return null;
        }

        return this.createBoneSampler(replay, entity, this.filmPanel.getCamera(), this.getTransition(), path, property, live);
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
