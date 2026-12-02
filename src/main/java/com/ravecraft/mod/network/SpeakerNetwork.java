package com.ravecraft.mod.network;

import com.ravecraft.mod.network.payload.QueueAddPayload;
import com.ravecraft.mod.network.payload.SpeakerCommandPayload;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import com.ravecraft.mod.network.payload.SpeakerWatchPayload;
import com.ravecraft.mod.network.payload.StreamResultPayload;
import com.ravecraft.mod.network.payload.StreamStartedPayload;
import com.ravecraft.mod.world.audio.SpeakerCommands;
import com.ravecraft.mod.world.audio.SpeakerPlayback;
import com.ravecraft.mod.world.audio.SpeakerWatchers;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Server side of the shared queues: receives the speaker screen's packets, rate-limited per player. */
public final class SpeakerNetwork {
	/** At most this many {@link QueueAddPayload} per second and per player; extra ones are dropped. */
	static final long ADDS_PER_SECOND = 4;
	/**
	 * At most this many {@link SpeakerCommandPayload} per second and per player: each PLAY makes the entry's owner
	 * start a decoder, so a spammer must not be able to churn another player's PC.
	 */
	public static final long COMMANDS_PER_SECOND = 10;
	/** VOLUME commands have their own budget, so dragging the slider does not starve the other buttons. */
	public static final long VOLUMES_PER_SECOND = 8;
	/** At most this many {@link StreamStartedPayload} per second and per player. */
	static final long STARTS_PER_SECOND = 10;

	private SpeakerNetwork() {
	}

	/** Registers the server handlers of the speaker screen's requests and drops a player's budgets when they leave. */
	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(QueueAddPayload.TYPE, (payload, context) -> {
			if (allowAdd(context.player())) {
				SpeakerCommands.add(context.player(), payload.speakerId(), payload.entries());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(SpeakerCommandPayload.TYPE, (payload, context) -> {
			boolean allowed = payload.command() == Command.VOLUME ? allowVolume(context.player()) : allowCommand(context.player());
			if (allowed) {
				SpeakerCommands.command(context.player(), payload.speakerId(), payload.command(), payload.entryId().orElse(null), payload.value());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(StreamStartedPayload.TYPE, (payload, context) -> {
			if (allow(context.player(), PacketLimits.Budget.START)) {
				SpeakerPlayback.of(context.player().level().getServer()).onStreamStarted(context.player(), payload.sessionId(), payload.durationMs());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(SpeakerWatchPayload.TYPE, (payload, context) ->
				SpeakerWatchers.of(context.player().level().getServer()).watch(context.player(), payload.speakerId(), payload.open()));
		ServerPlayNetworking.registerGlobalReceiver(StreamResultPayload.TYPE, (payload, context) ->
				SpeakerPlayback.of(context.player().level().getServer()).onStreamResult(context.player(), payload.sessionId()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID id = handler.player.getUUID();
			PacketLimits.of(server).forget(id);
		});
	}

	/**
	 * Consumes one command token of {@code player}; false when over {@link #COMMANDS_PER_SECOND}.
	 *
	 * @param player the player
	 * @return true when the command is allowed
	 */
	public static boolean allowCommand(ServerPlayer player) {
		return allow(player, PacketLimits.Budget.COMMAND);
	}

	/**
	 * Consumes one VOLUME token of {@code player}; false when over {@link #VOLUMES_PER_SECOND}.
	 *
	 * @param player the player
	 * @return true when the change is allowed
	 */
	public static boolean allowVolume(ServerPlayer player) {
		return allow(player, PacketLimits.Budget.VOLUME);
	}

	private static boolean allowAdd(ServerPlayer player) {
		return allow(player, PacketLimits.Budget.ADD);
	}

	private static boolean allow(ServerPlayer player, PacketLimits.Budget budget) {
		return PacketLimits.of(player.level().getServer()).allow(budget, player.getUUID(), 1);
	}
}
