package com.resurgence.client;

import com.resurgence.ResurgenceClient;
import com.resurgence.client.hud.CrosshairHud;
import com.resurgence.client.hosting.Hosting;
import com.resurgence.client.hud.Hud;
import com.resurgence.client.hud.MediaControls;
import com.resurgence.client.modules.Modules;
import net.fabricmc.api.ClientModInitializer;

public class ResurgenceClientClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Config.load();
		Keybinds.register();
		Hud.register();
		MediaControls.register();
		CrosshairHud.register();
		Modules.register();
		Hosting.init();
		ResurgenceClient.LOGGER.info("Resurgence Client loaded");
	}
}