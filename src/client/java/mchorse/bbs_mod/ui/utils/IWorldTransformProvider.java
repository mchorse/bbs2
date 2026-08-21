package mchorse.bbs_mod.ui.utils;

import org.joml.Matrix4f;
public interface IWorldTransformProvider
{
    /** Sample the element's absolute world matrix (translation, rotation and scale) for its current
     *  transform values, re-evaluating the scene so live edits to the transform are reflected. */
    boolean getWorldMatrix(Matrix4f out);
}
