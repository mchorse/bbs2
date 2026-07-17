package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel.Mode;

/**
 * An immutable snapshot of the model editor's UI focus at the moment of an
 * edit: which mode was open and what was selected within it. The undo history
 * carries one of these on either side of every step, so undoing or redoing an
 * edit also returns the editor to the mode and selection the edit was made in —
 * making it visible what a step across modes actually changed.
 *
 * <p>Selection is stored by stable identity (group ids, element indices,
 * animation ids) rather than object references, so it survives the
 * serialize/deserialize round trip an undo restore performs.</p>
 */
public class ModelEditorUIState
{
    /** The mode that was active. */
    public final Mode mode;

    /** Configuration mode: the index of the open config tab. */
    public final int configPanel;

    /** Model mode: the selected group's id (or null when nothing is selected). */
    public final String modelGroup;
    /** Model mode: the selected cube's index within its group, or -1. */
    public final int modelCube;
    /** Model mode: the selected mesh's index within its group, or -1. */
    public final int modelMesh;

    /** Animation mode: the selected animation's id (or null). */
    public final String animation;
    /** Animation mode: the posed group's id (or empty when none). */
    public final String animationGroup;

    public ModelEditorUIState(Mode mode, int configPanel, String modelGroup, int modelCube, int modelMesh, String animation, String animationGroup)
    {
        this.mode = mode;
        this.configPanel = configPanel;
        this.modelGroup = modelGroup;
        this.modelCube = modelCube;
        this.modelMesh = modelMesh;
        this.animation = animation;
        this.animationGroup = animationGroup;
    }
}
