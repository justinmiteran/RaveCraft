package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.client.audio.occlusion.WorldAcousticGrid;
import com.ravecraft.mod.client.debug.SoundViewEntries;
import com.ravecraft.mod.client.options.OcclusionQuality;
import com.ravecraft.mod.client.options.RaveCraftOptions;
import com.ravecraft.mod.core.acoustics.RetryCooldown;
import com.ravecraft.mod.core.acoustics.occlusion.TraceBudget;
import com.ravecraft.mod.core.acoustics.reverb.Echo;
import com.ravecraft.mod.core.acoustics.reverb.EchoSettings;
import com.ravecraft.mod.core.acoustics.reverb.ReverbParams;
import com.ravecraft.mod.core.acoustics.reverb.ReverbPublication;
import com.ravecraft.mod.core.acoustics.reverb.ReverbSettings;
import com.ravecraft.mod.core.acoustics.reverb.SendRoute;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Measures the listener's space and the spaces of the two loudest speakers outside it with room probes, under a
 * voxel budget per tick of its own (the player's occlusion quality), and publishes the reverb targets, the echo, the
 * head's chorus and each stream's reverb slot to the audio thread. A probe in progress keeps the last published
 * value of its slot until it ends. Runs after {@link OcclusionScheduler}, whose grid and occlusion it reads. Client
 * thread only.
 */
public final class ReverbScheduler {
	/** Logs an unexpected failure of the whole tick at most once a minute. */
	private static final long TICK_FAILURE_LOG_MS = 60_000;

	/** Voxels the last tick's probes used, and the budget they had (debug screen). */
	private int lastVoxels;
	private int lastBudget;

	private final Acoustics acoustics;
	private final RetryCooldown tickFailureLog = new RetryCooldown(TICK_FAILURE_LOG_MS);
	private long tick;

	/** The grid the probes were built on, and the settings their results were measured with. */
	private @Nullable WorldAcousticGrid probedGrid;
	private @Nullable ReverbSettings measured;
	private int measuredRays;
	/** Whether the sound view's rooms layer was on last tick. */
	private boolean roomsShown;

	private final ListenerSpace listener;
	private final SpeakerSpaces speakers;
	private final ReverbPublication published = new ReverbPublication();

	/**
	 * A scheduler for the streams of {@code acoustics}.
	 *
	 * @param acoustics the engine: the streams to measure, the occlusion grid, where the reverb and rooms go
	 */
	ReverbScheduler(Acoustics acoustics) {
		this.acoustics = acoustics;
		this.listener = new ListenerSpace(acoustics);
		this.speakers = new SpeakerSpaces(acoustics);
	}

	/**
	 * Client tick, after the occlusion's: measures the spaces due. Never throws, since an exception out of a client
	 * tick would crash the client.
	 *
	 * @param level the client's level, or null
	 */
	public void tick(@Nullable ClientLevel level) {
		try {
			measureTick(level);
		} catch (RuntimeException e) {
			// A probe that failed half-way starts again from scratch at its next turn; the published values stay.
			listener.stop();
			speakers.stop();
			long now = System.currentTimeMillis();
			if (tickFailureLog.canTry(now)) {
				tickFailureLog.failed(now);
				RaveCraft.LOGGER.error("Reverb tick failed; the spaces keep their last measure", e);
			}
		}
	}

	/** Measures the spaces due this tick, within the tick's budget. */
	private void measureTick(@Nullable ClientLevel level) {
		tick++;
		AcousticSettings settings = acoustics.renderer().settings();
		ReverbSettings reverb = settings.reverb();
		WorldAcousticGrid grid = acoustics.occlusion().grid();
		boolean showRooms = level != null && SoundViewEntries.mode().rooms();
		toggleRooms(showRooms);
		if (!active(level, grid, reverb)) {
			silence();
			return;
		}
		OcclusionQuality quality = RaveCraftOptions.occlusionQuality().get();
		int rays = quality.reverbRays();
		reprobeIfChanged(grid, reverb, rays);
		lastBudget = quality.reverbVoxelsPerTick();
		Pass pass = new Pass(tick, reverb, new TraceBudget(lastBudget), rays, reverb.rayLength(), showRooms);
		Vec3 ear = acoustics.renderer().listening().listener();
		// The listener's space: a fluid around the head replaces the measure and silences the echo.
		ReverbParams targetL = listener.measure(grid, ear, pass);
		speakers.assign(settings, ear, pass);
		speakers.run(pass);
		lastVoxels = pass.budget().used();
		publish(targetL, speakers.params(0), speakers.params(1), listener.echo(), reverb.echo());
	}

	/** Follows the sound view's rooms layer: cleared when off, every space measured at once when it turns on. */
	private void toggleRooms(boolean showRooms) {
		if (!showRooms) {
			acoustics.snapshots().clearRooms();
		} else if (!roomsShown) {
			// The layer just turned on: measure every space now rather than when each is next due (up to 5 s).
			listener.forceNext();
			speakers.forceNext(tick);
		}
		roomsShown = showRooms;
	}

	/** Whether there is anything to measure: a world, its grid, and reverb on. */
	private boolean active(@Nullable ClientLevel level, @Nullable WorldAcousticGrid grid, ReverbSettings reverb) {
		if (level == null || grid == null || grid.level() != level) {
			return false;
		}
		return reverb.enabled() && RaveCraftOptions.acousticEffects().get();
	}

	/**
	 * A new world, new settings or a new quality: every space is measured again, keeping its old value until then.
	 */
	private void reprobeIfChanged(WorldAcousticGrid grid, ReverbSettings reverb, int rays) {
		if (grid == probedGrid && reverb == measured && rays == measuredRays) {
			return;
		}
		probedGrid = grid;
		measured = reverb;
		measuredRays = rays;
		listener.reprobe(grid);
		speakers.reprobe(grid);
	}

	/** Voxels the last tick's probes used (debug screen). */
	int lastVoxels() {
		return lastVoxels;
	}

	/** The voxel budget of the last tick (debug screen). */
	int lastBudget() {
		return lastBudget;
	}

	/** Room probes still running: the listener's and the speaker slots' (debug screen). */
	int probesRunning() {
		return (listener.running() ? 1 : 0) + speakers.running();
	}

	/**
	 * The debug screen lines for the listener's space. Client thread only.
	 *
	 * @return the lines about the listener's space
	 */
	public List<String> debugLines() {
		return listener.debugLines(probedGrid != null);
	}

	/** No world, no grid or reverb off: every space silent, no echo, no chorus, every stream on the listener slot. */
	private void silence() {
		lastVoxels = 0;
		acoustics.snapshots().clearRooms();
		probedGrid = null;
		measured = null;
		listener.silence();
		speakers.silence();
		acoustics.renderer().listening().headChorus(null);
		for (RenderOutput stream : acoustics.renderer().outputs()) {
			stream.reverbSlot = SendRoute.LISTENER;
		}
		publish(ReverbParams.SILENT, ReverbParams.SILENT, ReverbParams.SILENT, Echo.NONE, published.echoSettings());
	}

	/** Hands the targets to the audio thread, as one snapshot, only when one of them changed. */
	private void publish(ReverbParams l, ReverbParams s1, ReverbParams s2, Echo echo, EchoSettings echoSettings) {
		if (published.changed(l, s1, s2, echo, echoSettings)) {
			acoustics.renderer().listening().reverbTargets(l, s1, s2, echo, echoSettings);
		}
	}
}
