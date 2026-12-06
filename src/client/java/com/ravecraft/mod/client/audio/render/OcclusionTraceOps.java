package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.acoustics.debug.view.PathView;
import com.ravecraft.mod.core.acoustics.occlusion.Occlusion;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionPass;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionRota;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionTracer;
import com.ravecraft.mod.core.acoustics.occlusion.PathCapture;
import com.ravecraft.mod.core.acoustics.occlusion.PathLoss;
import com.ravecraft.mod.core.acoustics.occlusion.TraceBudget;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.audio.stream.OutputKey;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** How a tick's pass traces a stream, publishes the result and reports failures. Client thread only. */
final class OcclusionTraceOps implements OcclusionPass.Ops<RenderOutput> {
	private final OcclusionTracer pathTracer;
	private final AcousticSettings settings;
	private final Vec3 ear;
	private final double rolloff;
	/** Where the traces record their paths while the sound view shows them, else null. */
	private final @Nullable PathCapture capture;
	private final OcclusionRota<OutputKey> rota;
	/** Outputs whose trace already failed once: each is logged once. */
	private final Set<OutputKey> failed;
	private final SoundViewSnapshots snapshots;

	/**
	 * The operations of one tick's pass.
	 *
	 * @param pathTracer the tracer of the current level
	 * @param acoustics the engine: its settings in force and where the paths are shown
	 * @param ear where the listener is
	 * @param capture where the paths go while the sound view shows them, else null
	 * @param rota the rota told of unfinished traces
	 * @param failed the outputs whose trace already failed once
	 */
	OcclusionTraceOps(OcclusionTracer pathTracer, Acoustics acoustics, Vec3 ear, @Nullable PathCapture capture,
			OcclusionRota<OutputKey> rota, Set<OutputKey> failed) {
		this.pathTracer = pathTracer;
		this.settings = acoustics.renderer().settings();
		this.ear = ear;
		this.rolloff = settings.rolloff();
		this.capture = capture;
		this.rota = rota;
		this.failed = failed;
		this.snapshots = acoustics.snapshots();
	}

	@Override
	public boolean known(RenderOutput stream) {
		return stream.occlusionKnown;
	}

	@Override
	public @Nullable Occlusion occlusion(RenderOutput stream, TraceBudget budget) {
		// From the speaker nearest the ear: a group's centre may be inside one of its speakers.
		Vec from = stream.source(ear);
		Vec to = new Vec(ear.x, ear.y, ear.z);
		Occlusion result = pathTracer.occlusion(to, from, rolloff, OcclusionScheduler.range(settings, stream), budget,
				capture);
		// Only a finished trace is shown: a budget-out or the direct fallback would draw a partial path.
		if (capture != null && result != null) {
			snapshots.putPath(PathView.of(stream.key, stream.label(), from, to, capture, result));
		}
		return result;
	}

	/** The straight-line occlusion alone, without a voxel budget (a segment visits a bounded number of voxels). */
	@Override
	public Occlusion direct(RenderOutput stream) {
		Vec from = stream.source(ear);
		PathLoss path = pathTracer.trace(new Vec(ear.x, ear.y, ear.z), from, new TraceBudget(Integer.MAX_VALUE));
		if (path == null || path.mute()) {
			return Occlusion.MUTE;
		}
		return new Occlusion(path.lossDb(), path.highLossDb());
	}

	@Override
	public void publish(RenderOutput stream, Occlusion occlusion) {
		publish(stream, occlusion.lossDb(), occlusion.highLossDb());
	}

	@Override
	public void unfinished(RenderOutput stream) {
		rota.unfinished(stream.key);
	}

	@Override
	public void failed(RenderOutput stream, RuntimeException e) {
		if (failed.add(stream.key)) {
			RaveCraft.LOGGER.error("Occlusion trace failed for speaker output {}; it keeps its last value",
					stream.label(), e);
		}
	}

	/**
	 * Publishes both losses first, then the flag: the audio thread never sees a known stream with stale losses.
	 *
	 * @param stream the output
	 * @param lossDb its occlusion loss, in decibels
	 * @param highLossDb its treble loss, in decibels
	 */
	static void publish(RenderOutput stream, double lossDb, double highLossDb) {
		stream.occlusionLossDb = lossDb;
		stream.occlusionHighLossDb = highLossDb;
		stream.occlusionKnown = true;
	}
}
