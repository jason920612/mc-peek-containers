package com.jasonya.peekcontainers;

import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * Snapshot of the most recently peeked container, shown by {@link PeekOverlay}
 * for a few seconds. Stacks are copied so the render thread never reads a live
 * server-side container that another thread may be mutating.
 */
public final class PeekDisplay {
	// Written from the server thread (singleplayer read), read from the render
	// thread (overlay), so keep these visible across threads.
	private static volatile List<ItemStack> items = List.of();
	private static volatile long until = 0L;

	private PeekDisplay() {
	}

	public static void show(List<ItemStack> contents) {
		items = contents.stream().map(ItemStack::copy).toList();
		until = System.currentTimeMillis() + Config.get().displaySeconds * 1000L;
	}

	public static boolean isActive() {
		return !items.isEmpty() && System.currentTimeMillis() < until;
	}

	public static List<ItemStack> items() {
		return items;
	}

	public static void clear() {
		items = List.of();
		until = 0L;
	}
}
