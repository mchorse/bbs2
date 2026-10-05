package mchorse.bbs_mod.forms.renderers.utils;

import com.github.bsideup.jabel.Desugar;

import org.joml.Matrix4f;

@Desugar
public record MatrixCacheEntry(Matrix4f matrix, Matrix4f origin)
{}