package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

import mchorse.bbs_mod.forms.forms.utils.ParticleSettings;

public class ParticleSettingsKeyframePreviewRenderer extends LabelKeyframePreviewRenderer<ParticleSettings>
{
    @Override
    protected String getLabel(ParticleSettings value)
    {
        String particle = value.particle.toString();

        return value.arguments.isEmpty() ? particle : particle + "[" + value.arguments + "]";
    }
}
