package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.forms.editors.IFormEditorHost;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.utils.Pair;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.Supplier;

/**
 * Inline form editor of the film editor — the Form tab of the unified properties
 * panel. It hosts the same category panels ({@link UIFormEditor#createPanel(Form)})
 * as the standalone form editor, but edits the selected replay's live form instance
 * against the film's own preview viewport: the form renders in the scene, the film
 * viewport gizmo drags the form/bone, and viewport picking focuses bones here.
 *
 * As the film-side {@link IFormEditorHost}, it supplies the replay's scene entity
 * and gizmo drags built from the film camera and the composite bone matrix (entity
 * placement × bone), mirroring {@code UIReplaysEditorUtils.buildFilmGizmoDrag}.
 *
 * The category editor is (re)built lazily on render, so replay switches cost
 * nothing while the tab is hidden, and form swaps or undo/redo replacing the
 * replay's form instance are picked up automatically.
 */
public class UIFilmFormEditor extends UIElement implements IFormEditorHost
{
    private final UIFilmPanel filmPanel;

    public UIForm editor;

    private Replay replay;

    public UIFilmFormEditor(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;
    }

    public void setReplay(Replay replay)
    {
        this.replay = replay;
    }

    private Form getRootForm()
    {
        return this.replay == null ? null : this.replay.form.get();
    }

    /**
     * The bone (matrix-cache key + transform space) the film viewport gizmo should
     * target while this tab is active, or null when there's nothing to drag.
     */
    public Pair<String, TransformSpace> getBone()
    {
        if (this.editor == null)
        {
            return null;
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
        return this.editor == null ? null : this.editor.getGizmoTransform();
    }

    /**
     * Focus a form/bone picked in the film viewport: switch the category editor to
     * the picked (sub)form and route the bone into the tab that can select it,
     * mirroring {@code UIFormEditor.pickFormBone}.
     */
    public void pickFormBone(Form form, String bone)
    {
        Form root = this.getRootForm();

        if (root == null || form == null || FormUtils.getRoot(form) != root)
        {
            return;
        }

        Class<?> activePanel = this.editor == null ? null : this.editor.getActivePanelClass();

        if (this.editor == null || this.editor.form != form)
        {
            this.switchEditor(form);
        }

        if (this.editor != null && bone != null && !bone.isEmpty())
        {
            this.editor.pickBoneFromViewport(bone, activePanel);
        }
    }

    /** Build (or tear down) the category editor for the given (sub)form. */
    private void switchEditor(Form form)
    {
        Class<?> activePanel = this.editor == null ? null : this.editor.getActivePanelClass();

        if (this.editor != null)
        {
            this.editor.finishEdit();
            this.editor.removeFromParent();
            this.editor = null;
        }

        if (form == null)
        {
            return;
        }

        UIForm editor = UIFormEditor.createPanel(form);

        if (editor == null)
        {
            return;
        }

        this.editor = editor;

        editor.setUndoId("film_form_panel");
        editor.setEditor(this);
        editor.startEdit(form, activePanel);
        editor.full(this);
        this.add(editor);
        this.resize();
    }

    public GizmoDrag buildGizmoDrag(UIPropTransform transform, float transition)
    {
        Camera camera = this.filmPanel.getCamera();
        GizmoDrag drag = GizmoDrag.fromRenderedGizmo(camera, this.filmPanel.preview.getViewport());

        if (drag == null || transform == null || transform.getTransform() == null)
        {
            return drag;
        }

        Replay replay = this.replay;
        IEntity entity = this.getTargetEntity();
        String bonePath = this.editor == null ? null : this.editor.getGizmoBonePath();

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

        drag.setRotateAxes(GizmoDrag.computeRotateAxes(transform.getTransform(), matrixSampler));
        drag.setJacobian(GizmoDrag.computeTranslateJacobian(
            transform.getTransform(),
            () -> matrixSampler.get().getTranslation(new Vector3f())
        ));

        return drag;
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
        UIContext context = this.getContext();

        return this.filmPanel.isRunning() && context != null ? context.getTransition() : 0F;
    }

    /**
     * Rebuild the category editor when the edited form no longer belongs to the current
     * replay's form tree. Covers replay switches, form swaps through the picker, and
     * undo/redo replacing the form instance — all while the tab was possibly hidden.
     */
    private void syncEditor()
    {
        Form root = this.getRootForm();
        Form editingRoot = this.editor == null ? null : FormUtils.getRoot(this.editor.form);

        if (root != editingRoot)
        {
            this.switchEditor(root);
        }
    }

    @Override
    public void applyAllUndoData(MapType data)
    {
        /* Undo may have swapped the replay's form instance: sync the category editor
         * eagerly so stale UI undo data is never applied to a mismatched editor
         * (mirrors UIFormEditor.applyAllUndoData). */
        this.syncEditor();

        super.applyAllUndoData(data);
    }

    @Override
    public void render(UIContext context)
    {
        this.syncEditor();

        super.render(context);
    }
}
