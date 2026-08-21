package mchorse.bbs_mod.ui.particles.sections;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.particles.ParticleScheme;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcons;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.particles.UIParticleSchemePanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;

import java.util.function.Consumer;

public abstract class UIParticleSchemeSection extends UISection
{
    protected ParticleScheme scheme;
    protected UIParticleSchemePanel editor;

    public UIParticleSchemeSection(UIParticleSchemePanel editor)
    {
        super();

        this.editor = editor;
        this.title(this.getTitle());
    }

    public UIParticleSchemePanel getEditor()
    {
        return this.editor;
    }

    public void dirty()
    {
        this.editor.dirty();
    }

    public abstract IKey getTitle();

    public void editMoLang(String id, Consumer<String> callback, MolangExpression expression)
    {
        this.editor.editMoLang(id, callback, expression);
    }

    public MolangExpression parse(String string, MolangExpression old)
    {
        return this.editor.parse(string, old);
    }

    /* Shared field factories for section subclasses */

    /**
     * A labelled "Mode" row: the {@link UIKeys#SNOWSTORM_MODE} caption next to the given mode switcher.
     */
    protected UIElement modeRow(UIIcons mode)
    {
        return UI.row(5, 0, UIConstants.CONTROL_HEIGHT, UI.label(UIKeys.SNOWSTORM_MODE, UIConstants.CONTROL_HEIGHT).labelAnchor(0, 0.5F), mode);
    }

    /**
     * A trackpad whose float value feeds the given setter and marks the editor dirty.
     */
    protected UITrackpad floatField(Consumer<Float> setter)
    {
        return new UITrackpad((value) ->
        {
            setter.accept(value.floatValue());
            this.dirty();
        });
    }

    /**
     * A labelled toggle whose boolean value feeds the given setter and marks the editor dirty.
     */
    protected UIToggle boolField(IKey label, Consumer<Boolean> setter)
    {
        return new UIToggle(label, (b) ->
        {
            setter.accept(b.getValue());
            this.dirty();
        });
    }

    public ParticleScheme getScheme()
    {
        return this.scheme;
    }

    public void setScheme(ParticleScheme scheme)
    {
        this.scheme = scheme;
    }

    public void beforeSave(ParticleScheme scheme)
    {}
}
