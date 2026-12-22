package com.ravecraft.mod.network;

import com.ravecraft.mod.core.dsp.Decibels;
import com.ravecraft.mod.core.acoustics.radiation.Propagation;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.audio.stream.SessionTable.Session;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.core.speaker.SpeakerSettings;
import com.ravecraft.mod.network.payload.AcousticSettingsPayload;
import com.ravecraft.mod.network.payload.AudioChunkPayload;
import com.ravecraft.mod.network.payload.RelayedChunkPayload;
import com.ravecraft.mod.network.payload.StreamClosePayload;
import com.ravecraft.mod.world.ServerParts;
import com.ravecraft.mod.world.audio.NowPlaying;
import com.ravecraft.mod.world.audio.SpeakerHandle;
import com.ravecraft.mod.world.audio.SpeakerHostNotices;
import com.ravecraft.mod.world.audio.SpeakerHosts;
import com.ravecraft.mod.world.audio.SpeakerOutput;
import com.ravecraft.mod.world.audio.SpeakerPlayback;
import com.ravecraft.mod.world.audio.StreamOutputNotices;
import com.ravecraft.mod.world.audio.StreamSessions;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Server side of the audio relay: checks each chunk and forwards each chunk from the session
 * owner to the players near the speaker. Listeners come from vanilla tracking of the speaker's host, which is
 * maintained on events, so nothing is scanned per tick.
 */
public final class AudioRelay {
	private AudioRelay() {
	}

	/** Registers the audio and stream-close receivers, the acoustic settings sent on join and the cleanup of the rate limits. */
	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(StreamClosePayload.TYPE, (payload, context) -> {
			if (SpeakerNetwork.allowStreamReport(context.player())) {
				SpeakerPlayback.of(context.player().level().getServer()).onStreamClose(context.player(), payload.sessionId(), payload.finished());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(AudioChunkPayload.TYPE,
				(payload, context) -> relay(context.player(), payload));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				Net.send(handler.player, new AcousticSettingsPayload(ServerParts.of(server).acoustics().get())));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				PacketLimits.of(server).forget(handler.player.getUUID()));
	}

	/** Forwards a well-formed chunk from its session's owner, within the sender's rate limit. */
	private static void relay(ServerPlayer sender, AudioChunkPayload chunk) {
		Optional<Session<UUID>> found = StreamSessions.of(sender.level().getServer()).table().byId(chunk.sessionId());
		if (!chunk.isWellFormed() || found.isEmpty() || !found.get().owner().equals(sender.getUUID())) {
			return;
		}
		if (!PacketLimits.of(sender.level().getServer()).allow(PacketLimits.Budget.AUDIO_BYTES, sender.getUUID(),
				chunk.cost())) {
			return;
		}
		Session<UUID> session = found.get();
		SpeakerPlayback.of(sender.level().getServer()).onChunk(chunk.sessionId());
		Optional<SpeakerHandle> host = SpeakerHosts.of(sender.level().getServer()).handle(session.key());
		// A speaker whose host is lost (in its grace) plays nowhere: its chunks are dropped.
		if (host.isEmpty()) {
			return;
		}
		SpeakerHandle speaker = host.get();
		RelayedChunkPayload relayed = new RelayedChunkPayload(chunk.sessionId(), speaker.id(), chunk.seq(), chunk.channels(), chunk.frames());
		for (ServerPlayer listener : listeners(speaker, session.owner())) {
			// Where it plays and what, before the first chunk: a listener walking into range mid-track learns both.
			SpeakerHostNotices.of(sender.level().getServer()).tellHost(listener, chunk.sessionId());
			StreamOutputNotices.of(sender.level().getServer()).tellOutputs(listener, chunk.sessionId());
			NowPlaying.of(sender.level().getServer()).tell(listener, chunk.sessionId());
			Net.send(listener, relayed);
		}
	}

