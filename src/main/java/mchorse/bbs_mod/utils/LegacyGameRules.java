package mchorse.bbs_mod.utils;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;

public class LegacyGameRules
{
    public static final String EDITING_ID = "bbs:editing";

    public static <A> Codec<A> withLegacyEditingRule(Codec<A> codec)
    {
        return Codec.of(codec, new Decoder<A>()
        {
            @Override
            public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input)
            {
                Dynamic<T> data = new Dynamic<>(ops, input);

                if (data.get("bbsEditing").result().isPresent())
                {
                    if (data.get(EDITING_ID).result().isEmpty())
                    {
                        boolean editing = data.get("bbsEditing").asBoolean(false)
                            || data.get("bbsEditing").asString("").equals("true");

                        data = data.set(EDITING_ID, data.createBoolean(editing));
                    }

                    data = data.remove("bbsEditing");
                }

                return codec.decode(ops, data.getValue());
            }
        });
    }
}
