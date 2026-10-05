package mchorse.bbs_mod.commands;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public class CoordinatesArgument implements ArgumentType<CoordinatesArgument.Position>
{
    private final boolean center;

    public static CoordinatesArgument blockPos()
    {
        return new CoordinatesArgument(false);
    }

    public static CoordinatesArgument vec3()
    {
        return new CoordinatesArgument(true);
    }

    public static BlockPos getBlockPos(CommandContext<CommandSource> context, String name)
    {
        return new BlockPos(getVec3(context, name));
    }

    public static Vec3d getVec3(CommandContext<CommandSource> context, String name)
    {
        return context.getArgument(name, Position.class).resolve(context.getSource().getPosition());
    }

    private CoordinatesArgument(boolean center)
    {
        this.center = center;
    }

    @Override
    public Position parse(StringReader reader) throws CommandSyntaxException
    {
        double[] values = new double[3];
        boolean[] relative = new boolean[3];

        for (int i = 0; i < 3; i++)
        {
            if (i > 0)
            {
                reader.expect(' ');
            }

            relative[i] = reader.canRead() && reader.peek() == '~';

            if (relative[i])
            {
                reader.skip();
            }

            int start = reader.getCursor();

            values[i] = relative[i] && (!reader.canRead() || reader.peek() == ' ') ? 0 : reader.readDouble();

            if (this.center && i != 1 && !relative[i] && !reader.getString().substring(start, reader.getCursor()).contains("."))
            {
                values[i] += 0.5D;
            }
        }

        return new Position(values, relative);
    }

    public static class Position
    {
        private final double[] values;
        private final boolean[] relative;

        public Position(double[] values, boolean[] relative)
        {
            this.values = values;
            this.relative = relative;
        }

        public Vec3d resolve(Vec3d origin)
        {
            return new Vec3d(this.values[0] + (this.relative[0] ? origin.x : 0), this.values[1] + (this.relative[1] ? origin.y : 0), this.values[2] + (this.relative[2] ? origin.z : 0));
        }
    }
}
