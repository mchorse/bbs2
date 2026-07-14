package mchorse.bbs_mod.ui.model_editor.model.sections;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.model_editor.model.UIModelModeEditor;
import mchorse.bbs_mod.utils.pose.Transform;

/**
 * A property editor for one selectable element kind (group, cube or mesh): a
 * {@link UISection} of numeric rows plus a bare {@link UIGizmoTransformEditor}
 * that drags the same element in the viewport, both reading and writing one
 * {@code T}. The gizmo edits a scratch {@link #proxy} transform (translate in
 * model units, rotate in radians) that is loaded from the element on selection
 * and re-loaded after every numeric edit, then applied back on every drag.
 *
 * <p>This base owns that plumbing — the on/off {@link #bind(Object)} protocol
 * and the proxy round-trip, which was copy-pasted per kind — so a concrete kind
 * supplies only its rows and the four data mappings ({@link #bindRows},
 * {@link #syncProxy}, {@link #applyGizmo}, {@link #refreshRows}). The kinds
 * differ in what their rows are and what "translate" means (per the editor's
 * active tool), so those stay in the subclass. It holds the shared
 * {@link UIModelModeEditor} for its renderer, tool and geometry helpers.</p>
 */
public abstract class UIElementSection<T>
{
    protected final UIModelModeEditor editor;
    protected final UISection section;
    protected final UIGizmoTransformEditor gizmo;
    /** Scratch transform the gizmo drags; loaded from / applied back to the bound element. */
    protected final Transform proxy = new Transform();
    /** The element being edited, or null when this kind isn't the current selection. */
    protected T bound;

    protected UIElementSection(UIModelModeEditor editor, IKey title, String rememberId)
    {
        this.editor = editor;

        /* Bare controller whose keys are live only while this kind is the current
         * selection, so the kinds' gizmos never fight — bind() sets bound on every
         * selection change, so bound != null is exactly "this kind is selected". Ctrl
         * stays per-axis in model mode. The applyGizmo method ref resolves when the
         * drag fires (post-construction), so passing it from here is safe. */
        this.gizmo = editor.panel.renderer
            .createGizmoController(() -> this.bound != null, this::applyGizmo)
            .disableCtrlUniformScale();
        editor.add(this.gizmo);

        this.section = new UISection(title);
        this.section.rememberAs(rememberId);
    }

    public UISection getSection()
    {
        return this.section;
    }

    public UIGizmoTransformEditor getGizmo()
    {
        return this.gizmo;
    }

    /**
     * Show this kind's editor for {@code element} (or clear it for null): bind
     * the rows, load the gizmo proxy and hand it to the controller, else park
     * the controller. The editor calls this on every selection change.
     */
    public void bind(T element)
    {
        this.bound = element;

        if (element != null)
        {
            this.bindRows(element);
            this.syncProxy(element);
            this.gizmo.setTransform(this.proxy);
        }
        else
        {
            this.gizmo.setTransform(null);
        }
    }

    /**
     * Re-load the proxy from the bound element after a numeric edit, so the next
     * drag starts from the typed values instead of snapping back to a stale proxy.
     */
    protected void resyncProxy()
    {
        if (this.bound != null)
        {
            this.syncProxy(this.bound);
        }
    }

    /** Point the numeric rows at {@code element}'s vectors. */
    protected abstract void bindRows(T element);

    /** Load {@link #proxy} from {@code element} (translate = its pivot/anchor, rotate deg &rarr; rad). */
    protected abstract void syncProxy(T element);

    /** Apply a gizmo drag from {@link #proxy} back onto {@link #bound}, honouring the editor's active tool. */
    protected abstract void applyGizmo();

    /** Re-read the numeric rows from the bound element (after a gizmo drag). */
    protected abstract void refreshRows();
}
