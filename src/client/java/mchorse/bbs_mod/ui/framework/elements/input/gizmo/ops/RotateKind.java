package mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops;

/**
 * Which flavour of rotation a gizmo drag performs: around a single gizmo ring ({@link #AXIS}), freely
 * by cursor motion ({@link #TRACKBALL}), by gripping a point on the ball ({@link #ARCBALL}), or in the
 * screen plane about the view axis ({@link #VIEW}) — the ring shared by all three axes. The sphere
 * starts trackball or arcball per the user's setting.
 */
public enum RotateKind
{
    AXIS, TRACKBALL, ARCBALL, VIEW;
}
