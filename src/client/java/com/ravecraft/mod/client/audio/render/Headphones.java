package com.ravecraft.mod.client.audio.render;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jspecify.annotations.Nullable;

/** The headphones of every attached session: what the player listens to (PFL), in step with each session. */
final class Headphones {
	private final PflSelection pfl;
	/** By session, compared by identity: a session replaced under the same id gets new headphones. */
	private final Map<RenderSession, HeadphoneFeed> feeds = new ConcurrentHashMap<>();

	/** Headphones playing the voies of {@code pfl}. */
	Headphones(PflSelection pfl) {
		this.pfl = pfl;
	}

	/** Client thread, each tick: the headphones of {@code session} read its paths and the tables they cross. */
	void read(RenderSession session, ClientLevel level) {
		feeds.computeIfAbsent(session, s -> new HeadphoneFeed()).read(level, session.outputs(), pfl.voies());
	}

	/** Audio thread: plays the headphones of {@code session} in step with {@code reference}, or stops them. */
	void render(RenderSession session, @Nullable RenderOutput reference, StepMix mix) {
		HeadphoneFeed feed = feeds.get(session);
		if (feed != null) {
			feed.render(session.ring, reference, mix);
		}
	}

	/**
	 * The headphones of the sessions no longer attached stop and go. Audio thread, or the client thread while no
	 * audio thread runs (no source then exists).
	 */
	void closeDetached(Map<Integer, RenderSession> attached) {
		feeds.entrySet().removeIf(entry -> {
			boolean gone = attached.get(entry.getKey().sessionId) != entry.getKey();
			if (gone) {
				entry.getValue().close();
			}
			return gone;
		});
	}

	/** Audio thread: pauses or resumes every headphones with the game. */
	void pause(boolean paused) {
		feeds.values().forEach(feed -> feed.pause(paused));
	}

	/** Audio thread, as it stops: deletes every source. */
	void closeAll() {
		feeds.values().forEach(HeadphoneFeed::close);
	}
}
