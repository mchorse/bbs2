package mchorse.bbs_mod.selectors;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.forms.Form;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public class SelectorOwner
{
    public IEntity entity;

    private Form form;
    private long check;
    private int nbtCheck;
    private CompoundTag lastNbt;

    private LivingEntity mcEntity;

    public SelectorOwner(LivingEntity mcEntity)
    {
        this.mcEntity = mcEntity;
        this.entity = new MCEntity(mcEntity);
    }

    public Form getForm()
    {
        return form;
    }

    public void update()
    {
        Level world = this.entity.getWorld();

        if (!world.isClientSide())
        {
            return;
        }

        this.check();
        this.entity.update();

        if (this.form != null)
        {
            this.form.update(this.entity);
        }
    }

    public void check()
    {
        EntitySelectors selectors = BBSModClient.getSelectors();

        if (this.nbtCheck <= 0)
        {
            this.nbtCheck = 10;

            CompoundTag newCompound = selectors.usesNbt(this.mcEntity) ? this.createNbtSnapshot() : null;

            if (!Objects.equals(newCompound, this.lastNbt))
            {
                this.check = 0;
            }

            this.lastNbt = newCompound;
        }

        if (this.check < selectors.getLastUpdate())
        {
            this.check = selectors.getLastUpdate();

            EntitySelector selectorFor = selectors.getSelectorFor(this.mcEntity);

            if (selectorFor != null)
            {
                this.form = FormUtils.copy(selectorFor.form);

                if (this.form != null)
                {
                    this.form.playMain();
                }
            }
            else
            {
                this.form = null;
            }
        }

        this.nbtCheck -= 1;
    }

    private CompoundTag createNbtSnapshot()
    {
        CompoundTag compound = EntitySelectors.saveNbt(this.mcEntity);

        if (compound == null)
        {
            return null;
        }

        CompoundTag snapshot = new CompoundTag();

        for (String key : this.createWhitelist())
        {
            Tag element = compound.get(key);

            if (element != null)
            {
                snapshot.put(key, element);
            }
        }

        return snapshot;
    }

    private Set<String> createWhitelist()
    {
        HashSet<String> strings = new HashSet<>();
        String s = BBSSettings.entitySelectorsPropertyWhitelist.get();
        String[] split = s.split(",");

        for (String string : split)
        {
            strings.add(string.trim());
        }

        return strings;
    }
}