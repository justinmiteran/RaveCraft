package com.ravecraft.mod.network;

import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.network.payload.MixerScenePayload;
import com.ravecraft.mod.network.payload.MixerSettingsPayload;
import com.ravecraft.mod.world.cable.MixerScenes;
import com.ravecraft.mod.world.cable.TableReader;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Server side of the mixer screen: applies the settings and the scenes a player asks for, if the player can reach the block's table. */
public final class MixerNetwork {
	/** How far past their reach a player may still set a mixer, in blocks: the screen stays open as they move. */
	private static final double REACH_BUFFER = 1.0;

	private MixerNetwork() {
	}

	/** Registers the handlers: the settings are on the slider budget of {@link SpeakerNetwork}, the scenes on the command one. */
	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(MixerSettingsPayload.TYPE, (payload, context) -> {
			if (SpeakerNetwork.allowVolume(context.player())) {
				receive(context.player(), payload.pos(), payload.settings());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(MixerScenePayload.TYPE, (payload, context) -> {
			if (SpeakerNetwork.allowCommand(context.player())) {
				receiveScene(context.player(), payload);
			}
		});
	}

	/**
	 * Applies settings a player sent, unless the block at {@code pos} is no mixer or no block of its table is in their
	 * reach: one screen sets the whole table, up to eight blocks wide.
	 *
	 * @param player the sender
	 * @param pos the mixer block
	 * @param settings the new settings
	 */
	public static void receive(ServerPlayer player, BlockPos pos, MixerSettings settings) {
		if (reaches(player, pos) && player.level().getBlockEntity(pos) instanceof MixerBlockEntity mixer) {
			mixer.apply(settings);
		}
	}

	/**
	 * Saves, calls back or names a scene for a player, on the same condition as {@link #receive}.
	 *
	 * @param player the sender
	 * @param request what they asked
	 */
	public static void receiveScene(ServerPlayer player, MixerScenePayload request) {
		if (!reaches(player, request.pos())) {
			return;
		}
		switch (request.action()) {
			case RENAME -> MixerScenes.rename(player.level(), request.pos(), request.memory(), request.name());
			case SAVE -> MixerScenes.save(player.level(), request.pos(), request.memory());
			case RECALL -> MixerScenes.recall(player.level(), request.pos(), request.memory());
		}
	}

	/** Whether a block of the mixer table at {@code pos} is in the player's reach. */
	private static boolean reaches(ServerPlayer player, BlockPos pos) {
		return player.level().isLoaded(pos) && TableReader.tableBlocks(player.level(), pos).stream()
				.anyMatch(block -> player.isWithinBlockInteractionRange(block, REACH_BUFFER));
	}
}
