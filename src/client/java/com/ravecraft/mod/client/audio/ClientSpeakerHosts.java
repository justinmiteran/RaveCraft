package com.ravecraft.mod.client.audio;

import com.ravecraft.mod.client.audio.render.ClientStreamOutputs;
import com.ravecraft.mod.client.audio.render.StreamHosts;
import com.ravecraft.mod.core.speaker.CarryPlace;
import com.ravecraft.mod.network.payload.SpeakerHostPayload;
import com.ravecraft.mod.network.payload.StreamOutputsPayload;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Where each speaker heard by this client plays from, as the server last said ({@link SpeakerHostPayload}): a block,
 * or an entity whose position is read live; and the outputs of each media player. Lives as long as the connection.
 * Client thread only.
 */
public final class ClientSpeakerHosts implements StreamHosts {
	/** Hosts kept at most; the oldest told is forgotten first (a speaker still playing is told again on change). */
	private static final int MAX_HOSTS = 256;
	/** Height of the chest of a player carrying a speaker in its inventory or on its back, as a fraction of its height. */
	private static final double CHEST_HEIGHT = 0.6;
	private final Map<UUID, SpeakerHostPayload> hosts = new LinkedHashMap<>();
	private final ClientStreamOutputs streamOutputs;

	/**
	 * Hosts of a connection whose media players sound from {@code streamOutputs}.
	 *
	 * @param streamOutputs the outputs of the connection's media players
	 */
	public ClientSpeakerHosts(ClientStreamOutputs streamOutputs) {
		this.streamOutputs = streamOutputs;
	}

	/**
	 * Records where speaker {@code host.speakerId()} is, dropping the oldest notice beyond the cap.
	 *
	 * @param host the notice
	 */
	public void put(SpeakerHostPayload host) {
		hosts.remove(host.speakerId());
		hosts.put(host.speakerId(), host);
		if (hosts.size() > MAX_HOSTS) {
			Iterator<UUID> oldest = hosts.keySet().iterator();
			oldest.next();
			oldest.remove();
		}
	}

	/**
	 * The last notice received for speaker {@code speakerId}, if any.
	 *
	 * @param speakerId the speaker
	 * @return the notice, or empty
	 */
	@Override
	public Optional<SpeakerHostPayload> host(UUID speakerId) {
		return Optional.ofNullable(hosts.get(speakerId));
	}

	/**
	 * Where speaker {@code speakerId} sounds from in {@code level}: its block centre, its carrier's eyes (in hand) or
	 * chest, or its item entity. Null when unknown, in another dimension, or its entity is not loaded here.
	 *
	 * @param speakerId the speaker
	 * @param level the client level, or null
	 * @return the position, or null
	 */
	@Override
	public @Nullable Vec3 position(UUID speakerId, @Nullable Level level) {
		SpeakerHostPayload host = hosts.get(speakerId);
		if (host == null || level == null || !level.dimension().equals(host.dimension())) {
			return null;
		}
		if (host.block().isPresent()) {
			return Vec3.atCenterOf(host.block().get());
		}
		return entityPosition(host, level.getEntity(host.entityId()));
	}

	/** Where a speaker held by {@code entity} sounds from: a carrier's eyes or chest, an item entity itself. */
	private static @Nullable Vec3 entityPosition(SpeakerHostPayload host, @Nullable Entity entity) {
		if (entity instanceof Player player) {
			return host.place().orElse(null) == CarryPlace.HAND
					? player.getEyePosition()
					: new Vec3(player.getX(), player.getY() + player.getBbHeight() * CHEST_HEIGHT, player.getZ());
		}
		return entity == null ? null : entity.position();
	}

	@Override
	public Optional<StreamOutputsPayload> outputs(UUID speakerId) {
		return streamOutputs.get(speakerId);
	}
}
