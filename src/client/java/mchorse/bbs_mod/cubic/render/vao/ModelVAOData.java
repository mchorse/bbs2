package mchorse.bbs_mod.cubic.render.vao;

import com.github.bsideup.jabel.Desugar;
import java.util.Objects;

@Desugar
public record ModelVAOData(float[] vertices, float[] normals, float[] tangents, float[] texCoords)
{

    @Override
    public int hashCode()
    {
        int hash = 0;

        hash = 31 * hash + Objects.hashCode(this.vertices);
        hash = 31 * hash + Objects.hashCode(this.normals);
        hash = 31 * hash + Objects.hashCode(this.tangents);
        hash = 31 * hash + Objects.hashCode(this.texCoords);

        return hash;
    }
}