package mchorse.bbs_mod.data;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Dynamic;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;

import java.util.ArrayList;
import java.util.List;

public final class MinecraftParticleData
{
    public static ParticleOptions read(Identifier particle, String arguments, HolderLookup.Provider registries)
    {
        String options = arguments.trim();

        try
        {
            if (options.startsWith("{") || options.isEmpty())
            {
                StringReader reader = new StringReader(particle + options);
                ParticleOptions parsed = ParticleArgument.readParticle(reader, registries);

                reader.skipWhitespace();

                if (reader.canRead())
                {
                    throw new MinecraftDataException("Unexpected particle arguments: " + reader.getRemaining());
                }

                return parsed;
            }

            String legacy = particle + " " + validateLegacy(particle, options);
            Dynamic<Tag> converted = DataFixers.getDataFixer().update(References.PARTICLE, new Dynamic<>(NbtOps.INSTANCE, StringTag.valueOf(legacy)), MinecraftData.LEGACY_DATA_VERSION, MinecraftData.currentVersion());

            return ParticleTypes.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), converted.getValue()).getOrThrow(MinecraftDataException::new);
        }
        catch (CommandSyntaxException | NumberFormatException e)
        {
            throw new MinecraftDataException("Cannot read particle " + particle + ": " + e.getMessage());
        }
    }

    private static String validateLegacy(Identifier particle, String options) throws CommandSyntaxException
    {
        switch (particle.toString())
        {
            case "minecraft:item":
            {
                StringReader reader = new StringReader(options);
                Identifier item = Identifier.read(reader);

                reader.skipWhitespace();

                return item + (reader.canRead() ? TagParser.parseCompoundFully(reader.getRemaining()).toString() : "");
            }
            case "minecraft:block", "minecraft:block_marker", "minecraft:falling_dust", "minecraft:dust_pillar":
            {
                StringReader reader = new StringReader(options);
                Identifier block = Identifier.read(reader);
                List<String> properties = new ArrayList<>();

                if (reader.canRead())
                {
                    reader.expect('[');
                    reader.skipWhitespace();

                    while (reader.canRead() && reader.peek() != ']')
                    {
                        String key = reader.readString();

                        reader.skipWhitespace();
                        reader.expect('=');
                        reader.skipWhitespace();

                        String value = reader.readString();

                        properties.add(key + "=" + value);
                        reader.skipWhitespace();

                        if (!reader.canRead() || reader.peek() != ',')
                        {
                            break;
                        }

                        reader.skip();
                        reader.skipWhitespace();
                    }

                    reader.expect(']');
                    reader.skipWhitespace();

                    if (reader.canRead())
                    {
                        throw new MinecraftDataException("Unexpected block particle arguments: " + reader.getRemaining());
                    }
                }

                return block + (properties.isEmpty() ? "" : "[" + String.join(",", properties) + "]");
            }
            default:
            {
                int count = switch (particle.toString())
                {
                    case "minecraft:dust", "minecraft:vibration" -> 4;
                    case "minecraft:dust_color_transition" -> 7;
                    case "minecraft:shriek", "minecraft:sculk_charge" -> 1;
                    default -> throw new MinecraftDataException("Unknown legacy particle arguments for " + particle);
                };
                String[] values = options.split("\\s+");

                if (values.length != count)
                {
                    throw new MinecraftDataException("Expected " + count + " particle arguments for " + particle);
                }

                for (String value : values)
                {
                    if (!Double.isFinite(Double.parseDouble(value)))
                    {
                        throw new MinecraftDataException("Particle arguments must be finite numbers");
                    }
                }

                if (particle.getPath().equals("shriek") || particle.getPath().equals("vibration"))
                {
                    Integer.parseInt(values[values.length - 1]);
                }

                return String.join(" ", values);
            }
        }
    }

    private MinecraftParticleData()
    {}
}
