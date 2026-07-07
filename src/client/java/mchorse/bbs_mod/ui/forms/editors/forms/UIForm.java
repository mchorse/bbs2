package mchorse.bbs_mod.ui.forms.editors.forms;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.IFormEditorHost;
import mchorse.bbs_mod.ui.forms.editors.panels.UIAnchorFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIGeneralFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIIKFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIPhysicsFormPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIPanelBase;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public abstract class UIForm <T extends Form> extends UIPanelBase<UIFormPanel<T>>
{
    public IFormEditorHost editor;

    public T form;
    public UIFormPanel<T> defaultPanel;
    public UIGeneralFormPanel generalPanel;

    /** Film-only anchor editor tab, registered by {@link #registerFilmAnchorPanel()} for the root form. */
    public UIAnchorFormPanel anchorPanel;

    /** Film-only IK / physics animation tabs, registered by {@link #registerFilmIKPanel()}/{@link #registerFilmPhysicsPanel()} for model forms. */
    public UIIKFormPanel ikPanel;
    public UIPhysicsFormPanel physicsPanel;

    private UIPropTransform general;

    public UIForm()
    {
        super(Direction.LEFT);

        this.keys().register(Keys.FILM_CONTROLLER_CYCLE_EDITORS, this::cyclePanels);
    }

    public UIPropTransform getEditableTransform()
    {
        this.setPanel((UIFormPanel<T>) (UIFormPanel<?>) this.generalPanel);

        return this.general;
    }

    /**
     * The transform the viewport gizmo drives for this editor — same transform as
     * {@link #getEditableTransform()} but without bringing its panel up, so hosts
     * that render a gizmo every frame can consult it freely.
     */
    public UIPropTransform getGizmoTransform()
    {
        return this.general;
    }

    /** Matrix-cache key ({@code formPath[/bone]}) the gizmo transform maps to. */
    public String getGizmoBonePath()
    {
        return FormUtils.getPath(this.form);
    }

    /**
     * The animatable property backing {@link #getGizmoTransform()}, or null when the
     * gizmo doesn't drive a single keyframable property. The film host points this
     * property's runtime value at the object the gizmo perturbs, so its axis sampling
     * (which renders the pose from the runtime values) sees the perturbation instead
     * of collapsing to world axes on an animated bone.
     */
    public BaseKeyframeFactoryValue<?> getGizmoProperty()
    {
        return null;
    }

    private void cyclePanels()
    {
        int index = this.panels.indexOf(this.view);
        int newIndex = MathUtils.cycler(index + (Window.isShiftPressed() ? -1 : 1), this.panels);

        this.setPanel(this.panels.get(newIndex));
        UIUtils.playClick();
    }

    public Matrix4f getOrigin(float transition)
    {
        return this.getOrigin(transition, FormUtils.getPath(this.form), this.generalPanel != null ? this.generalPanel.transform.getSpace() : TransformSpace.PARENT);
    }

    /**
     * Always returns the bone's full local matrix (including its own rotation),
     * irrespective of the UI's space toggle. Required for sampling-based
     * gizmo helpers that need the rotation to be visible in the matrix &mdash;
     * the rotation-stripped &quot;origin&quot; variant doesn't move when
     * {@code transform.rotate} is perturbed, so axis extraction would silently
     * fall back to identity.
     */
    public Matrix4f getOriginMatrix(float transition)
    {
        return this.getOrigin(transition, FormUtils.getPath(this.form), TransformSpace.LOCAL);
    }

    /**
     * Origin for the body part gizmo mode: always the edited form's OWN root frame (where the body
     * part actually renders &mdash; attach bone &middot; part transform &middot; form transform),
     * ignoring any type-specific override like the model's selected pose bone. The drag math stays
     * correct for editing the body part transform because the attach bone is constant w.r.t. it and
     * the form's own transform cancels in the Jacobian/rotate-axes derivatives.
     */
    public Matrix4f getBodyPartGizmoOrigin(float transition, TransformSpace space)
    {
        return this.getOrigin(transition, FormUtils.getPath(this.form), space);
    }

    protected Matrix4f getOrigin(float transition, String path, TransformSpace space)
    {
        Form root = FormUtils.getRoot(this.form);
        MatrixCache map = FormUtilsClient.getRenderer(root).collectMatrices(this.editor.getTargetEntity(), transition);
        Matrix4f matrix = space == TransformSpace.LOCAL ? map.get(path).matrix() : map.get(path).origin();

        if (matrix == null)
        {
            return Matrices.EMPTY_4F;
        }

        return space == TransformSpace.WORLD ? new Matrix4f().translation(matrix.getTranslation(new Vector3f())) : matrix;
    }

    protected void registerDefaultPanels()
    {
        UIGeneralFormPanel panel = new UIGeneralFormPanel(this);

        /* The general panel edits base Form properties only, so it serves every form type */
        this.registerPanel((UIFormPanel<T>) (UIFormPanel<?>) panel, UIKeys.FORMS_EDITORS_GENERAL, Icons.GEAR).helpKey("form_editor.general");

        this.generalPanel = panel;
        this.general = panel.transform;
        this.general.hotkeyDrag(() -> this.editor == null ? null : this.editor.buildHotkeyDrag(this.general));
    }

    /**
     * Register the film-only anchor editor tab. The anchor property re-parents the
     * whole form to another replay's attachment, which is a film/scene concept — so
     * this tab is added only by the film's inline editor (and only for the replay's
     * root form), never by the standalone form editor. Registered after the default
     * panels so it trails the General tab.
     */
    public void registerFilmAnchorPanel()
    {
        UIAnchorFormPanel panel = new UIAnchorFormPanel(this);

        this.registerPanel((UIFormPanel<T>) (UIFormPanel<?>) panel, UIKeys.FILM_PROPERTIES_TAB_ANCHOR, Icons.ANCHOR);
        this.anchorPanel = panel;
    }

    /**
     * Register the film-only IK animation tab. It keyframes the model form's IK controls
     * and rebinds its IK/pole targets at the playhead — a film/timeline concept — so, like
     * {@link #registerFilmAnchorPanel()}, it is added only by the film's inline editor (for
     * any model form, root or body part), never by the standalone editor. The chain
     * structure stays in the standalone editor's config tab.
     */
    public void registerFilmIKPanel()
    {
        UIIKFormPanel panel = new UIIKFormPanel(this);

        this.registerPanel((UIFormPanel<T>) (UIFormPanel<?>) panel, UIKeys.FILM_PROPERTIES_TAB_IK, Icons.LIMB);
        this.ikPanel = panel;
    }

    /** Register the film-only physics animation tab (see {@link #registerFilmIKPanel()}). */
    public void registerFilmPhysicsPanel()
    {
        UIPhysicsFormPanel panel = new UIPhysicsFormPanel(this);

        this.registerPanel((UIFormPanel<T>) (UIFormPanel<?>) panel, UIKeys.FILM_PROPERTIES_TAB_PHYSICS, Icons.DROP);
        this.physicsPanel = panel;
    }

    public void setEditor(IFormEditorHost editor)
    {
        this.editor = editor;
    }

    public void startEdit(T form)
    {
        this.startEdit(form, null);
    }

    /**
     * Switching the form rebuilds the editor from scratch, so {@code preferredPanel} carries the tab
     * that was open before the rebuild. When a panel of that class still exists here it stays active;
     * otherwise the editor opens on its default panel.
     */
    public void startEdit(T form, Class<?> preferredPanel)
    {
        this.form = form;

        for (UIFormPanel<T> panel : this.panels)
        {
            panel.startEdit(form);
        }

        this.setPanel(this.findPanel(preferredPanel));
    }

    private UIFormPanel<T> findPanel(Class<?> panelClass)
    {
        if (panelClass != null)
        {
            for (UIFormPanel<T> panel : this.panels)
            {
                if (panel.getClass() == panelClass)
                {
                    return panel;
                }
            }
        }

        return this.defaultPanel;
    }

    public void finishEdit()
    {
        for (UIFormPanel<T> panel : this.panels)
        {
            panel.finishEdit();
        }
    }

    public void pickBone(String bone)
    {
        if (this.view != null)
        {
            this.view.pickBone(bone);
        }
    }

    public Class<?> getActivePanelClass()
    {
        return this.view == null ? null : this.view.getClass();
    }

    /**
     * Pick a bone that was selected in the 3D viewport. {@code preferredPanel} carries the tab that was
     * open before the form was switched: when it's a bone-list panel (IK/physics/constraints) that
     * actually contains the bone, keep the user on it and select the bone there; otherwise fall back to
     * the pose editor and select the bone in its transform.
     */
    public void pickBoneFromViewport(String bone, Class<?> preferredPanel)
    {
        if (preferredPanel != null)
        {
            for (UIFormPanel<T> panel : this.panels)
            {
                if (panel.getClass() == preferredPanel)
                {
                    if (panel.pickBoneInList(bone))
                    {
                        this.setPanel(panel);

                        return;
                    }

                    break;
                }
            }
        }

        this.setPanel(this.defaultPanel);
        this.pickBone(bone);
    }

    @Override
    public void render(UIContext context)
    {
        if (this.view != null)
        {
            this.view.options.area.render(context.batcher, BBSColors.a0());
        }

        super.render(context);
    }

    @Override
    protected void renderBackground(UIContext context, int x, int y, int w, int h)
    {
        context.batcher.box(x, y, x + w, y + h, BBSColors.a0());
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        data.putInt("panel", this.panels.indexOf(this.view));
        data.putDouble("scroll", this.view.options.scroll.getScroll());
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        /* The saved index may come from an editor of a different form type (undo
         * across a form swap) whose panel set was larger — keep the current tab then */
        UIFormPanel<T> panel = CollectionUtils.getSafe(this.panels, data.getInt("panel"));

        if (panel != null)
        {
            this.setPanel(panel);
            this.view.options.scroll.setScroll(data.getDouble("scroll"));
        }
    }
}
