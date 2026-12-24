package com.resurgence.client.mixin;

import com.mojang.realmsclient.gui.screens.RealmsNotificationsScreen;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(TitleScreen.class)
public interface TitleScreenAccessor {
    @Accessor("fading")
    boolean resurgence$fading();

    @Accessor("splash")
    SplashRenderer resurgence$splash();

    @Accessor("splash")
    void resurgence$splash(SplashRenderer splash);

    @Accessor("realmsNotificationsScreen")
    void resurgence$realms(RealmsNotificationsScreen screen);
}
