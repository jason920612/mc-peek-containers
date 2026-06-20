package com.jasonya.peekcontainers;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client entry point for Peek Containers: registers the peek hotkey (default
 * {@code C}) and the HUD overlay, and drives the per-tick peek logic.
 */
public class PeekContainersClient implements ClientModInitializer {
	public static final String MOD_ID = "peekcontainers";
	public static final Logger LOGGER = LoggerFactory.getLogger("PeekContainers");

	private static KeyMapping peekKey;

	@Override
	public void onInitializeClient() {
		Config.get(); // load (and write defaults for) the config file

		peekKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.peekcontainers.peek",
				GLFW.GLFW_KEY_C,
				KeyMapping.Category.MISC
		));

		HudElementRegistry.addLast(
				Identifier.fromNamespaceAndPath(MOD_ID, "peek_overlay"),
				new PeekOverlay()
		);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			PeekState.tickExpiry();
			PeekManager.tick();
			while (peekKey.consumeClick()) {
				PeekManager.onPeekKey();
			}
		});

		LOGGER.info("Peek Containers client initialized");
	}
}
