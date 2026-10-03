package mchorse.bbs_mod.client.renderer.item;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockEditorMenu;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;

public class GunItemRenderer extends FormItemRenderer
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
            item.properties.update(item.formEntity);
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

        GunProperties properties = item.properties;
        Form form = properties.getForm(mode);
        Transform transform = properties.getTransform(mode);

        if (mode.firstPerson() && BBSModClient.getGunZoom() != null && properties.getZoomForm() != null)
        {
            form = properties.getZoomForm();
            transform = properties.zoomTransform;
        }

        if (UIScreen.getCurrentMenu() instanceof UIModelBlockEditorMenu editorMenu && editorMenu.currentSection == editorMenu.sectionZoom)
        {
            form = editorMenu.getGunProperties().getZoomForm();
            transform = editorMenu.getGunProperties().zoomTransform;
        }

        item.expiration = 20;

        return form == null ? null : new State(form, item.formEntity, transform, mode, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    public Item get(ItemStack stack)
    {
        if (stack == null || stack.getItem() != BBSMod.GUN_ITEM)
        {
            return null;
        }

        this.checkLevel();

        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        Item item = this.map.get(stack);

        if (item == null || !Objects.equals(item.data, data))
        {
            item = new Item(GunProperties.get(stack), data);
            this.map.put(stack, item);
        }

        return item;
    }

    public static class Item
    {
        private final CustomData data;
        public GunProperties properties;
        public IEntity formEntity;
        public int expiration = 20;

        public Item(GunProperties properties, CustomData data)
        {
            this.data = data;
            this.properties = properties;
            this.formEntity = new StubEntity(Minecraft.getInstance().level);
        }
    }
}
