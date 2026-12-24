package com.resurgence.client.compat;

import com.resurgence.client.ui.MenuScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** The settings button in the list of Mod Menu. Only Mod Menu loads this class, so the mod runs without it. */
public final class ModMenuEntry implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return MenuScreen::over;
    }
}
