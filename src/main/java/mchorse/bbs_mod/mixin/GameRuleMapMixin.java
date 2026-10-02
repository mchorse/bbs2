package mchorse.bbs_mod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Codec;
import mchorse.bbs_mod.utils.LegacyGameRules;
import net.minecraft.world.level.gamerules.GameRuleMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRuleMap.class)
public class GameRuleMapMixin
{
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;xmap(Ljava/util/function/Function;Ljava/util/function/Function;)Lcom/mojang/serialization/Codec;"))
    private static Codec<GameRuleMap> bbs$readLegacyEditingRule(Codec<GameRuleMap> codec)
    {
        return LegacyGameRules.withLegacyEditingRule(codec);
    }
}
