package com.ravecraft.mod.network;

import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.network.payload.AmplifierSettingsPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Server side of the amplifier screen: applies the settings a player sends, if the player can reach the amp. */
public final class AmplifierNetwork {
	/** How far past their reach a player may still set an amplifier, in blocks: the screen stays open as they move. */
	private static final double REACH_BUFFER = 1.0;

	private AmplifierNetwork() {
	}

	/** Registers the handler of {@link AmplifierSettingsPayload}, on the slider budget of {@link SpeakerNetwork}. */
	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(AmplifierSettingsPayload.TYPE, (payload, context) -> {
			if (SpeakerNetwork.allowVolume(context.player())) {
				receive(context.player(), payload.pos(), payload.settings());
			}
		});
	}

	/**
	 * Applies settings a player sent, unless the block at {@code pos} is no amplifier or is out of their reach.
	 *
	 * @param player the sender
	 * @param pos the amplifier
	 * @param settings the new settings
	 */
	public static void receive(ServerPlayer player, BlockPos pos, AmpSettings settings) {
		if (player.isWithinBlockInteractionRange(pos, REACH_BUFFER)
				&& player.level().isLoaded(pos)
				&& player.level().getBlockEntity(pos) instanceof AmplifierBlockEntity amp) {
			amp.apply(settings);
		}
	}
}
