package mchorse.bbs_mod.forms.sections;

import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.categories.FormCategory;
import mchorse.bbs_mod.forms.forms.AnchorForm;
import mchorse.bbs_mod.forms.forms.BillboardForm;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.ExtrudedForm;
import mchorse.bbs_mod.forms.forms.FramebufferForm;
import mchorse.bbs_mod.forms.forms.ItemForm;
import mchorse.bbs_mod.forms.forms.LabelForm;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.forms.forms.TrailForm;
import mchorse.bbs_mod.forms.forms.VanillaParticleForm;
import mchorse.bbs_mod.forms.forms.VideoForm;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;

import java.util.Arrays;
import java.util.List;

public class ExtraFormSection extends FormSection
{
    private static final List<String> mobAnimalsIds = Arrays.asList("minecraft:bat", "minecraft:chicken", "minecraft:cow", "minecraft:donkey", "minecraft:horse", "minecraft:llama", "minecraft:mooshroom", "minecraft:mule", "minecraft:ocelot", "minecraft:parrot", "minecraft:pig", "minecraft:polar_bear", "minecraft:rabbit", "minecraft:sheep", "minecraft:skeleton_horse", "minecraft:squid", "minecraft:wolf", "minecraft:zombie_horse");
    private static final List<String> mobNeutralIds = Arrays.asList("minecraft:enderman", "minecraft:snowman", "minecraft:villager", "minecraft:villager_golem");
    private static final List<String> mobHostileIds = Arrays.asList("minecraft:blaze", "minecraft:cave_spider", "minecraft:creeper", "minecraft:elder_guardian", "minecraft:ender_dragon", "minecraft:endermite", "minecraft:evocation_illager", "minecraft:ghast", "minecraft:giant", "minecraft:guardian", "minecraft:husk", "minecraft:illusion_illager", "minecraft:magma_cube", "minecraft:shulker", "minecraft:silverfish", "minecraft:skeleton", "minecraft:slime", "minecraft:spider", "minecraft:stray", "minecraft:vex", "minecraft:vindication_illager", "minecraft:witch", "minecraft:wither", "minecraft:wither_skeleton", "minecraft:zombie", "minecraft:zombie_pigman", "minecraft:zombie_villager");
    private static final List<String> mobMiscIds = Arrays.asList("minecraft:armor_stand", "minecraft:arrow", "minecraft:boat", "minecraft:ender_crystal", "minecraft:minecart", "minecraft:shulker_bullet", "minecraft:spectral_arrow");

    private FormCategory mobsAnimals;
    private FormCategory mobsNeutral;
    private FormCategory mobsHostile;
    private FormCategory mobsMisc;
    private FormCategory extra;
    private List<FormCategory> categories;

    public ExtraFormSection(FormCategories parent)
    {
        super(parent);
    }

    @Override
    public void initiate()
    {
        FormCategory extra = new FormCategory(UIKeys.FORMS_CATEGORIES_EXTRA, this.parent.visibility.get("extra"));
        AnchorForm anchor = new AnchorForm();
        BillboardForm billboard = new BillboardForm();
        LabelForm label = new LabelForm();
        ExtrudedForm extruded = new ExtrudedForm();
        StructureForm structure = new StructureForm();
        BlockForm block = new BlockForm();
        ItemForm item = new ItemForm();
        VanillaParticleForm vanillaParticle = new VanillaParticleForm();
        TrailForm trail = new TrailForm();

        billboard.texture.set(Link.ERROR);
        extruded.texture.set(Link.ERROR);
        structure.structure.set("default_tree");
        structure.biome.set(Link.create("minecraft:plains"));
        block.blockState.set(Blocks.GRASS.getDefaultState());
        item.stack.set(new ItemStack(Items.STICK));

        /* McHorse model */
        ModelForm mchorse = new ModelForm();
        ModelForm muzzle = new ModelForm();
        BodyPart muzzlePart = new BodyPart("");

        mchorse.name.set("McHorse");
        mchorse.model.set("player/steve");
        mchorse.texture.set(Link.assets("models/player/mcmuzzle/mchorse.png"));
        muzzle.model.set("player/mcmuzzle");
        muzzlePart.setForm(muzzle);
        muzzlePart.bone.set("head");
        mchorse.parts.addBodyPart(muzzlePart);

        extra.addForm(anchor);
        extra.addForm(billboard);
        extra.addForm(label);
        extra.addForm(extruded);
        extra.addForm(structure);
        extra.addForm(block);
        extra.addForm(item);
        extra.addForm(vanillaParticle);
        extra.addForm(trail);
        extra.addForm(new FramebufferForm());
        extra.addForm(new VideoForm());
        extra.addForm(mchorse);

        this.mobsAnimals = new FormCategory(UIKeys.FORMS_CATEGORIES_MOBS_ANIMALS, this.parent.visibility.get("mobs_animals"));
        this.mobsNeutral = new FormCategory(UIKeys.FORMS_CATEGORIES_MOBS_NEUTRAL, this.parent.visibility.get("mobs_neutral"));
        this.mobsHostile = new FormCategory(UIKeys.FORMS_CATEGORIES_MOBS_HOSTILE, this.parent.visibility.get("mobs_hostile"));
        this.mobsMisc = new FormCategory(UIKeys.FORMS_CATEGORIES_MOBS_MISC, this.parent.visibility.get("mobs_misc"));
        this.extra = extra;

        this.fillMobs(this.mobsAnimals, mobAnimalsIds);
        this.fillMobs(this.mobsNeutral, mobNeutralIds);
        this.fillMobs(this.mobsHostile, mobHostileIds);
        this.fillMobs(this.mobsMisc, mobMiscIds);

        this.categories = Arrays.asList(this.extra, this.mobsAnimals, this.mobsNeutral, this.mobsHostile, this.mobsMisc);
    }

    private void fillMobs(FormCategory category, List<String> ids)
    {
        for (String mobId : ids)
        {
            MobForm form = new MobForm();

            form.mobID.set(mobId);
            category.addForm(form);
        }
    }

    @Override
    public List<FormCategory> getCategories()
    {
        return this.categories;
    }
}
