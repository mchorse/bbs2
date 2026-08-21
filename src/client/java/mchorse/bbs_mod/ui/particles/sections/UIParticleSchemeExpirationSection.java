package mchorse.bbs_mod.ui.particles.sections;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.particles.ParticleScheme;
import mchorse.bbs_mod.particles.components.expiration.ParticleComponentKillPlane;
import mchorse.bbs_mod.particles.components.expiration.ParticleComponentParticleLifetime;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcons;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.particles.UIParticleSchemePanel;
import mchorse.bbs_mod.ui.particles.utils.UIMolangExpression;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public class UIParticleSchemeExpirationSection extends UIParticleSchemeSection
{
    public UIIcons mode;
    public UIMolangExpression expression;

    public UITrackpad a;
    public UITrackpad b;
    public UITrackpad c;
    public UITrackpad d;

    private ParticleComponentParticleLifetime lifetime;
    private ParticleComponentKillPlane plane;

    public UIParticleSchemeExpirationSection(UIParticleSchemePanel parent)
    {
        super(parent);

        this.mode = new UIIcons((b) ->
        {
            this.lifetime.max = this.mode.getValue() == 1;
            this.updateTooltip();
            this.editor.dirty();
        });
        this.mode.add(Icons.CODE, UIKeys.SNOWSTORM_EXPIRATION_EXPRESSION);
        this.mode.add(Icons.STOPWATCH, UIKeys.SNOWSTORM_EXPIRATION_MAX);

        this.expression = this.editor.moLang("expiration.lifetime", () -> this.lifetime.expression, (m) -> this.lifetime.expression = m);
        this.expression.icon(Icons.SKULL).tooltip(IKey.EMPTY);

        this.a = this.floatField((v) -> this.plane.a = v);
        this.a.tooltip(UIKeys.SNOWSTORM_EXPIRATION_KILL_PLANE_AX);
        this.b = this.floatField((v) -> this.plane.b = v);
        this.b.tooltip(UIKeys.SNOWSTORM_EXPIRATION_KILL_PLANE_BY);
        this.c = this.floatField((v) -> this.plane.c = v);
        this.c.tooltip(UIKeys.SNOWSTORM_EXPIRATION_KILL_PLANE_CZ);
        this.d = this.floatField((v) -> this.plane.d = v);
        this.d.tooltip(UIKeys.SNOWSTORM_EXPIRATION_KILL_PLANE_D);

        this.fields.add(this.modeRow(this.mode));
        this.fields.add(this.expression);
        this.fields.add(UI.label(UIKeys.SNOWSTORM_EXPIRATION_KILL_PLANE)
            .tooltip(UIKeys.SNOWSTORM_EXPIRATION_KILL_PLANE_TOOLTIP)
            .marginTop(UIConstants.SCROLL_PADDING));
        this.fields.add(UI.row(5, 0, 20, this.a, this.b));
        this.fields.add(UI.row(5, 0, 20, this.c, this.d));
    }

    private void updateTooltip()
    {
        this.expression.tooltip(this.lifetime.max
            ? UIKeys.SNOWSTORM_EXPIRATION_MAX_TOOLTIP
            : UIKeys.SNOWSTORM_EXPIRATION_EXPRESSION_TOOLTIP);
    }

    @Override
    public IKey getTitle()
    {
        return UIKeys.SNOWSTORM_EXPIRATION_TITLE;
    }

    @Override
    public void setScheme(ParticleScheme scheme)
    {
        super.setScheme(scheme);

        this.lifetime = scheme.getOrCreate(ParticleComponentParticleLifetime.class);
        this.plane = scheme.getOrCreate(ParticleComponentKillPlane.class);

        this.mode.setValue(this.lifetime.max ? 1 : 0);
        this.updateTooltip();

        this.a.setValue(this.plane.a);
        this.b.setValue(this.plane.b);
        this.c.setValue(this.plane.c);
        this.d.setValue(this.plane.d);
    }
}