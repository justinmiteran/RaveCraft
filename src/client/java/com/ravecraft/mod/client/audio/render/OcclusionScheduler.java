package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.client.audio.occlusion.WorldAcousticGrid;
import com.ravecraft.mod.client.debug.SoundViewEntries;
import com.ravecraft.mod.client.options.RaveCraftOptions;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.acoustics.radiation.Propagation;
import com.ravecraft.mod.core.acoustics.occlusion.AudibleRoster;
import com.ravecraft.mod.core.acoustics.occlusion.ListenerPerception;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionPass;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionRota;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionSettings;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionTracer;
import com.ravecraft.mod.core.acoustics.occlusion.PathCapture;
import com.ravecraft.mod.core.acoustics.occlusion.TraceBudget;
import com.ravecraft.mod.core.audio.stream.OutputKey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Traces the occlusion of the audible speakers on the client thread, under a voxel budget per tick (the player's
 * occlusion quality), and publishes it into each stream for the audio thread. Each stream is traced every
 * {@value OcclusionRota#PERIOD} ticks, a new one at once. Lives next to {@link AcousticRenderer} so that the
 * streams stay package-private. Client thread only, except the tag reload flag.
 */
public final class OcclusionScheduler {
	/** On the snapshot taken before sorting: the audio thread rewrites {@code heardGain} during the sort. */
	private static final Comparator<RenderOutput> LOUDEST_FIRST =
			Comparator.comparingDouble((RenderOutput stream) -> stream.sortGain).reversed();

	/** Voxels the last tick's traces used, and the budget they had (debug screen). */
	private int lastVoxels;
	private int lastBudget;
	private final Acoustics acoustics;
	private final OcclusionRota<OutputKey> rota = new OcclusionRota<>();
	private final List<RenderOutput> audible = new ArrayList<>();
	private final List<OutputKey> audibleIds = new ArrayList<>();
	private final AudibleRoster<OutputKey, RenderOutput> roster = new AudibleRoster<>();
	private final OcclusionWorld world = new OcclusionWorld();
	private final List<RenderOutput> due = new ArrayList<>();
	/** Sessions whose trace already failed once: each is logged once. */
	private final Set<OutputKey> failedSessions = new HashSet<>();
	/** Logs an unexpected failure of the whole tick at most once a minute. */
	private static final long TICK_FAILURE_LOG_MS = 60_000;
	private long lastTickFailureLog = Long.MIN_VALUE;
	private long tick;
	/** Reused by every trace while the sound view shows the paths. */
	private final PathCapture capture = new PathCapture();

	/**
	 * A scheduler for the streams of {@code acoustics}.
	 *
	 * @param acoustics the engine: the streams to trace and where their occlusion and paths go
	 */
	OcclusionScheduler(Acoustics acoustics) {
		this.acoustics = acoustics;
	}

	/** The client's tags were reloaded: the block acoustics are built again at the next tick. Any thread. */
	public void onTagsReloaded() {
		world.onTagsReloaded();
	}

	/**
	 * The grid the occlusion tracer reads, built from the current occlusion settings for the current level; null while
	 * there is no level. Client thread only.
	 */
	@Nullable WorldAcousticGrid grid() {
		return world.grid();
	}

	/**
	 * Client tick, after the renderer's: traces the streams due. Never throws, since an exception out of a client
	 * tick would crash the client.
	 *
	 * @param level the client's level, or null
	 */
	public void tick(@Nullable ClientLevel level) {
		try {
			traceTick(level);
		} catch (RuntimeException e) {
			long now = System.currentTimeMillis();
			if (lastTickFailureLog == Long.MIN_VALUE || now - lastTickFailureLog >= TICK_FAILURE_LOG_MS) {
				lastTickFailureLog = now;
				RaveCraft.LOGGER.error("Occlusion tick failed; the streams keep their last occlusion", e);
			}
		}
	}

	/** Traces the occlusion of the streams due this tick, within the tick's budget. */
	private void traceTick(@Nullable ClientLevel level) {
		tick++;
		AcousticSettings settings = acoustics.renderer().settings();
		OcclusionSettings occlusion = settings.occlusion();
		world.refresh(occlusion);
		boolean showPaths = level != null && SoundViewEntries.mode().paths();
		if (!showPaths) {
			acoustics.snapshots().clearPaths();
		}
		if (level == null) {
			leaveLevel();
			return;
		}
		OcclusionTracer pathTracer = world.tracerFor(level, occlusion);
		Vec3 ear = acoustics.renderer().listening().listener();
		WorldAcousticGrid grid = Objects.requireNonNull(world.grid());
		acoustics.renderer().listening().headPerception(occlusion.enabled() ? grid.perceptionAt(ear) : ListenerPerception.NONE);
		sortAudible(settings, ear);
		if (!occlusion.enabled()) {
			publishUnoccluded();
			return;
		}
		trace(new OcclusionTraceOps(pathTracer, acoustics, ear, showPaths ? capture : null, rota, failedSessions));
		if (showPaths) {
			acoustics.snapshots().retainPaths(audibleIds);
		}
	}

	/** No level: every stream's occlusion becomes unknown and the per-level state is dropped. */
	private void leaveLevel() {
		world.leave();
		acoustics.renderer().listening().headPerception(ListenerPerception.NONE);
		for (RenderOutput stream : acoustics.renderer().outputs()) {
			stream.occlusionKnown = false;
		}
		rota.forget(Set.of());
		roster.clear();
		failedSessions.clear();
	}

	/**
	 * Lists the audible streams loudest first in {@link #audible} (the others' occlusion becomes unknown), indexes them
	 * by session, and tells the rota which sessions are still the same stream.
	 */
	private void sortAudible(AcousticSettings settings, Vec3 ear) {
		audible.clear();
		for (RenderOutput stream : acoustics.renderer().outputs()) {
			if (isAudible(settings, stream, ear)) {
				stream.sortGain = stream.heardGain;
				audible.add(stream);
			} else {
				stream.occlusionKnown = false;
			}
		}
		audible.sort(LOUDEST_FIRST);
		audibleIds.clear();
		audible.forEach(stream -> audibleIds.add(stream.key));
		rota.forget(roster.update(audible, stream -> stream.key));
	}

	/** Occlusion is off: every audible stream is heard without loss. */
	private void publishUnoccluded() {
		lastVoxels = 0;
		acoustics.snapshots().clearPaths();
		for (RenderOutput stream : audible) {
			OcclusionTraceOps.publish(stream, 0, 0);
		}
	}

	/** Traces the streams the rota picks this tick, within the player's voxel budget. */
	private void trace(OcclusionTraceOps ops) {
		due.clear();
		for (OutputKey id : rota.pick(audibleIds, tick)) {
			due.add(roster.get(id));
		}
		lastBudget = RaveCraftOptions.occlusionQuality().get().voxelsPerTick();
		TraceBudget budget = new TraceBudget(lastBudget);
		OcclusionPass.run(due, budget, ops);
		lastVoxels = budget.used();
	}

	/** Voxels the last tick's traces used (debug screen). */
	int lastVoxels() {
		return lastVoxels;
	}

	/** The voxel budget of the last tick (debug screen). */
	int lastBudget() {
		return lastBudget;
	}

	/** Whether the stream plays and the listener is within its range. */
	static boolean isAudible(AcousticSettings settings, RenderOutput stream, Vec3 ear) {
		if (!stream.powered || stream.volume <= 0) {
			return false;
		}
		// The distance its gain is weighed at: to its nearest speaker.
		return stream.nearest(ear.x, ear.y, ear.z) < range(settings, stream);
	}

	/** How far {@code stream} carries. */
	static double range(AcousticSettings settings, RenderOutput stream) {
		return Propagation.range(settings, stream.profile, stream.volume, stream.count);
	}
}
