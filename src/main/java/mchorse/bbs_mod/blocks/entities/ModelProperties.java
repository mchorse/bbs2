package mchorse.bbs_mod.blocks.entities;

import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;

public class ModelProperties implements IMapSerializable
{
    private Form form;
    private Form formThirdPerson;
    private Form formInventory;
    private Form formFirstPerson;

    private final Transform transform = new Transform();
    private final Transform transformThirdPerson = new Transform();
    private final Transform transformInventory = new Transform();
    private final Transform transformFirstPerson = new Transform();

    /* Equipment the rendered form's entity holds and wears (main/off hand + four armor slots),
     * applied to the entity every tick so the model renders them. */
    private ItemStack mainHand = ItemStack.EMPTY;
    private ItemStack offHand = ItemStack.EMPTY;
    private ItemStack armorHead = ItemStack.EMPTY;
    private ItemStack armorChest = ItemStack.EMPTY;
    private ItemStack armorLegs = ItemStack.EMPTY;
    private ItemStack armorFeet = ItemStack.EMPTY;

    private boolean enabled = true;
    private boolean global;
    private boolean shadow;
    private boolean lookAt;

    public Form getForm()
    {
        return this.form;
    }

    protected Form processForm(Form form)
    {
        if (form != null)
        {
            form.playMain();
        }

        return form;
    }

    public void setForm(Form form)
    {
        this.form = this.processForm(form);
    }

    public Form getFormThirdPerson()
    {
        return this.formThirdPerson;
    }

    public void setFormThirdPerson(Form form)
    {
        this.formThirdPerson = this.processForm(form);
    }

    public Form getFormInventory()
    {
        return this.formInventory;
    }

    public void setFormInventory(Form form)
    {
        this.formInventory = this.processForm(form);
    }

    public Form getFormFirstPerson()
    {
        return this.formFirstPerson;
    }

    public void setFormFirstPerson(Form form)
    {
        this.formFirstPerson = this.processForm(form);
    }

    public Transform getTransform()
    {
        return this.transform;
    }

    public Transform getTransformThirdPerson()
    {
        return this.transformThirdPerson;
    }

    public Transform getTransformInventory()
    {
        return this.transformInventory;
    }

    public Transform getTransformFirstPerson()
    {
        return this.transformFirstPerson;
    }

    public ItemStack getMainHand()
    {
        return this.mainHand;
    }

    public void setMainHand(ItemStack mainHand)
    {
        this.mainHand = mainHand == null ? ItemStack.EMPTY : mainHand;
    }

    public ItemStack getOffHand()
    {
        return this.offHand;
    }

    public void setOffHand(ItemStack offHand)
    {
        this.offHand = offHand == null ? ItemStack.EMPTY : offHand;
    }

    public ItemStack getArmorHead()
    {
        return this.armorHead;
    }

    public void setArmorHead(ItemStack armorHead)
    {
        this.armorHead = armorHead == null ? ItemStack.EMPTY : armorHead;
    }

    public ItemStack getArmorChest()
    {
        return this.armorChest;
    }

    public void setArmorChest(ItemStack armorChest)
    {
        this.armorChest = armorChest == null ? ItemStack.EMPTY : armorChest;
    }

    public ItemStack getArmorLegs()
    {
        return this.armorLegs;
    }

    public void setArmorLegs(ItemStack armorLegs)
    {
        this.armorLegs = armorLegs == null ? ItemStack.EMPTY : armorLegs;
    }

    public ItemStack getArmorFeet()
    {
        return this.armorFeet;
    }

    public void setArmorFeet(ItemStack armorFeet)
    {
        this.armorFeet = armorFeet == null ? ItemStack.EMPTY : armorFeet;
    }

    public boolean isEnabled()
    {
        return this.enabled;
    }

