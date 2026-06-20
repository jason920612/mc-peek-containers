package com.jasonya.peekcontainers.mixin;

import com.jasonya.peekcontainers.PeekManager;
import com.jasonya.peekcontainers.PeekState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts the two vanilla packets that make up "open a container" so a
 * survival peek never shows a GUI. Targets verified against decompiled 26.2:
 * {@code handleOpenScreen} (the GUI popup) and {@code handleContainerContent}
 * (the {@code List<ItemStack>}).
 */
@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {

	@Inject(method = "handleOpenScreen", at = @At("HEAD"), cancellable = true)
	private void peekcontainers$onOpenScreen(ClientboundOpenScreenPacket packet, CallbackInfo ci) {
		if (PeekState.isPending()) {
			PeekState.setContainerId(packet.getContainerId());
			ci.cancel();
		}
	}

	@Inject(method = "handleContainerContent", at = @At("HEAD"), cancellable = true)
	private void peekcontainers$onContainerContent(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
		if (PeekState.isPending() && packet.containerId() == PeekState.getContainerId()) {
			PeekManager.deliverMultiplayerResult(packet.items());

			ClientPacketListener connection = Minecraft.getInstance().getConnection();
			if (connection != null) {
				connection.send(new ServerboundContainerClosePacket(packet.containerId()));
			}

			PeekState.clear();
			ci.cancel();
		}
	}
}
