package mchorse.bbs_mod.selectors;

import net.minecraft.nbt.NBTException;
import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.StringUtils;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.entity.EntityList;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ReportedException;

import java.util.Objects;

public class EntitySelector implements IMapSerializable
{
    public boolean enabled = true;
    public Form form;
    public ResourceLocation entity;
    public String name = "";
    public NBTTagCompound nbt;

    public static NBTTagCompound writeNbt(EntityLivingBase mcEntity)
    {
        try
        {
            return mcEntity.writeToNBT(new NBTTagCompound());
        }
        catch (ReportedException e)
        {
            /* Vanilla never saves entities on the client, so other mods' entities
             * can fail here because of server-only state */
            return null;
        }
    }

    public boolean matchesType(EntityLivingBase mcEntity)
    {
        return this.enabled && EntityList.isMatchingName(mcEntity, this.entity);
    }

    public boolean usesNbt(EntityLivingBase mcEntity)
    {
        return this.nbt != null && this.matchesType(mcEntity);
    }

    public boolean matches(EntityLivingBase mcEntity)
    {
        if (!this.matchesType(mcEntity))
        {
            return false;
        }

        ITextComponent displayName = mcEntity.getDisplayName();

        if (this.nbt != null)
        {
            NBTTagCompound entityCompound = writeNbt(mcEntity);

            if (entityCompound == null || !this.compare(this.nbt, entityCompound))
            {
                return false;
            }
        }

        if (displayName != null && !this.name.isEmpty())
        {
            String a = displayName.getUnformattedText();

            return Objects.equals(a, this.name);
        }

        return true;
    }

    private boolean compare(NBTTagCompound source, NBTTagCompound base)
    {
        for (String key : source.getKeySet())
        {
            NBTBase a = source.getTag(key);
            NBTBase b = base.getTag(key);

            if (a instanceof NBTTagCompound aCompound && b instanceof NBTTagCompound bCompound)
            {
                return this.compare(aCompound, bCompound);
            }
            else if (!Objects.equals(a, b))
            {
                return false;
            }
        }

        return true;
    }

    @Override
    public void fromData(MapType data)
    {
        this.nbt = null;

        if (data.has("enabled")) this.enabled = data.getBool("enabled");
        if (data.has("form")) this.form = FormUtils.fromData(data.getMap("form"));
        if (data.has("entity")) this.entity = new ResourceLocation(data.getString("entity"));
        if (data.has("name")) this.name = data.getString("name");
        if (data.has("nbt"))
        {
            try
            {
                this.nbt = JsonToNBT.getTagFromJson(data.getString("nbt"));
            }
            catch (NBTException e)
            {
                e.printStackTrace();
            }
        }
    }

    @Override
    public void toData(MapType data)
    {
        data.putBool("enabled", this.enabled);
        if (this.form != null) data.put("form", FormUtils.toData(this.form));
        if (this.entity != null) data.putString("entity", this.entity.toString());
        if (!this.name.isEmpty()) data.putString("name", this.name);
        if (this.nbt != null) data.putString("nbt", this.nbt.toString());
    }
}
