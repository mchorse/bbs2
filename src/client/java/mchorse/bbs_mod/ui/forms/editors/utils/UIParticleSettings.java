package mchorse.bbs_mod.ui.forms.editors.utils;

import mchorse.bbs_mod.forms.forms.utils.ParticleSettings;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIListOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.particle.ParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class UIParticleSettings extends UIElement
{
    public UIButton particle;
    public UITextbox arguments;

    private ParticleSettings settings;
    private final Consumer<ParticleSettings> callback;

    public UIParticleSettings()
    {
        this(null);
    }

    public UIParticleSettings(Consumer<ParticleSettings> callback)
    {
        this.callback = callback;

        this.particle = new UIButton(UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_EDITOR_PICK, (b) ->
        {
            UIListOverlayPanel overlayPanel = new UIListOverlayPanel(UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_EDITOR_TITLE, (l) -> this.setParticle(new Identifier(l)));
            List<String> strings = new ArrayList<>();

            for (RegistryKey<ParticleType<?>> key : Registries.PARTICLE_TYPE.getKeys())
            {
                strings.add(key.getValue().toString());
            }

            overlayPanel.addValues(strings);
            overlayPanel.list.list.sort();
            overlayPanel.setValue(this.settings.particle.toString());

            UIOverlay.addOverlay(this.getContext(), overlayPanel);
        });

        this.arguments = new UITextbox(1000, this::setArguments);

        this.column().vertical().stretch();
        this.add(this.particle, this.arguments);
    }

    public void setSettings(ParticleSettings settings)
    {
        this.settings = settings;

        this.arguments.setText(settings.arguments);
    }

    protected void setParticle(Identifier id)
    {
        this.editSettings((settings) -> settings.particle = id);
    }

    protected void setArguments(String args)
    {
        this.editSettings((settings) -> settings.arguments = args);
    }

    private void editSettings(Consumer<ParticleSettings> edit)
    {
        if (this.callback != null)
        {
            this.settings = KeyframeFactories.PARTICLE_SETTINGS.copy(this.settings);
        }

        edit.accept(this.settings);

        if (this.callback != null)
        {
            this.callback.accept(this.settings);
        }
    }
}
