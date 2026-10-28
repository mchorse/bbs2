package mchorse.bbs_mod.ui.dashboard.textures.tools;

import com.github.bsideup.jabel.Desugar;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelQuad;
import mchorse.bbs_mod.ui.dashboard.textures.UITextureEditor;
import org.joml.Vector2i;

/**
 * Model view click on a textured pixel. The cube and face are null when the clicked
 * part isn't a cube (e.g. a mesh model).
 */
@Desugar
public record ModelToolHit(UITextureEditor editor, Vector2i pixel, ModelCube cube, ModelQuad face)
{}
