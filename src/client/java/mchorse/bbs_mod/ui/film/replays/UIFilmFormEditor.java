package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.forms.editors.IFormEditorHost;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.Pair;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Inline form editor of the film editor — a stack of collapsible sections (one per
 * form category: pose, IK, physics, …) that sits below the replay's own fields in
 * the replay properties list. It reuses the standalone editor's category panels
 * ({@link UIFormEditor#createPanel(Form)}) but re-homes each panel's options column
 * as a full-width section body, editing the selected replay's live form against the
 * film's own preview viewport: the form renders in the scene, the film viewport
 * gizmo drags the form/bone, and viewport picking focuses bones here.
 *
 * As the film-side {@link IFormEditorHost}, it supplies the replay's scene entity
 * and gizmo drags built from the film camera and the composite bone matrix (entity
 * placement × bone), mirroring {@code UIReplaysEditorUtils.buildFilmGizmoDrag}.
 */
public class UIFilmFormEditor extends UIElement implements IFormEditorHost
{
    private final UIFilmPanel filmPanel;

    public UIForm editor;

    private Replay replay;
    private final Map<UIFormPanel, UISection> sections = new LinkedHashMap<>();

    public UIFilmFormEditor(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;

        this.column(UIConstants.MARGIN).stretch().vertical();
    }

    public void setReplay(Replay replay)
    {
        this.replay = replay;
        this.syncEditor();
    }

    private Form getRootForm()
    {
        return this.replay == null ? null : this.replay.form.get();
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

        return this.editor == null ? null : this.editor.getGizmoTransform();
    }

    /**
     * Focus a form/bone picked in the film viewport: switch the category sections to
     * the picked (sub)form, route the bone into the panel that can select it
     * (mirroring {@code UIFormEditor.pickFormBone}), and unfold its section.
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
            this.expandSectionFor(this.editor.getActivePanelClass());
        }
    }

    /**
     * Rebuild the category sections for the given (sub)form. The {@link UIForm} is
     * used headless: it owns the panels, their lifecycle (startEdit/finishEdit) and
     * the host wiring, while each panel's options column is re-homed into a section.
     */
    private void switchEditor(Form form)
    {
        if (this.editor != null)
        {
            this.editor.finishEdit();
            this.editor = null;
        }

        this.removeAll();
        this.sections.clear();

        UIForm editor = form == null ? null : UIFormEditor.createPanel(form);

        if (editor != null)
        {
            this.editor = editor;

            /* The UIForm stays detached (only the harvested options attach), so it
             * carries no undo id — the widgets participate through the sections */
            editor.setEditor(this);
            editor.startEdit(form);

            for (Object object : editor.panels)
            {
                UIFormPanel panel = (UIFormPanel) object;

                this.add(this.createSection(editor, panel));
            }
        }

        this.resizeParentScroll();
    }

    /** One collapsible section per category panel, its options column as a full-width body. */
    private UISection createSection(UIForm editor, UIFormPanel panel)
    {
        UIIcon button = editor.getButton(panel);
        IKey title = button != null && button.tooltip != null ? button.tooltip.getLabel() : IKey.EMPTY;
        UISection section = new UISection(title, panel == editor.defaultPanel);

        /* The options column was laid out as the standalone editor's right sidebar
         * (narrow, self-scrolling); re-flex it into a height-reporting full-width
         * block — the replay properties scroll view does the scrolling */
        UIScrollView options = panel.options;

        options.removeFromParent();
        options.resetFlex();
        options.column(UIConstants.MARGIN).vertical().stretch();

        section.fields.add(options);
        section.rememberAs("film_form_" + panel.getClass().getSimpleName());
        this.sections.put(panel, section);

        return section;
    }

    private void expandSectionFor(Class<?> panelClass)
    {
        for (Map.Entry<UIFormPanel, UISection> entry : this.sections.entrySet())
        {
            if (entry.getKey().getClass() == panelClass)
            {
                entry.getValue().setExpanded(true);

                break;
            }
        }
    }

    /**
     * Rebuild the sections when the edited form no longer belongs to the current
     * replay's form tree. Covers replay switches, form swaps through the picker, and
     * undo/redo replacing the form instance.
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

    /**
     * Section changes alter this element's height, so re-layout must start from the
     * scroll view the replay properties stack in (see {@link UISection#resizeParent()}).
     */
    private void resizeParentScroll()
    {
        UIElement current = this.getParent();

        while (current != null && !(current instanceof UIScrollView))
        {
            current = current.getParent();
        }

        if (current != null)
        {
            current.resize();
        }
        else
        {
            this.resize();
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

    @Override
    public void applyAllUndoData(MapType data)
    {
        /* Undo may have swapped the replay's form instance: sync the sections eagerly
         * so stale UI undo data is never applied to a mismatched editor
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
