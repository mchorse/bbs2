package mchorse.bbs_mod.ui.model_editor;

/**
 * One of the model editor's modes — configuration, model or animation. The
 * {@link UIModelEditorPanel} keeps exactly one active at a time and drives its
 * lifecycle: {@link #activate()} when the mode is entered (the editor shows its
 * controls, configures the shared viewport and applies its layout) and
 * {@link #deactivate()} when it is left (hide its controls, restore any shared
 * layout or state it changed).
 *
 * <p>This is an interface rather than a shared base class because the three
 * editors extend different framework elements (a scroll view, a tabbed panel).</p>
 */
public interface IModelEditor
{
    /**
     * Enter this mode: show the editor's sidebar and viewport controls, install
     * its interaction/preview configuration onto the shared renderer and apply
     * its viewport layout. The panel clears the renderer's interactions before
     * this runs (see {@link UIModelEditorRenderer#resetInteractions()}), so an
     * editor only needs to set what it actually uses.
     */
    void activate();

    /**
     * Leave this mode: hide the editor's controls and undo any shared layout or
     * state it changed on activation. The panel clears the renderer's
     * interactions separately, so this only needs to handle widgets and layout.
     */
    void deactivate();

    /**
     * Per-tick hook while this editor is the active one — the panel routes its
     * own {@code update()} here. Only animation mode advances anything.
     */
    default void tick()
    {}
}
