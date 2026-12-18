package com.ravecraft.mod.network;

import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.stream.TokenBucket;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/** The rate limits of the packets players send, one token bucket per player and per budget, on one server. */
public final class PacketLimits {
	private final Map<Budget, Map<UUID, TokenBucket>> buckets = new EnumMap<>(Budget.class);

	/** What a player may spend, per second, on one kind of packet. */
	enum Budget {
		ADD(SpeakerNetwork.ADDS_PER_SECOND, SpeakerNetwork.ADDS_PER_SECOND),
		COMMAND(SpeakerNetwork.COMMANDS_PER_SECOND, SpeakerNetwork.COMMANDS_PER_SECOND),
		VOLUME(SpeakerNetwork.VOLUMES_PER_SECOND, SpeakerNetwork.VOLUMES_PER_SECOND),
		START(SpeakerNetwork.STARTS_PER_SECOND, SpeakerNetwork.STARTS_PER_SECOND),
		WATCH(SpeakerNetwork.WATCHES_PER_SECOND, SpeakerNetwork.WATCHES_PER_SECOND),
		SOCKETS(SocketsNetwork.REQUESTS_PER_SECOND, SocketsNetwork.REQUESTS_PER_SECOND),
		AUDIO_BYTES(StreamFormat.RATE_BYTES_PER_SECOND, StreamFormat.RATE_BURST_BYTES);

		private final long perSecond;
		private final long burst;

		Budget(long perSecond, long burst) {
			this.perSecond = perSecond;
			this.burst = burst;
		}
	}

	/** Builds empty budgets: every player starts with full buckets. */
	public PacketLimits() {
		for (Budget budget : Budget.values()) {
			buckets.put(budget, new HashMap<>());
		}
	}

	/**
	 * The packet limits of {@code server}.
	 *
	 * @param server the server
	 * @return its limits
	 */
	public static PacketLimits of(MinecraftServer server) {
		return ((NetworkServer) server).ravecraft$limits();
	}

	/** Spends {@code cost} of {@code player}'s {@code budget}; false, and nothing spent, when it is over. */
	boolean allow(Budget budget, UUID player, long cost) {
		long now = System.nanoTime();
		return buckets.get(budget).computeIfAbsent(player, id -> new TokenBucket(budget.perSecond, budget.burst, now))
				.tryConsume(cost, now);
	}

	/** Forgets the budgets of a player who left. */
	void forget(UUID player) {
		buckets.values().forEach(byPlayer -> byPlayer.remove(player));
	}
}
