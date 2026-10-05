package mchorse.bbs_mod.camera.clips.misc;

import com.github.bsideup.jabel.Desugar;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.film.filters.ColorFilter;
import mchorse.bbs_mod.film.filters.ColorFilters;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.keyframes.AnimationEvaluator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FilterClip extends CameraClip
{
    public final ValueFloat strength = new ValueFloat("strength", 1F);
    public final ColorFilters filters = new ColorFilters("filters");

    private static Map<FilterClip, List<FilterPass>> getPasses(ClipContext context)
    {
        return context.clipData.get("filter_data", LinkedHashMap::new);
    }

    public static List<FilterPass> getFilters(ClipContext context)
    {
        List<FilterPass> filters = new ArrayList<>();

        for (List<FilterPass> passes : getPasses(context).values())
        {
            filters.addAll(passes);
        }

        return filters;
    }

    public FilterClip()
    {
        this.add(this.strength);
        this.add(this.filters);
    }

    @Override
    public void shiftLeft(int tick)
    {
        this.shiftTracks(this.tick.get() - tick);
    }

    @Override
    protected void breakDownClip(Clip original, int offset)
    {
        super.breakDownClip(original, offset);

        this.shiftTracks(-offset);
    }

    private void shiftTracks(int offset)
    {
        List<BaseKeyframeFactoryValue<?>> properties = AnimationEvaluator.collectTracked(this.filters);

        if (this.strength.hasTrack())
        {
            properties.add(this.strength);
        }

        for (BaseKeyframeFactoryValue<?> property : properties)
        {
            property.getTrack().moveX(offset);
        }
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        List<FilterPass> passes = new ArrayList<>();
        float factor = this.strength.get() * this.envelope.factorEnabled(this.duration.get(), context.relativeTick + context.transition);

        for (ColorFilter filter : this.filters.getList())
        {
            float strength = factor * filter.getStrength();

            if (filter.isActive() && Float.isFinite(strength) && strength != 0F)
            {
                passes.add(new FilterPass(filter.getType().shaderId, filter.getParameter(0), filter.getParameter(1), filter.getParameter(2), strength));
            }
        }

        getPasses(context).put(this, passes);
    }

    @Override
    protected Clip create()
    {
        return new FilterClip();
    }

    @Desugar
    public record FilterPass(int type, float first, float second, float third, float strength)
    {

        @Override
        public boolean equals(Object object)
        {
            if (this == object)
            {
                return true;
            }

            if (!(object instanceof FilterPass))
            {
                return false;
            }

            FilterPass other = (FilterPass) object;

            return this.type == other.type
                && Float.compare(this.first, other.first) == 0
                && Float.compare(this.second, other.second) == 0
                && Float.compare(this.third, other.third) == 0
                && Float.compare(this.strength, other.strength) == 0;
        }
    }
}
