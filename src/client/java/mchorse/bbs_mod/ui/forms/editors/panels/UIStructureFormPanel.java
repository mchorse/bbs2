package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.forms.structure.StructureLoader;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.Biome;

import java.util.ArrayList;
import java.util.List;

public class UIStructureFormPanel extends UIFormPanel<StructureForm>
{
    private static List<String> biomes;

    public UIButton pickStructure;
    public UIButton pickBiome;
    public UITrackpad centerX;
    public UITrackpad centerY;
    public UITrackpad centerZ;

    private static Registry<Biome> biomeRegistry(MinecraftClient mc)
    {
        return mc != null && mc.world != null ? mc.world.getRegistryManager().get(RegistryKeys.BIOME) : null;
    }

    public UIStructureFormPanel(UIForm editor)
    {
        super(editor);

        if (biomes == null)
        {
            Registry<Biome> registry = biomeRegistry(MinecraftClient.getInstance());
            biomes = new ArrayList<>();

            if (registry != null)
            {
                for (Identifier id : registry.getIds())
                {
                    biomes.add(id.toString());
                }
            }
        }

        this.pickStructure = new UIButton(UIKeys.FORMS_EDITORS_STRUCTURE_PICK_STRUCTURE, (b) ->
        {
            UISearchListContextMenu<String> menu = UISearchListContextMenu.strings(UIKeys.GENERAL_SEARCH, false, StructureLoader.listStructures(), (s) ->
            {
                this.setValue(this.form.structure, s);
            });

            menu.set(this.form.structure.toString());
            this.getContext().replaceContextMenu(menu);
        });

        this.pickBiome = new UIButton(UIKeys.FORMS_EDITORS_STRUCTURE_PICK_BIOME, (b) ->
        {
            UISearchListContextMenu<String> menu = UISearchListContextMenu.strings(UIKeys.GENERAL_SEARCH, false, biomes, (s) ->
            {
                this.setValue(this.form.biome, Link.create(s));
            });

            menu.set(this.form.biome.get().toString());
            this.getContext().replaceContextMenu(menu);
        });

        this.centerX = new UITrackpad((v) -> this.setValue(this.form.centerX, v.floatValue()));
        this.centerY = new UITrackpad((v) -> this.setValue(this.form.centerY, v.floatValue()));
        this.centerZ = new UITrackpad((v) -> this.setValue(this.form.centerZ, v.floatValue()));
        this.centerX.textbox.setColor(Colors.RED);
        this.centerY.textbox.setColor(Colors.GREEN);
        this.centerZ.textbox.setColor(Colors.BLUE);
        this.animate(this.centerX, () -> this.form.centerX);
        this.animate(this.centerY, () -> this.form.centerY);
        this.animate(this.centerZ, () -> this.form.centerZ);

        this.decorateAnimatable(this.pickStructure, () -> this.form.structure);
        this.decorateAnimatable(this.pickBiome, () -> this.form.biome);

        this.options.add(
            this.pickStructure,
            this.pickBiome,
            UI.label(UIKeys.FORMS_EDITORS_STRUCTURE_CENTER),
            UI.row(this.centerX, this.centerY, this.centerZ)
        );
    }
}
