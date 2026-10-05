package mchorse.bbs_mod.actions;

import com.github.bsideup.jabel.Desugar;
import com.google.common.collect.MapMaker;
import com.mojang.authlib.GameProfile;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.inventory.IInventory;
import net.minecraft.scoreboard.Team;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IInteractionObject;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class SuperFakePlayer extends FakePlayer
{
    private static final GameProfile PROFILE = new GameProfile(UUID.fromString("12345678-9ABC-DEF1-2345-6789ABCDEF69"), "[BBS Player]");
    private static final Map<SuperFakePlayer.FakePlayerKey, SuperFakePlayer> FAKE_PLAYER_MAP = new MapMaker().weakValues().makeMap();

    public static SuperFakePlayer get(WorldServer world)
    {
        Objects.requireNonNull(world, "World may not be null.");

        return FAKE_PLAYER_MAP.computeIfAbsent(new SuperFakePlayer.FakePlayerKey(world, PROFILE), key -> new SuperFakePlayer(key.world, key.profile));
    }

    protected SuperFakePlayer(WorldServer world, GameProfile profile)
    {
        super(world, profile);

        this.connection = new SuperFakePlayerNetworkHandler(this);
    }

    @Override
    public Vec3d getPositionVector()
    {
        return new Vec3d(this.posX, this.posY, this.posZ);
    }

    @Override
    public boolean canUseCommand(int level, String command)
    {
        return level <= 2;
    }

    @Override
    public boolean sendCommandFeedback()
    {
        return false;
    }

    @Override
    public Team getTeam()
    {
        return null;
    }

    @Override
    public SleepResult trySleep(BlockPos pos)
    {
        return SleepResult.OTHER_PROBLEM;
    }

    @Override
    public boolean startRiding(Entity entity, boolean force)
    {
        return false;
    }

    @Override
    public void openEditSign(TileEntitySign sign)
    {}

    @Override
    public void displayGUIChest(IInventory inventory)
    {}

    @Override
    public void displayGui(IInteractionObject object)
    {}

    @Override
    public void openGuiHorseInventory(AbstractHorse horse, IInventory inventory)
    {}

    @Desugar
    private record FakePlayerKey(WorldServer world, GameProfile profile)
    {}
}