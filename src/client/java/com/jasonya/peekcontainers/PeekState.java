package com.jasonya.peekcontainers;

import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * Shared state for an in-flight multiplayer peek.
 *
 * <p>All access happens on the client thread (packet handlers run via
 * {@code PacketUtils.ensureRunningOnSameThread}, and the keybind is polled on
 * the client tick), so plain statics are safe here — no synchronization needed.
 */
public final class PeekState {
	private static final long TIMEOUT_MILLIS = 2000L;

	private static boolean pending = false;
	private static int containerId = -1;
	@Nullable
	private static BlockPos targetPos = null;
	private static long expiryMillis = 0L;

	private PeekState() {
	}

	/** Marks that we just asked the server to open {@code pos} so we can read it. */
	public static void beginPeek(BlockPos pos) {
		pending = true;
		containerId = -1;
		targetPos = pos;
		expiryMillis = System.currentTimeMillis() + TIMEOUT_MILLIS;
	}

	public static boolean isPending() {
		return pending;
	}

	public static void setContainerId(int id) {
		containerId = id;
	}

	public static int getContainerId() {
		return containerId;
	}

	@Nullable
	public static BlockPos getTargetPos() {
		return targetPos;
	}

	public static void clear() {
		pending = false;
		containerId = -1;
		targetPos = null;
	}

	/** Safety net: drop a peek that never received its contents (e.g. locked chest). */
	public static void tickExpiry() {
		if (pending && System.currentTimeMillis() > expiryMillis) {
			clear();
		}
	}
}