    public void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
    }

    public boolean isGlobal()
    {
        return this.global;
    }

    public void setGlobal(boolean global)
    {
        this.global = global;
    }

    public boolean isShadow()
    {
        return this.shadow;
    }

    public void setShadow(boolean shadow)
    {
        this.shadow = shadow;
    }

    public boolean isLookAt()
    {
        return this.lookAt;
    }

    public void setLookAt(boolean lookAt)
    {
        this.lookAt = lookAt;
    }

    public Form getForm(ModelTransformationMode mode)
    {
        Form form = this.form;

        if (mode == ModelTransformationMode.GUI && this.formInventory != null)
        {
            form = this.formInventory;
        }
        else if ((mode == ModelTransformationMode.THIRD_PERSON_LEFT_HAND || mode == ModelTransformationMode.THIRD_PERSON_RIGHT_HAND) && this.formThirdPerson != null)
        {
            form = this.formThirdPerson;
        }
        else if ((mode == ModelTransformationMode.FIRST_PERSON_LEFT_HAND || mode == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND) && this.formFirstPerson != null)
        {
            form = this.formFirstPerson;
        }

        return form;
    }

    public Transform getTransform(ModelTransformationMode mode)
    {
        Transform transform = this.transformThirdPerson;

        if (mode == ModelTransformationMode.GUI)
        {
            transform = this.transformInventory;
        }
        else if (mode == ModelTransformationMode.FIRST_PERSON_LEFT_HAND || mode == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND)
        {
            transform = this.transformFirstPerson;
        }
        else if (mode == ModelTransformationMode.GROUND)
        {
            transform = this.transform;
        }

        return transform;
    }

    @Override
    public void fromData(MapType data)
    {
        this.form = this.processForm(FormUtils.fromData(data.getMap("form")));
        this.formThirdPerson = this.processForm(FormUtils.fromData(data.getMap("formThirdPerson")));
        this.formInventory = this.processForm(FormUtils.fromData(data.getMap("formInventory")));
        this.formFirstPerson = this.processForm(FormUtils.fromData(data.getMap("formFirstPerson")));

        this.transform.fromData(data.getMap("transform"));
        this.transformThirdPerson.fromData(data.getMap("transformThirdPerson"));
        this.transformInventory.fromData(data.getMap("transformInventory"));
        this.transformFirstPerson.fromData(data.getMap("transformFirstPerson"));

        this.mainHand = readItem(data, "item_main_hand");
        this.offHand = readItem(data, "item_off_hand");
        this.armorHead = readItem(data, "item_head");
        this.armorChest = readItem(data, "item_chest");
        this.armorLegs = readItem(data, "item_legs");
        this.armorFeet = readItem(data, "item_feet");

        if (data.has("enabled")) this.enabled = data.getBool("enabled");
        this.shadow = data.getBool("shadow");
        this.global = data.getBool("global");
        this.lookAt = data.getBool("look_at");
    }

    @Override
    public void toData(MapType data)
    {
        data.put("form", FormUtils.toData(this.form));
        data.put("formThirdPerson", FormUtils.toData(this.formThirdPerson));
        data.put("formInventory", FormUtils.toData(this.formInventory));
        data.put("formFirstPerson", FormUtils.toData(this.formFirstPerson));

        data.put("transform", this.transform.toData());
        data.put("transformThirdPerson", this.transformThirdPerson.toData());
        data.put("transformInventory", this.transformInventory.toData());
        data.put("transformFirstPerson", this.transformFirstPerson.toData());

        writeItem(data, "item_main_hand", this.mainHand);
        writeItem(data, "item_off_hand", this.offHand);
        writeItem(data, "item_head", this.armorHead);
        writeItem(data, "item_chest", this.armorChest);
        writeItem(data, "item_legs", this.armorLegs);
        writeItem(data, "item_feet", this.armorFeet);

        data.putBool("enabled", this.enabled);
        data.putBool("shadow", this.shadow);
        data.putBool("global", this.global);
        data.putBool("look_at", this.lookAt);
    }

    /* Only non-empty stacks are written; an absent key reads back as {@link ItemStack#EMPTY}. */
    private static void writeItem(MapType data, String key, ItemStack stack)
    {
        if (stack != null && !stack.isEmpty())
        {
            data.put(key, KeyframeFactories.ITEM_STACK.toData(stack));
        }
    }

    private static ItemStack readItem(MapType data, String key)
    {
        return data.has(key) ? KeyframeFactories.ITEM_STACK.fromData(data.getMap(key)) : ItemStack.EMPTY;
    }

    public void update(IEntity entity)
    {
        entity.setEquipmentStack(EquipmentSlot.MAINHAND, this.mainHand);
        entity.setEquipmentStack(EquipmentSlot.OFFHAND, this.offHand);
        entity.setEquipmentStack(EquipmentSlot.HEAD, this.armorHead);
        entity.setEquipmentStack(EquipmentSlot.CHEST, this.armorChest);
        entity.setEquipmentStack(EquipmentSlot.LEGS, this.armorLegs);
        entity.setEquipmentStack(EquipmentSlot.FEET, this.armorFeet);

        if (this.form != null)
        {
            this.form.update(entity);
        }

        if (this.formThirdPerson != null)
        {
            this.formThirdPerson.update(entity);
        }

        if (this.formInventory != null)
        {
            this.formInventory.update(entity);
        }

        if (this.formFirstPerson != null)
        {
            this.formFirstPerson.update(entity);
        }
    }
}