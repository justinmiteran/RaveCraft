package com.ravecraft.mod.client.audio.stream;

import com.ravecraft.mod.client.audio.render.AcousticRenderer;
import com.ravecraft.mod.client.audio.render.StreamHosts;
import com.ravecraft.mod.core.audio.stream.SessionRoster;
import com.ravecraft.mod.core.audio.stream.StreamPlayout;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;

/**
 * The streams this client is hearing, relayed or its own (loopback). A stream starts on its first chunk, with no
 * prior notice, so players walking into range just start hearing; one that went quiet is dropped and starts again
 * if chunks come back. Lives as long as the connection. Client thread
 * only.
 */
public final class ReceivedStreams {
	private static final long IDLE_TIMEOUT_MS = 5_000;
	private static final int REMEMBERED_ENDED = 64;
	private final SessionRoster<Stream> streams = new SessionRoster<>(REMEMBERED_ENDED);
	/** Ended streams still playing their buffered tail. */
	private final List<Stream> draining = new ArrayList<>();
	private final StreamHosts hosts;
	private final AcousticRenderer renderer;

	/**
	 * The streams of a connection whose speakers are in {@code hosts}.
	 *
	 * @param hosts where the connection's speakers are
	 * @param renderer what plays the streams
	 */
	public ReceivedStreams(StreamHosts hosts, AcousticRenderer renderer) {
		this.hosts = hosts;
		this.renderer = renderer;
	}

	/**
	 * A chunk of session {@code sessionId}, played by speaker {@code speakerId} (placed from its host).
	 *
	 * @param sessionId the session
	 * @param speakerId the speaker
	 * @param seq the chunk's sequence number
	 * @param channels the channels of its frames
	 * @param frames the chunk's encoded frames
	 */
	public void offer(int sessionId, UUID speakerId, int seq, int channels, List<byte[]> frames) {
		long now = Util.getMillis();
		streams.admit(sessionId, () -> new Stream(speakerId, new StreamPlayout(now))).ifPresent(stream -> {
			stream.playout.offer(seq, channels, frames, now);
			renderer.attach(sessionId, stream.speakerId, hosts, stream.playout, stream::alive);
		});
	}

	/**
	 * A chunk this player sent to session {@code sessionId}: heard here too while the speaker's host is here.
	 *
	 * @param sessionId the session
	 * @param speakerId the speaker
	 * @param seq the chunk's sequence number
	 * @param channels the channels of its frames
	 * @param frames the chunk's encoded frames
	 */
	public void echo(int sessionId, UUID speakerId, int seq, int channels, List<byte[]> frames) {
		if (hosts.position(speakerId, Minecraft.getInstance().level) != null) {
			offer(sessionId, speakerId, seq, channels, frames);
		}
	}

	/**
	 * Ends a session: after its buffered tail when {@code drain}, at once otherwise.
	 *
	 * @param sessionId the session to end
	 * @param drain true to play the buffered audio first
	 */
	public void end(int sessionId, boolean drain) {
		streams.end(sessionId).ifPresent(stream -> {
			if (drain) {
				stream.playout.finish();
				draining.add(stream);
			} else {
				stream.stopped = true;
			}
		});
	}

	/** Stops every stream, playing or draining, and detaches them from the renderer. */
	public void endAll() {
		streams.clear().forEach(stream -> stream.stopped = true);
		draining.forEach(stream -> stream.stopped = true);
		draining.clear();
		renderer.detachAll();
	}

	/** Drops streams that went silent (owner vanished without notice, or this player walked away). */
	public void tick() {
		long now = Util.getMillis();
		streams.expireIf(stream -> stream.playout.idleFor(IDLE_TIMEOUT_MS, now)).forEach(stream -> stream.stopped = true);
		draining.removeIf(stream -> !stream.alive());
	}

	/** A received session: the speaker that plays it and its playout. */
	private static final class Stream {
		final UUID speakerId;
		final StreamPlayout playout;
		volatile boolean stopped;

		Stream(UUID speakerId, StreamPlayout playout) {
			this.speakerId = speakerId;
			this.playout = playout;
		}

		/** Read by the audio thread: false once stopped or fully played out. */
		boolean alive() {
			return !stopped && !playout.isDrained();
		}
	}
}
