package mchorse.bbs_mod.selectors;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.StringUtils;
import net.minecraft.entity.LivingEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.crash.CrashException;

import java.util.Objects;

public class EntitySelector implements IMapSerializable
{
    public boolean enabled = true;
    public Form form;
    public Identifier entity;
    public String name = "";
    public NbtCompound nbt;

    public static NbtCompound writeNbt(LivingEntity mcEntity)
    {
        try
        {
            return mcEntity.writeNbt(new NbtCompound());
        }
        catch (CrashException e)
        {
            /* Vanilla never saves entities on the client, so other mods' entities
             * can fail here because of server-only state */
            return null;
        }
    }

    public boolean matchesType(LivingEntity mcEntity)
    {
        return this.enabled && Registries.ENTITY_TYPE.getId(mcEntity.getType()).equals(this.entity);
    }

    public boolean usesNbt(LivingEntity mcEntity)
    {
        return this.nbt != null && this.matchesType(mcEntity);
    }

    public boolean matches(LivingEntity mcEntity)
    {
        if (!this.matchesType(mcEntity))
        {
            return false;
        }

        Text displayName = mcEntity.getDisplayName();

        if (this.nbt != null)
        {
            NbtCompound entityCompound = writeNbt(mcEntity);

            if (entityCompound == null || !this.compare(this.nbt, entityCompound))
            {
                return false;
            }
        }

        if (displayName != null && !this.name.isEmpty())
        {
            String a = StringUtils.plainText(displayName.asOrderedText());

            return Objects.equals(a, this.name);
        }

        return true;
    }

    private boolean compare(NbtCompound source, NbtCompound base)
    {
        for (String key : source.getKeys())
        {
            NbtElement a = source.get(key);
            NbtElement b = base.get(key);

            if (a instanceof NbtCompound aCompound && b instanceof NbtCompound bCompound)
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
        if (data.has("entity")) this.entity = new Identifier(data.getString("entity"));
        if (data.has("name")) this.name = data.getString("name");
        if (data.has("nbt"))
        {
            try
            {
                this.nbt = (new StringNbtReader(new StringReader(data.getString("nbt")))).parseCompound();
            }
            catch (CommandSyntaxException e)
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