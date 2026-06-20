package com.jasonya.peekcontainers;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Tiny JSON config at {@code config/peekcontainers.json}. Loaded once at startup.
 */
public final class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("peekcontainers.json");

	/** On vanilla multiplayer in creative, read silently via pick-block (no chest animation). */
	public boolean silentInCreative = true;
	/** In survival multiplayer, skip trapped chests so peeking can't trigger redstone. */
	public boolean skipTrappedChests = true;
	/** How long the overlay stays on screen after a peek. */
	public int displaySeconds = 6;

	private static Config instance;

	public static Config get() {
		if (instance == null) {
			load();
		}
		return instance;
	}

	private static void load() {
		Config loaded = null;
		try {
			if (Files.exists(PATH)) {
				loaded = GSON.fromJson(Files.readString(PATH), Config.class);
			}
		} catch (Exception e) {
			PeekContainersClient.LOGGER.warn("Failed to read config, using defaults", e);
		}
		instance = loaded != null ? loaded : new Config();
		save();
	}

	private static void save() {
		try {
			Files.writeString(PATH, GSON.toJson(instance));
		} catch (Exception e) {
			PeekContainersClient.LOGGER.warn("Failed to write config", e);
		}
	}
}
