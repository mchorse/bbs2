package mchorse.bbs_mod.camera.clips.misc;

import com.github.bsideup.jabel.Desugar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Filter implements Overlay
{
    public final List<Pass> passes = new ArrayList<>();

    @Desugar
    public record Pass(int type, float[] parameters, float strength)
    {
        @Override
        public boolean equals(Object object)
        {
            if (this == object)
            {
                return true;
            }

            if (!(object instanceof Pass))
            {
                return false;
            }

            Pass other = (Pass) object;

            return this.type == other.type
                && Arrays.equals(this.parameters, other.parameters)
                && Float.compare(this.strength, other.strength) == 0;
        }
    }
}
