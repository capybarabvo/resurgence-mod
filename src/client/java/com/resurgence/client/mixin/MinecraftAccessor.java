package com.resurgence.client.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import com.mojang.realmsclient.gui.RealmsDataFetcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.telemetry.ClientTelemetryManager;
import net.minecraft.server.Services;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.CompletableFuture;

/** Accounts: everything in the game that was made for the player who started it. */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {
    @Accessor("services") Services resurgence$services();

    @Accessor("telemetryManager") ClientTelemetryManager resurgence$telemetry();

    @Mutable @Accessor("user") void resurgence$user(User v);

    @Mutable @Accessor("profileFuture") void resurgence$profile(CompletableFuture<ProfileResult> v);

    @Mutable @Accessor("userApiService") void resurgence$api(UserApiService v);

    @Mutable @Accessor("userPropertiesFuture") void resurgence$properties(CompletableFuture<UserApiService.UserProperties> v);

    @Mutable @Accessor("playerSocialManager") void resurgence$social(PlayerSocialManager v);

    @Mutable @Accessor("telemetryManager") void resurgence$telemetry(ClientTelemetryManager v);

    @Mutable @Accessor("profileKeyPairManager") void resurgence$keys(ProfileKeyPairManager v);

    @Mutable @Accessor("realmsDataFetcher") void resurgence$realms(RealmsDataFetcher v);

    @Accessor("reportingContext") void resurgence$reporting(ReportingContext v);
}
