package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.selectors.ISelectorOwnerProvider;
import mchorse.bbs_mod.selectors.SelectorOwner;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EntityLivingBase.class)
public abstract class LivingEntityMixin extends Entity implements ISelectorOwnerProvider
{
    public SelectorOwner selector = new SelectorOwner((EntityLivingBase) (Object) this);

    protected LivingEntityMixin(World world)
    {
        super(world);
    }

    @Override
    public SelectorOwner getOwner()
    {
        return this.selector;
    }
}