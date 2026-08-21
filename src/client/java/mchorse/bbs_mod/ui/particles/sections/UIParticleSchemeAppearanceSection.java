package mchorse.bbs_mod.ui.particles.sections;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.particles.ParticleScheme;
import mchorse.bbs_mod.particles.components.appearance.ParticleComponentAppearanceBillboard;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcons;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.particles.UIParticleSchemePanel;
import mchorse.bbs_mod.ui.particles.utils.UIMolangExpression;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

public class UIParticleSchemeAppearanceSection extends UIParticleSchemeComponentSection<ParticleComponentAppearanceBillboard>
{
    public UIIcons mode;

    public UIMolangExpression sizeW;
    public UIMolangExpression sizeH;
    public UIMolangExpression uvX;
    public UIMolangExpression uvY;
    public UIMolangExpression uvW;
    public UIMolangExpression uvH;

    public UIElement flipbook;
    public UITrackpad stepX;
    public UITrackpad stepY;
    public UITrackpad fps;
    public UIMolangExpression max;
    public UIToggle stretch;
    public UIToggle loop;

    public UIParticleSchemeAppearanceSection(UIParticleSchemePanel parent)
    {
        super(parent);

        this.mode = new UIIcons((b) ->
        {
            this.component.flipbook = this.mode.getValue() == 1;
            this.updateElements();
            this.editor.dirty();
        });
        this.mode.add(Icons.IMAGE, UIKeys.SNOWSTORM_APPEARANCE_REGULAR);
        this.mode.add(Icons.FILM, UIKeys.SNOWSTORM_APPEARANCE_ANIMATED);

        this.sizeW = this.editor.moLang("appearance.width", () -> this.component.sizeW, (m) -> this.component.sizeW = m);
        this.sizeW.icon(Icons.HORIZONTAL).barColor(Colors.RED).tooltip(UIKeys.SNOWSTORM_APPEARANCE_WIDTH);
        this.sizeH = this.editor.moLang("appearance.height", () -> this.component.sizeH, (m) -> this.component.sizeH = m);
        this.sizeH.icon(Icons.VERTICAL).barColor(Colors.GREEN).tooltip(UIKeys.SNOWSTORM_APPEARANCE_HEIGHT);

        this.uvX = this.editor.moLang("appearance.uv_x", () -> this.component.uvX, (m) -> this.component.uvX = m);
        this.uvX.icon(Icons.X).barColor(Colors.RED).tooltip(UIKeys.SNOWSTORM_APPEARANCE_UV_X);
        this.uvY = this.editor.moLang("appearance.uv_y", () -> this.component.uvY, (m) -> this.component.uvY = m);
        this.uvY.icon(Icons.Y).barColor(Colors.GREEN).tooltip(UIKeys.SNOWSTORM_APPEARANCE_UV_Y);
        this.uvW = this.editor.moLang("appearance.uv_w", () -> this.component.uvW, (m) -> this.component.uvW = m);
        this.uvW.icon(Icons.HORIZONTAL).barColor(Colors.RED).tooltip(UIKeys.SNOWSTORM_APPEARANCE_UV_W);
        this.uvH = this.editor.moLang("appearance.uv_h", () -> this.component.uvH, (m) -> this.component.uvH = m);
        this.uvH.icon(Icons.VERTICAL).barColor(Colors.GREEN).tooltip(UIKeys.SNOWSTORM_APPEARANCE_UV_H);

        this.stepX = new UITrackpad((value) ->
        {
            this.component.stepX = value.floatValue();
            this.editor.dirty();
        });
        this.stepX.tooltip(UIKeys.SNOWSTORM_APPEARANCE_STEP_X);
        this.stepY = new UITrackpad((value) ->
        {
            this.component.stepY = value.floatValue();
            this.editor.dirty();
        });
        this.stepY.tooltip(UIKeys.SNOWSTORM_APPEARANCE_STEP_Y);
        this.fps = new UITrackpad((value) ->
        {
            this.component.fps = value.floatValue();
            this.editor.dirty();
        });
        this.fps.tooltip(UIKeys.SNOWSTORM_APPEARANCE_FPS);
        this.max = this.editor.moLang("appearance.max_frames", () -> this.component.maxFrame, (m) -> this.component.maxFrame = m);
        this.max.icon(Icons.GALLERY).tooltip(UIKeys.SNOWSTORM_APPEARANCE_MAX);

        this.stretch = new UIToggle(UIKeys.SNOWSTORM_APPEARANCE_STRETCH, (b) ->
        {
            this.component.stretchFPS = b.getValue();
            this.editor.dirty();
        });
        this.stretch.tooltip(UIKeys.SNOWSTORM_APPEARANCE_STRETCH_TOOLTIP);
        this.loop = new UIToggle(UIKeys.SNOWSTORM_APPEARANCE_LOOP, (b) ->
        {
            this.component.loop = b.getValue();
            this.editor.dirty();
        });
        this.loop.tooltip(UIKeys.SNOWSTORM_APPEARANCE_LOOP_TOOLTIP);

        this.flipbook = new UIElement();
        this.flipbook.column().vertical().stretch();
        this.flipbook.add(UI.label(UIKeys.SNOWSTORM_APPEARANCE_ANIMATED).marginTop(UIConstants.SCROLL_PADDING));
        this.flipbook.add(UI.row(5, 0, 20, this.stepX, this.stepY));
        this.flipbook.add(this.fps);
        this.flipbook.add(this.max);
        this.flipbook.add(UI.row(5, 0, 20, this.stretch, this.loop));

        this.fields.add(this.modeRow(this.mode));
        this.fields.add(UI.label(UIKeys.SNOWSTORM_APPEARANCE_SIZE));
        this.fields.add(this.sizeW, this.sizeH);
        this.fields.add(UI.label(UIKeys.SNOWSTORM_APPEARANCE_MAPPING).marginTop(UIConstants.SCROLL_PADDING));
        this.fields.add(this.uvX, this.uvY, this.uvW, this.uvH);
    }

    private void updateElements()
    {
        this.flipbook.removeFromParent();

        if (this.component.flipbook)
        {
            this.fields.add(this.flipbook);
        }

        this.resizeParent();
    }

    @Override
    public IKey getTitle()
    {
        return UIKeys.SNOWSTORM_APPEARANCE_TITLE;
    }

    @Override
    protected ParticleComponentAppearanceBillboard getComponent(ParticleScheme scheme)
    {
        return scheme.getOrCreate(ParticleComponentAppearanceBillboard.class);
    }

    @Override
    protected void fillData()
    {
        super.fillData();

        this.mode.setValue(this.component.flipbook ? 1 : 0);

        this.stepX.setValue(this.component.stepX);
        this.stepY.setValue(this.component.stepY);
        this.fps.setValue(this.component.fps);

        this.stretch.setValue(this.component.stretchFPS);
        this.loop.setValue(this.component.loop);

        this.updateElements();
    }
}