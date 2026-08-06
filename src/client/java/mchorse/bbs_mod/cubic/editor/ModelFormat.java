package mchorse.bbs_mod.cubic.editor;

public enum ModelFormat
{
    BBS(true, true),
    GEO(true, true),
    OBJ(true, false),
    VOX(true, false),
    BOBJ(false, false);

    public final boolean modelMode;
    public final boolean animationMode;

    ModelFormat(boolean modelMode, boolean animationMode)
    {
        this.modelMode = modelMode;
        this.animationMode = animationMode;
    }
}