package mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs;

public enum KeyframeType
{
    /* SUMMARY = a group's summary keyframe on its header row; the paired keyframe is
     * only a representative — operations must target every keyframe of the group at
     * the representative's tick (its column) instead of just it */
    REGULAR, LEFT_HANDLE, RIGHT_HANDLE, SUMMARY;
}