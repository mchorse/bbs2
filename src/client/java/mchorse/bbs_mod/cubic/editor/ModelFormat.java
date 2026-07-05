package mchorse.bbs_mod.cubic.editor;

/**
 * The source format of a model opened in the model editor. It determines
 * which editing modes are available: configuration is always editable,
 * geometry only when it's not baked into an opaque format, and animations
 * only for formats whose model file can host them.
 */
public enum ModelFormat
{
    BBS(true, true),
    GEO(true, true),
    OBJ(true, false),
    VOX(true, false),
    BOBJ(false, false);

    /** Whether the model mode (groups, cubes, meshes) is available. */
    public final boolean modelMode;

    /** Whether the animation mode is available. */
    public final boolean animationMode;

    ModelFormat(boolean modelMode, boolean animationMode)
    {
        this.modelMode = modelMode;
        this.animationMode = animationMode;
    }
}