package mchorse.bbs_mod.client.hooks;

/**
 * Implemented by the integrated server through the BBS coremod.
 */
public interface IServerTicker
{
    /**
     * Run <code>MinecraftServer.tick()</code> without the integrated server's
     * override (a non-virtual <code>super.tick()</code> call).
     */
    public void bbs$tickServer();
}
