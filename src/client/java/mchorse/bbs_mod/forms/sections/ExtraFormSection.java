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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import java.util.Arrays;
import java.util.List;

public class ExtraFormSection extends FormSection
{
    private static final ItemStackTemplate DEFAULT_ITEM = new ItemStackTemplate(Items.STICK);
    private static final List<EntityType<?>> MOB_ANIMALS = Arrays.asList(EntityTypes.ARMADILLO, EntityTypes.AXOLOTL, EntityTypes.BAT, EntityTypes.BEE, EntityTypes.CAMEL, EntityTypes.CAMEL_HUSK, EntityTypes.CAT, EntityTypes.CHICKEN, EntityTypes.COD, EntityTypes.COW, EntityTypes.DOLPHIN, EntityTypes.DONKEY, EntityTypes.FOX, EntityTypes.FROG, EntityTypes.GLOW_SQUID, EntityTypes.GOAT, EntityTypes.HAPPY_GHAST, EntityTypes.HORSE, EntityTypes.LLAMA, EntityTypes.MOOSHROOM, EntityTypes.MULE, EntityTypes.NAUTILUS, EntityTypes.OCELOT, EntityTypes.PANDA, EntityTypes.PARROT, EntityTypes.PIG, EntityTypes.POLAR_BEAR, EntityTypes.PUFFERFISH, EntityTypes.RABBIT, EntityTypes.SALMON, EntityTypes.SHEEP, EntityTypes.SKELETON_HORSE, EntityTypes.SNIFFER, EntityTypes.SQUID, EntityTypes.TADPOLE, EntityTypes.TRADER_LLAMA, EntityTypes.TROPICAL_FISH, EntityTypes.TURTLE, EntityTypes.WOLF, EntityTypes.ZOMBIE_HORSE, EntityTypes.ZOMBIE_NAUTILUS);
    private static final List<EntityType<?>> MOB_NEUTRAL = Arrays.asList(EntityTypes.ALLAY, EntityTypes.COPPER_GOLEM, EntityTypes.ENDERMAN, EntityTypes.IRON_GOLEM, EntityTypes.PIGLIN, EntityTypes.SNOW_GOLEM, EntityTypes.STRIDER, EntityTypes.SULFUR_CUBE, EntityTypes.VILLAGER, EntityTypes.WANDERING_TRADER);
    private static final List<EntityType<?>> MOB_HOSTILE = Arrays.asList(EntityTypes.BLAZE, EntityTypes.BOGGED, EntityTypes.BREEZE, EntityTypes.CAVE_SPIDER, EntityTypes.CREAKING, EntityTypes.CREEPER, EntityTypes.DROWNED, EntityTypes.ELDER_GUARDIAN, EntityTypes.ENDER_DRAGON, EntityTypes.ENDERMITE, EntityTypes.EVOKER, EntityTypes.GHAST, EntityTypes.GIANT, EntityTypes.GUARDIAN, EntityTypes.HOGLIN, EntityTypes.HUSK, EntityTypes.ILLUSIONER, EntityTypes.MAGMA_CUBE, EntityTypes.PARCHED, EntityTypes.PHANTOM, EntityTypes.PIGLIN_BRUTE, EntityTypes.PILLAGER, EntityTypes.RAVAGER, EntityTypes.SHULKER, EntityTypes.SILVERFISH, EntityTypes.SKELETON, EntityTypes.SLIME, EntityTypes.SPIDER, EntityTypes.STRAY, EntityTypes.VEX, EntityTypes.VINDICATOR, EntityTypes.WARDEN, EntityTypes.WITCH, EntityTypes.WITHER, EntityTypes.WITHER_SKELETON, EntityTypes.ZOGLIN, EntityTypes.ZOMBIE, EntityTypes.ZOMBIE_VILLAGER, EntityTypes.ZOMBIFIED_PIGLIN);
    private static final List<EntityType<?>> MOB_MISC = Arrays.asList(EntityTypes.ACACIA_BOAT, EntityTypes.ACACIA_CHEST_BOAT, EntityTypes.ARMOR_STAND, EntityTypes.ARROW, EntityTypes.BAMBOO_CHEST_RAFT, EntityTypes.BAMBOO_RAFT, EntityTypes.BIRCH_BOAT, EntityTypes.BIRCH_CHEST_BOAT, EntityTypes.CHERRY_BOAT, EntityTypes.CHERRY_CHEST_BOAT, EntityTypes.CHEST_MINECART, EntityTypes.COMMAND_BLOCK_MINECART, EntityTypes.CUSHION, EntityTypes.DARK_OAK_BOAT, EntityTypes.DARK_OAK_CHEST_BOAT, EntityTypes.END_CRYSTAL, EntityTypes.FURNACE_MINECART, EntityTypes.GLOW_ITEM_FRAME, EntityTypes.HOPPER_MINECART, EntityTypes.ITEM_FRAME, EntityTypes.JUNGLE_BOAT, EntityTypes.JUNGLE_CHEST_BOAT, EntityTypes.LIGHTNING_BOLT, EntityTypes.MANGROVE_BOAT, EntityTypes.MANGROVE_CHEST_BOAT, EntityTypes.MANNEQUIN, EntityTypes.MINECART, EntityTypes.OAK_BOAT, EntityTypes.OAK_CHEST_BOAT, EntityTypes.PAINTING, EntityTypes.PALE_OAK_BOAT, EntityTypes.PALE_OAK_CHEST_BOAT, EntityTypes.POPLAR_BOAT, EntityTypes.POPLAR_CHEST_BOAT, EntityTypes.SHULKER_BULLET, EntityTypes.SPAWNER_MINECART, EntityTypes.SPECTRAL_ARROW, EntityTypes.SPRUCE_BOAT, EntityTypes.SPRUCE_CHEST_BOAT, EntityTypes.TNT, EntityTypes.TNT_MINECART, EntityTypes.TRIDENT);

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
        block.blockState.set(Blocks.GRASS_BLOCK.defaultBlockState());
        item.stack.set(DEFAULT_ITEM.create());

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

        this.fillMobs(this.mobsAnimals, MOB_ANIMALS);
        this.fillMobs(this.mobsNeutral, MOB_NEUTRAL);
        this.fillMobs(this.mobsHostile, MOB_HOSTILE);
        this.fillMobs(this.mobsMisc, MOB_MISC);

        this.categories = Arrays.asList(this.extra, this.mobsAnimals, this.mobsNeutral, this.mobsHostile, this.mobsMisc);
    }

    private void fillMobs(FormCategory category, List<EntityType<?>> types)
    {
        for (EntityType<?> type : types)
        {
            MobForm form = new MobForm();

            form.mobID.set(EntityType.getKey(type).toString());
            category.addForm(form);
        }
    }

    @Override
    public List<FormCategory> getCategories()
    {
        return this.categories;
    }
}
