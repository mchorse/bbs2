package mchorse.bbs_mod.ui.particles.sections;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.particles.ParticleScheme;
import mchorse.bbs_mod.particles.components.meta.ParticleComponentLocalSpace;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.particles.UIParticleSchemePanel;

public class UIParticleSchemeSpaceSection extends UIParticleSchemeComponentSection<ParticleComponentLocalSpace>
{
    public UIToggle position;
    public UIToggle rotation;
    public UIToggle velocity;
    public UIToggle textureScale;

    public UIParticleSchemeSpaceSection(UIParticleSchemePanel parent)
    {
        super(parent);

        this.position = this.boolField(UIKeys.SNOWSTORM_SPACE_POSITION, (v) -> this.component.position = v);
        this.rotation = this.boolField(UIKeys.SNOWSTORM_SPACE_ROTATION, (v) -> this.component.rotation = v);
        this.velocity = this.boolField(UIKeys.SNOWSTORM_SPACE_VELOCITY, (v) -> this.component.velocity = v);
        this.textureScale = this.boolField(UIKeys.SNOWSTORM_SPACE_TEXTURE_SCALE, (v) -> this.component.textureScale = v);

        this.fields.add(this.position, this.rotation, this.velocity, this.textureScale);
    }

    @Override
    public IKey getTitle()
    {
        return UIKeys.SNOWSTORM_SPACE_TITLE;
    }

    @Override
    protected ParticleComponentLocalSpace getComponent(ParticleScheme scheme)
    {
        return scheme.getOrCreate(ParticleComponentLocalSpace.class);
    }

    @Override
    protected void fillData()
    {
        this.position.setValue(this.component.position);
        this.rotation.setValue(this.component.rotation);
        this.velocity.setValue(this.component.velocity);
        this.textureScale.setValue(this.component.textureScale);
    }
}