package com.jasonya.peekcontainers.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes {@code ClientLevel#getBlockStatePredictionHandler()} (package-private)
 * so we can allocate a valid block-action sequence when sending the peek's
 * interaction packet, exactly like {@code MultiPlayerGameMode#startPrediction}.
 */
@Mixin(ClientLevel.class)
public interface ClientLevelAccessor {
	@Invoker("getBlockStatePredictionHandler")
	BlockStatePredictionHandler peekcontainers$getBlockStatePredictionHandler();
}
