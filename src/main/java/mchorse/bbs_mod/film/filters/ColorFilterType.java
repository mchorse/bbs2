package mchorse.bbs_mod.film.filters;

import mchorse.bbs_mod.utils.CollectionUtils;

import com.github.bsideup.jabel.Desugar;
import java.util.Objects;

import java.util.List;

public enum ColorFilterType
{
    EXPOSURE("exposure", 0, new Parameter("exposure", 0F)),
    BRIGHTNESS_CONTRAST("brightness_contrast", 1, new Parameter("brightness", 0F), new Parameter("contrast", 1F)),
    HUE_SATURATION("hue_saturation", 2, new Parameter("hue", 0F), new Parameter("saturation", 1F)),
    TEMPERATURE_TINT("temperature_tint", 3, new Parameter("temperature", 0F), new Parameter("tint", 0F)),
    LEVELS("levels", 4, new Parameter("black_point", 0F), new Parameter("white_point", 1F), new Parameter("gamma", 1F)),
    VIBRANCE("vibrance", 5, new Parameter("vibrance", 0F)),
    FISH_EYE("fish_eye", 6, new Parameter("distortion", 0F), new Parameter("zoom", 1F), new Parameter("softness", 0F)),
    CHROMATIC_ABERRATION("chromatic_aberration", 7, new Parameter("amount", 0F), new Parameter("falloff", 1F));

    private static final List<ColorFilterType> TYPES = CollectionUtils.immutableList(values());

    public final String id;
    public final int shaderId;
    public final List<Parameter> parameters;

    public static ColorFilterType fromId(String id)
    {
        for (ColorFilterType type : TYPES)
        {
            if (type.id.equals(id))
            {
                return type;
            }
        }

        return null;
    }

    ColorFilterType(String id, int shaderId, Parameter... parameters)
    {
        this.id = id;
        this.shaderId = shaderId;
        this.parameters = CollectionUtils.immutableList(parameters);
    }

    @Desugar
    public record Parameter(String id, float neutral)
    {

        @Override
        public boolean equals(Object object)
        {
            if (this == object)
            {
                return true;
            }

            if (!(object instanceof Parameter))
            {
                return false;
            }

            Parameter other = (Parameter) object;

            return Objects.equals(this.id, other.id)
                && Float.compare(this.neutral, other.neutral) == 0;
        }
    }
}
