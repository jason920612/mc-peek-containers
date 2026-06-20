package com.jasonya.peekcontainers;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPickItemFromBlockPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Core peek logic. Chooses the lowest-impact way to read a container, all
 * verified against decompiled 26.2 source:
 * <ul>
 *   <li><b>Singleplayer</b>: read the integrated server's {@link Container}
 *       directly. Zero side effects.</li>
 *   <li><b>Multiplayer + creative</b>: {@link ServerboundPickItemFromBlockPacket}
 *       with data — the server bakes the contents into a picked item with no menu
 *       and no chest animation. We read it, then restore the inventory.</li>
 *   <li><b>Multiplayer + survival</b>: {@link ServerboundUseItemOnPacket} opens
 *       the menu just long enough to capture the contents packet (see
 *       {@code ClientPacketListenerMixin}). This necessarily animates the chest —
 *       it's the only path a survival client can read contents.</li>
 * </ul>
 */
public final class PeekManager {
	private PeekManager() {
	}

	// Pending creative pick-block read/restore.
	private static int tickCounter = 0;
	private static int pickReadTick = -1;
	private static ItemStack[] pickSnapshot = null;
	private static int pickOrigSelected = -1;

	public static void onPeekKey() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			return;
		}
		HitResult hit = mc.hitResult;
		if (hit == null || hit.getType() != HitResult.Type.BLOCK || !(hit instanceof BlockHitResult blockHit)) {
			return;
		}
		BlockPos pos = blockHit.getBlockPos();
		if (!(mc.level.getBlockEntity(pos) instanceof Container)) {
			mc.player.sendSystemMessage(Component.literal("[Peek] 準星目標不是容器"));
			return;
		}

		if (mc.hasSingleplayerServer()) {
			peekSingleplayer(mc, pos);
			return;
		}

		GameType mode = mc.gameMode != null ? mc.gameMode.getPlayerMode() : null;
		if (Config.get().silentInCreative && mode != null && mode.isCreative()) {
			peekViaPickBlock(mc, pos);
		} else {
			if (Config.get().skipTrappedChests && mc.level.getBlockState(pos).is(Blocks.TRAPPED_CHEST)) {
				mc.player.sendSystemMessage(Component.literal("[Peek] 跳過陷阱箱(避免觸發紅石);可在 config 關閉"));
				return;
			}
			peekMultiplayer(mc, blockHit, pos);
		}
	}

	// ---- Singleplayer: integrated-server BlockEntity read (server thread) ----
	private static void peekSingleplayer(Minecraft mc, BlockPos pos) {
		IntegratedServer server = mc.getSingleplayerServer();
		if (server == null || mc.level == null) {
			return;
		}
		var dimension = mc.level.dimension();
		server.execute(() -> {
			ServerLevel serverLevel = server.getLevel(dimension);
			if (serverLevel == null) {
				return;
			}
			if (!(serverLevel.getBlockEntity(pos) instanceof Container container)) {
				PeekContainersClient.LOGGER.warn("Peek: no container on server at {}", pos);
				return;
			}
			List<ItemStack> items = new ArrayList<>(container.getContainerSize());
			for (int i = 0; i < container.getContainerSize(); i++) {
				items.add(container.getItem(i));
			}
			PeekDisplay.show(items);
		});
	}

	// ---- Multiplayer survival: UseItemOn packet trick (mixin captures content) ----
	private static void peekMultiplayer(Minecraft mc, BlockHitResult blockHit, BlockPos pos) {
		ClientLevel level = mc.level;
		ClientPacketListener connection = mc.getConnection();
		if (level == null || connection == null) {
			return;
		}
		PeekState.beginPeek(pos);
		BlockStatePredictionHandler handler =
				((com.jasonya.peekcontainers.mixin.ClientLevelAccessor) (Object) level).peekcontainers$getBlockStatePredictionHandler();
		try (BlockStatePredictionHandler prediction = handler.startPredicting()) {
			int sequence = prediction.currentSequence();
			connection.send(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, blockHit, sequence));
		}
	}

	/** Called from the mixin when the contents packet for a survival peek arrives. */
	public static void deliverMultiplayerResult(List<ItemStack> items) {
		PeekDisplay.show(items);
	}

	// ---- Multiplayer creative: pick-block with data, then restore inventory ----
	private static void peekViaPickBlock(Minecraft mc, BlockPos pos) {
		LocalPlayer player = mc.player;
		ClientPacketListener connection = mc.getConnection();
		if (player == null || connection == null) {
			return;
		}
		Inventory inv = player.getInventory();
		pickOrigSelected = inv.getSelectedSlot();
		pickSnapshot = new ItemStack[36];
		for (int i = 0; i < 36; i++) {
			pickSnapshot[i] = inv.getItem(i).copy();
		}
		connection.send(new ServerboundPickItemFromBlockPacket(pos, true));
		pickReadTick = tickCounter + 6;
	}

	public static void tick() {
		tickCounter++;
		if (pickReadTick >= 0 && tickCounter >= pickReadTick) {
			pickReadTick = -1;
			readAndRestorePickBlock();
		}
	}

	private static void readAndRestorePickBlock() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		ClientPacketListener connection = mc.getConnection();
		if (player == null || connection == null || pickSnapshot == null) {
			pickSnapshot = null;
			return;
		}
		Inventory inv = player.getInventory();

		List<ItemStack> contents = null;
		for (int i = 0; i < 36; i++) {
			ItemStack current = inv.getItem(i);
			if (ItemStack.matches(current, pickSnapshot[i])) {
				continue;
			}
			ItemContainerContents cc = current.get(DataComponents.CONTAINER);
			if (cc != null && cc != ItemContainerContents.EMPTY) {
				List<ItemStack> list = new ArrayList<>();
				cc.nonEmptyItemCopyStream().forEach(list::add);
				if (!list.isEmpty()) {
					contents = list;
				}
			}
			// Restore the slot pick-block changed (server + client).
			connection.send(new ServerboundSetCreativeModeSlotPacket(menuSlot(i), pickSnapshot[i].copy()));
			inv.setItem(i, pickSnapshot[i].copy());
		}
		if (inv.getSelectedSlot() != pickOrigSelected) {
			inv.setSelectedSlot(pickOrigSelected);
			connection.send(new ServerboundSetCarriedItemPacket(pickOrigSelected));
		}
		pickSnapshot = null;

		if (contents != null) {
			PeekDisplay.show(contents);
		} else {
			player.sendSystemMessage(Component.literal("[Peek] 讀取失敗(可能延遲過高,稍後再試)"));
		}
	}

	/** Inventory index -> InventoryMenu slot: hotbar 0-8 -> 36-44, main 9-35 -> 9-35. */
	private static int menuSlot(int inventoryIndex) {
		return inventoryIndex <= 8 ? 36 + inventoryIndex : inventoryIndex;
	}
}
