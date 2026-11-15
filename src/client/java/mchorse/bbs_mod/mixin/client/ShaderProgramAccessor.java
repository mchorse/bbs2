package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.gl.ShaderProgram;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ShaderProgram.class)
public interface ShaderProgramAccessor
{
    @Accessor("activeProgramGlRef")
    public static void bbs$setActiveProgramGlRef(int ref)
    {
        throw new AssertionError();
    }
}
