package mchorse.bbs_mod.actions.types.blocks;

import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import net.minecraft.util.math.BlockPos;

public abstract class BlockActionClip extends ActionClip
{
    public final ValueInt x = new ValueInt("x", 0);
    public final ValueInt y = new ValueInt("y", 0);
    public final ValueInt z = new ValueInt("z", 0);

    public BlockActionClip()
    {
        super();

        this.add(this.x);
        this.add(this.y);
        this.add(this.z);
    }

    /**
     * The stored block position converted to world space by adding the film's
     * relative coordinates.
     */
    protected BlockPos getWorldBlockPos(Film film)
    {
        Point relative = film == null ? Point.ZERO : film.relativeCoordinates.get();

        return new BlockPos(
            (int) Math.round(this.x.get() + relative.x),
            (int) Math.round(this.y.get() + relative.y),
            (int) Math.round(this.z.get() + relative.z)
        );
    }

    @Override
    public void shift(double dx, double dy, double dz)
    {
        super.shift(dx, dy, dz);

        this.x.set((int) Math.round(this.x.get() + dx));
        this.y.set((int) Math.round(this.y.get() + dy));
        this.z.set((int) Math.round(this.z.get() + dz));
    }
}