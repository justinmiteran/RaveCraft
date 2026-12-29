package com.ravecraft.mod.network;

import com.ravecraft.mod.blockentity.ProcessorBlockEntity;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.network.payload.ProcessorSettingsPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Server side of the processor screen: applies the output a player sends, if the player can reach the processor. */
public final class ProcessorNetwork {
	/** How far past their reach a player may still set a processor, in blocks: the screen stays open as they move. */
	private static final double REACH_BUFFER = 1.0;

	private ProcessorNetwork() {
	}

	/** Registers the handler of {@link ProcessorSettingsPayload}, on the slider budget of {@link SpeakerNetwork}. */
	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(ProcessorSettingsPayload.TYPE, (payload, context) -> {
			if (SpeakerNetwork.allowVolume(context.player())) {
				receive(context.player(), payload.pos(), payload.output(), payload.value());
			}
		});
	}

	/**
	 * Applies an output a player sent, unless there is no such output, the block at {@code pos} is no processor or it is
	 * out of their reach.
	 *
	 * @param player the sender
	 * @param pos the processor
	 * @param output the output, from 0
	 * @param value its new settings
	 */
	public static void receive(ServerPlayer player, BlockPos pos, int output, ProcessorOutput value) {
		if (output < 0 || output >= ProcessorSettings.OUTPUTS) {
			return;
		}
		if (player.isWithinBlockInteractionRange(pos, REACH_BUFFER)
				&& player.level().isLoaded(pos)
				&& player.level().getBlockEntity(pos) instanceof ProcessorBlockEntity processor) {
			processor.apply(processor.settings().with(output, value));
		}
	}
}
