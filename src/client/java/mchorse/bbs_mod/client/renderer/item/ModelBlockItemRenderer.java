package mchorse.bbs_mod.client.renderer.item;

import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.ItemDataUtils;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.entity.BlockEntityType;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;

public class ModelBlockItemRenderer extends FormItemRenderer
{
    private final Map<ItemStack, Item> map = new IdentityHashMap<>();
    private ClientLevel level;

    public void clear()
    {
        this.map.clear();
        this.level = null;
    }

    private void checkLevel()
    {
        ClientLevel level = Minecraft.getInstance().level;

        if (this.level != level)
        {
            this.clear();
            this.level = level;
        }
    }

    public void update()
    {
        this.checkLevel();

        Iterator<Item> it = this.map.values().iterator();

        while (it.hasNext())
        {
            Item item = it.next();

            if (item.expiration <= 0)
            {
                it.remove();
                continue;
            }

            item.expiration -= 1;
            item.entity.getProperties().update(item.formEntity);
            item.formEntity.update();
        }
    }

    @Override
    public State extract(ItemStack stack, ItemDisplayContext mode)
    {
        Item item = this.get(stack);

        if (item == null)
        {
            return null;
        }

        ModelProperties properties = item.entity.getProperties();
        Form form = properties.getForm(mode);

        item.expiration = 20;

        return form == null ? null : new State(form, item.formEntity, properties.getTransform(mode), mode, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    public Item get(ItemStack stack)
    {
        if (stack == null || stack.getItem() != BBSMod.MODEL_BLOCK_ITEM)
        {
            return null;
        }

        this.checkLevel();

        TypedEntityData<BlockEntityType<?>> data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        Item item = this.map.get(stack);

        if (item == null || !Objects.equals(item.data, data))
        {
            CompoundTag nbt = ItemDataUtils.getModelData(stack);
            ModelBlockEntity entity = new ModelBlockEntity(BlockPos.ZERO, BBSMod.MODEL_BLOCK.defaultBlockState());

            entity.getProperties().fromData((MapType) DataStorageUtils.fromNbt(nbt.getCompoundOrEmpty("Properties")));
            item = new Item(entity, data);
            this.map.put(stack, item);
        }

        return item;
    }

    public static class Item
    {
        private final TypedEntityData<BlockEntityType<?>> data;
        public ModelBlockEntity entity;
        public IEntity formEntity;
        public int expiration = 20;

        public Item(ModelBlockEntity entity, TypedEntityData<BlockEntityType<?>> data)
        {
            this.data = data;
            this.entity = entity;
            this.formEntity = new StubEntity(Minecraft.getInstance().level);
        }
    }
}
