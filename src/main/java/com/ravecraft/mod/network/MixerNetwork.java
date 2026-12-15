package com.ravecraft.mod.network;

import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.network.payload.MixerSettingsPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Server side of the mixer screen: applies the settings a player sends, if the player can reach the block. */
public final class MixerNetwork {
	/** How far past their reach a player may still set a mixer, in blocks: the screen stays open as they move. */
	private static final double REACH_BUFFER = 1.0;

	private MixerNetwork() {
	}

	/** Registers the handler of {@link MixerSettingsPayload}, on the slider budget of {@link SpeakerNetwork}. */
	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(MixerSettingsPayload.TYPE, (payload, context) -> {
			if (SpeakerNetwork.allowVolume(context.player())) {
				receive(context.player(), payload.pos(), payload.settings());
			}
		});
	}

	/**
	 * Applies settings a player sent, unless the block at {@code pos} is no mixer or is out of their reach.
	 *
	 * @param player the sender
	 * @param pos the mixer block
	 * @param settings the new settings
	 */
	public static void receive(ServerPlayer player, BlockPos pos, MixerSettings settings) {
		if (player.isWithinBlockInteractionRange(pos, REACH_BUFFER)
				&& player.level().isLoaded(pos)
				&& player.level().getBlockEntity(pos) instanceof MixerBlockEntity mixer) {
			mixer.apply(settings);
		}
	}
}
