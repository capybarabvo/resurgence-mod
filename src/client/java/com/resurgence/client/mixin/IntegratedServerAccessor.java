package com.resurgence.client.mixin;

import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.server.LanServerPinger;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Hosting: to change the rules, and to close the world again without leaving it. */
@Mixin(IntegratedServer.class)
public interface IntegratedServerAccessor {
    @Accessor("publishedPort")
    void resurgence$setPort(int port);

    @Accessor("publishedGameType")
    void resurgence$setMode(GameType mode);

    @Accessor("lanPinger")
    LanServerPinger resurgence$pinger();

    @Accessor("lanPinger")
    void resurgence$setPinger(LanServerPinger pinger);
}
