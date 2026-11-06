package mchorse.bbs_mod.camera.clips.misc;

import com.github.bsideup.jabel.Desugar;

import java.util.ArrayList;
import java.util.List;

public class Filter implements Overlay
{
    public final List<Pass> passes = new ArrayList<>();

    @Desugar
    public record Pass(int type, float first, float second, float third, float strength)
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
                && Float.compare(this.first, other.first) == 0
                && Float.compare(this.second, other.second) == 0
                && Float.compare(this.third, other.third) == 0
                && Float.compare(this.strength, other.strength) == 0;
        }
    }
}
