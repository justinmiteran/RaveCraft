package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.client.audio.occlusion.WorldAcousticGrid;
import com.ravecraft.mod.client.options.RaveCraftOptions;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.acoustics.debug.AcousticDebug;
import com.ravecraft.mod.core.acoustics.debug.ListenerRow;
import com.ravecraft.mod.core.acoustics.debug.PerfRow;
import com.ravecraft.mod.core.acoustics.debug.SpeakerRow;
import com.ravecraft.mod.core.acoustics.debug.StreamRow;
import com.ravecraft.mod.core.acoustics.occlusion.AcousticMedium;
import com.ravecraft.mod.core.acoustics.occlusion.ListenerPerception;
import com.ravecraft.mod.core.acoustics.reverb.FluidReverb;
import com.ravecraft.mod.core.audio.stream.PlayoutStats;
import com.ravecraft.mod.core.queue.QueueEntry;
import com.ravecraft.mod.core.queue.SpeakerQueue;
import com.ravecraft.mod.network.payload.SpeakerHostPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Gathers what the acoustic engine knows into the debug screen lines. Client thread only. */
public final class AcousticDebugInfo {
	/** Speakers listed one by one under the summary line. */
	private static final int SHOWN_SPEAKERS = 4;
	/** The bit rate is measured over at least this long. */
	private static final long RATE_WINDOW_MS = 1_000;

	/** Per session: the bytes and time of the last rate sample, and the rate it gave. */
	private final Map<Integer, Rate> rates = new HashMap<>();
	private final Acoustics acoustics;

	/**
	 * The debug lines of an engine.
	 *
	 * @param acoustics the engine
	 */
	AcousticDebugInfo(Acoustics acoustics) {
		this.acoustics = acoustics;
	}

	/**
	 * The debug lines about the speakers heard.
	 *
	 * @return one line per speaker heard
	 */
	public List<String> speakers() {
		AcousticSettings settings = acoustics.renderer().settings();
		Vec3 ear = acoustics.renderer().listening().listener();
		List<SpeakerRow> rows = new ArrayList<>();
		for (RenderOutput output : acoustics.renderer().outputs()) {
			if (!OcclusionScheduler.isAudible(settings, output, ear)) {
				continue;
			}
			double distance = ear.distanceTo(new Vec3(output.x, output.y, output.z));
			rows.add(new SpeakerRow(output.label(), distance, output.heardGain, output.sounding,
					output.occlusionKnown, output.occlusionLossDb, output.occlusionHighLossDb, output.reverbSlot));
		}
		return AcousticDebug.speakers(rows, acoustics.renderer().listening().maxSources(), SHOWN_SPEAKERS);
	}

	/**
	 * The debug lines about the listener.
	 *
	 * @return the lines about the listener
	 */
	public List<String> listener() {
		AcousticSettings settings = acoustics.renderer().settings();
		WorldAcousticGrid grid = acoustics.occlusion().grid();
		String medium = "?";
		if (grid != null) {
			AcousticMedium head = grid.headMedium(acoustics.renderer().listening().listener());
			medium = (head != null ? head : grid.defaultMedium()).name();
		}
		ListenerPerception p = acoustics.renderer().listening().head();
		FluidReverb chorus = acoustics.renderer().listening().chorusFluid();
		return AcousticDebug.listener(new ListenerRow(medium, p.lossDb(), p.highLossDb(), p.blur(),
				chorus != null && chorus.chorus(), RaveCraftOptions.acousticEffects().get(),
				acoustics.renderer().stats().efxActive(), acoustics.renderer().stats().efxSends(), settings.occlusion().enabled(),
				settings.reverb().enabled()));
	}

	/**
	 * The debug lines about the received streams.
	 *
	 * @return one line per received stream
	 */
	public List<String> streams() {
		long now = Util.getMillis();
		ClientLevel level = Minecraft.getInstance().level;
		List<RenderSession> streams = new ArrayList<>();
		acoustics.renderer().sessions().forEach(streams::add);
		streams.sort(Comparator.comparingInt(stream -> stream.sessionId));
		List<StreamRow> rows = new ArrayList<>();
		Map<Integer, Rate> seen = new HashMap<>();
		for (RenderSession stream : streams) {
			PlayoutStats stats = stream.playout.stats();
			Rate rate = rates.get(stream.sessionId);
			if (rate == null || stats.receivedBytes() < rate.bytes) {
				rate = new Rate(stats.receivedBytes(), now, 0);
			} else if (now - rate.ms >= RATE_WINDOW_MS) {
				double kbps = (stats.receivedBytes() - rate.bytes) * 8.0 / (now - rate.ms);
				rate = new Rate(stats.receivedBytes(), now, kbps);
			}
			seen.put(stream.sessionId, rate);
			Optional<QueueEntry> track = current(level, stream);
			rows.add(new StreamRow(stream.sessionId, stats.bufferedMs(), stats.lostFrames(), stats.underruns(),
					rate.kbps, track.map(QueueEntry::title).orElse(null), track.map(QueueEntry::ownerName).orElse(null)));
		}
		rates.clear();
		rates.putAll(seen);
		return AcousticDebug.streams(rows);
	}

	/**
	 * The debug lines about the engine's cost.
	 *
	 * @return the lines about the engine's cost
	 */
	public List<String> perf() {
		return AcousticDebug.perf(new PerfRow(acoustics.occlusion().lastVoxels(), acoustics.occlusion().lastBudget(),
				acoustics.reverb().lastVoxels(), acoustics.reverb().lastBudget(), acoustics.reverb().probesRunning(),
				acoustics.renderer().stats().stepAverageMs(), acoustics.renderer().stats().stepMaxMs(), acoustics.renderer().audioRunning()));
	}

	/** The track the speaker of {@code stream} is playing, when it is a block whose block entity knows it. */
	private Optional<QueueEntry> current(@Nullable ClientLevel level, RenderSession stream) {
		Optional<BlockPos> block = stream.hosts.host(stream.speakerId).flatMap(SpeakerHostPayload::block);
		if (level != null && block.isPresent() && level.getBlockEntity(block.get()) instanceof SpeakerBlockEntity speaker
				&& speaker.data().id().equals(stream.speakerId)) {
			SpeakerQueue queue = speaker.data().queue();
			return queue.current().flatMap(queue::entry);
		}
		return Optional.empty();
	}

	/** A rate sample: the bytes received and the time then, and the rate in kbit/s. */
	private record Rate(long bytes, long ms, double kbps) {
	}
}
