package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.client.options.RaveCraftOptions;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.audio.stream.StreamPlayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The speakers' audio output: a pool of OpenAL streaming sources owned by RaveCraft, driven by its own thread. Each
 * stream gets a gain from the propagation model; the loudest ones get a source, the others stay virtual (consumed
 * in real time, silently) so they come back at the right position. Follows the vanilla sound engine's lifecycle:
 * sources are deleted before its OpenAL context goes away and recreated when it starts again.
 */
public final class AcousticRenderer {
	private final SpeakerRadiation radiation;
	private final TableSettings tables;
	private final Headphones headphones;
	private volatile AcousticSettings settings = AcousticSettings.DEFAULT;
	private final Map<Integer, RenderSession> sessions = new ConcurrentHashMap<>();

	/** Published by the client and render threads, read by the audio thread. */
	private final ListenerState listening = new ListenerState();

	private volatile @Nullable AudioWorker worker;

	/** Published by the audio thread for the debug screen. */
	private final AudioThreadStats stats = new AudioThreadStats();

	/**
	 * A renderer whose audio thread reads {@code radiation}.
	 *
	 * @param radiation how each kind of speaker radiates
	 * @param tables the settings and the meters of the mixer tables the streams cross
	 * @param pfl the voies the player listens to in the headphones
	 */
	AcousticRenderer(SpeakerRadiation radiation, TableSettings tables, PflSelection pfl) {
		this.radiation = radiation;
		this.tables = tables;
		this.headphones = new Headphones(pfl);
	}

	/**
	 * The acoustic settings in force. Any thread.
	 *
	 * @return the settings last published
	 */
	public AcousticSettings settings() {
		return settings;
	}

	/**
	 * Client thread, each tick before the schedulers: publishes the settings of the current connection.
	 *
	 * @param current the settings in force, the defaults out of a game
	 */
	public void settings(AcousticSettings current) {
		settings = current;
	}

	/**
	 * Client thread: starts rendering a stream. A no-op when this playout is already attached; a session that
	 * restarts with a new playout replaces the old one.
	 *
	 * @param sessionId the stream's session
	 * @param speakerId the speaker
	 * @param hosts where the speakers of the stream's connection are
	 * @param playout the decoded audio to play
	 * @param alive false once the stream must stop
	 */
	public void attach(int sessionId, UUID speakerId, StreamHosts hosts, StreamPlayout playout,
			BooleanSupplier alive) {
		sessions.compute(sessionId, (id, old) -> {
			if (old != null && old.playout == playout) {
				return old;
			}
			RenderSession session = new RenderSession(id, speakerId, hosts, playout, alive);
			session.refresh(Minecraft.getInstance().level, settings);
			return session;
		});
	}

	/**
	 * Stops rendering session {@code sessionId}.
	 *
	 * @param sessionId the session to stop
	 */
	public void detach(int sessionId) {
		sessions.remove(sessionId);
	}

	/** Stops rendering every session. */
	public void detachAll() {
		sessions.clear();
	}

	// --- vanilla sound engine hooks (SoundEngineMixin) ---

	/** Render thread, after the OpenAL context is up. */
	public synchronized void onEngineStarted() {
		if (worker == null) {
			worker = new AudioWorker(this, radiation);
			worker.start();
		}
	}

	/** Render thread, before the OpenAL context is destroyed: waits until every source is deleted. */
	public synchronized void onEngineStopping() {
		if (worker != null) {
			worker.shutDown();
			worker = null;
		}
	}

	/** The game paused: the sources pause too. */
	public void onPause() {
		listening.paused(true);
	}

	/** The game resumed: the sources play again. */
	public void onResume() {
		listening.paused(false);
	}

	/**
	 * The listener is now at {@code camera}.
	 *
	 * @param camera the camera position
	 */
	public void onListenerMoved(Vec3 camera) {
		listening.listener(camera);
	}

	/** The attached sessions (client thread). */
	Iterable<RenderSession> sessions() {
		return sessions.values();
	}

	/** The outputs of every attached session, for the schedulers (client thread). */
	List<RenderOutput> outputs() {
		List<RenderOutput> outputs = new ArrayList<>();
		for (RenderSession session : sessions.values()) {
			outputs.addAll(session.outputs());
		}
		return outputs;
	}

	/**
	 * Client thread: the gain each attached session is heard at, its loudest output's, by session id (0: silent or
	 * not traced yet).
	 *
	 * @return the heard gain of each session
	 */
	public Map<Integer, Double> heard() {
		Map<Integer, Double> gains = new HashMap<>();
		for (RenderSession session : sessions.values()) {
			double loudest = 0;
			for (RenderOutput output : session.outputs()) {
				loudest = Math.max(loudest, output.heardGain * output.share);
			}
			gains.put(session.sessionId, loudest);
		}
		return gains;
	}

	/** What the client and render threads publish about the listener and the mix. */
	ListenerState listening() {
		return listening;
	}

	/** Whether the audio thread runs, and what it found and measured (debug screen). */
	boolean audioRunning() {
		return worker != null;
	}

	/** What the audio thread found and measured. */
	AudioThreadStats stats() {
		return stats;
	}

	/** The headphones of the attached sessions. */
	Headphones headphones() {
		return headphones;
	}

	/** The attached sessions by id, for the audio thread. */
	Map<Integer, RenderSession> attached() {
		return sessions;
	}

	/** The settings and the meters of the mixer tables the streams cross. */
	TableSettings tables() {
		return tables;
	}

	/** Client thread: the sessions and their headphones read the settings of the mixer tables their paths cross. */
	private void readMixers(ClientLevel level) {
		tables.read(level, sessions.values());
		sessions.values().forEach(session -> headphones.read(session, level));
	}

	/**
	 * Client thread, every tick: speaker states and the player's volume settings.
	 *
	 * @param minecraft the client
	 */
	public void clientTick(Minecraft minecraft) {
		// Also done by the audio thread, which may never run (no sound device): ended sessions must not pile up.
		sessions.values().removeIf(session -> !session.alive.getAsBoolean());
		if (worker == null) {
			headphones.closeDetached(sessions);
		}
		for (RenderSession session : sessions.values()) {
			session.refresh(minecraft.level, settings);
		}
		if (minecraft.level != null) {
			readMixers(minecraft.level);
		}
		listening.options((float) (minecraft.options.getFinalSoundSourceVolume(SoundSource.RECORDS)
				* RaveCraftOptions.volume().get()), RaveCraftOptions.maxSources().get(),
				RaveCraftOptions.acousticEffects().get());
	}
}
