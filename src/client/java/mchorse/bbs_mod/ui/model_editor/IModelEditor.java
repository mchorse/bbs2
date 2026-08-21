package mchorse.bbs_mod.ui.model_editor;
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
    default void tick()
    {}
}
