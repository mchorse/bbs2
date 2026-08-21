package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel.Mode;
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
