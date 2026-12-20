package com.resurgence.client;

import com.resurgence.ResurgenceClient;
import com.resurgence.client.hud.Hud;
import net.fabricmc.api.ClientModInitializer;

public class ResurgenceClientClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Config.load();
		Keybinds.register();
		Hud.register();
		ResurgenceClient.LOGGER.info("Resurgence Client loaded");
	}
}