	/**
	 * How far {@code speaker} is relayed: its kind's profile range at its current volume, plus a margin. 0 when it is
	 * unpowered.
	 *
	 * @param speaker the speaker
	 * @return the radius, in blocks
	 */
	public static double relayRadius(SpeakerHandle speaker) {
		return speaker.kind().map(kind -> relayRadius(speaker, kind)).orElse(0.0);
	}

	/**
	 * How far an output of {@code kind} of {@code speaker} is relayed, at the volume of {@code speaker}: for a media
	 * player, its volume and power drive every speaker linked to it. 0 when it is unpowered.
	 *
	 * @param speaker the speaker, or media player
	 * @param kind the kind of the output
	 * @return the radius, in blocks
	 */
	public static double relayRadius(SpeakerHandle speaker, SpeakerKind kind) {
		return relayRadius(speaker, kind, 1);
	}

	/**
	 * How far an output of {@code kind} in a group of {@code count} speakers is relayed, at the volume of
	 * {@code speaker}. 0 when it is unpowered.
	 *
	 * @param speaker the speaker, or media player
	 * @param kind the kind of the output
	 * @param count the number of speakers in the output's group
	 * @return the radius, in blocks
	 */
	public static double relayRadius(SpeakerHandle speaker, SpeakerKind kind, int count) {
		return relayRadius(speaker, kind, count, 0);
	}

	/**
	 * How far an output of {@code kind} in a group of {@code count} speakers, behind amplifiers of
	 * {@code gainDb}, is relayed at the volume of {@code speaker}. 0 when it is unpowered.
	 *
	 * @param speaker the speaker, or media player
	 * @param kind the kind of the output
	 * @param count the number of speakers in the output's group
	 * @param gainDb the gain of the amplifiers feeding the output, in decibels
	 * @return the radius, in blocks
	 */
	public static double relayRadius(SpeakerHandle speaker, SpeakerKind kind, int count, double gainDb) {
		if (!speaker.powered()) {
			return 0;
		}
		double volume = speaker.data().settings().volume() / (double) SpeakerSettings.MAX_VOLUME
				* Decibels.toAmplitude(gainDb);
		AcousticSettings settings = ServerParts.of(speaker.level().getServer()).acoustics().get();
		return Propagation.relayRadius(settings, settings.profile(kind), volume, count);
	}

	/**
	 * The players who hear {@code speaker}: those tracking one of its outputs and within its relay radius, owner
	 * excluded.
	 *
	 * @param speaker the speaker, or media player
	 * @param owner the player streaming
	 * @return the players to relay to
	 */
	public static Set<ServerPlayer> listeners(SpeakerHandle speaker, UUID owner) {
		Set<ServerPlayer> listeners = new LinkedHashSet<>();
		List<SpeakerOutput> outputs = speaker.outputs();
		List<Integer> sizes = speaker.groupSizes();
		for (int i = 0; i < outputs.size(); i++) {
			SpeakerOutput output = outputs.get(i);
			int count = i < sizes.size() ? sizes.get(i) : 1;
			listeners.addAll(listeners(speaker.level(), output.position(), owner, speaker.trackers(output),
					relayRadius(speaker, output.kind(), count, output.gainDb())));
		}
		return listeners;
	}

	/**
	 * The candidates in {@code level} within {@code radius} of {@code centre} (the speaker), owner excluded.
	 *
	 * @param level the level
	 * @param centre where the sound comes from
	 * @param owner the player streaming
	 * @param candidates the players to filter
	 * @param radius the relay radius, in blocks
	 * @return the players to relay to
	 */
	public static List<ServerPlayer> listeners(ServerLevel level, Vec3 centre, UUID owner, Collection<ServerPlayer> candidates,
			double radius) {
		if (radius <= 0) {
			return List.of();
		}
		double rangeSq = radius * radius;
		List<ServerPlayer> listeners = new ArrayList<>();
		for (ServerPlayer player : candidates) {
			if (player.level() == level && !player.getUUID().equals(owner)
					&& player.position().distanceToSqr(centre) <= rangeSq) {
				listeners.add(player);
			}
		}
		return listeners;
	}
}
