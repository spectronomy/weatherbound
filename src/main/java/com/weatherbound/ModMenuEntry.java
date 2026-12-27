package com.weatherbound;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public class ModMenuEntry implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return Weatherbound.HAS_SETTINGS_SCREEN ? SettingsScreen::create : parent -> null;
	}
}
