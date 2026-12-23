package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.DeviceProfile;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionRamp;
import com.ravecraft.mod.core.acoustics.radiation.BandGains;
import com.ravecraft.mod.core.acoustics.radiation.GroupShape;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerAxis;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups.Group;
import com.ravecraft.mod.core.acoustics.reverb.FluidReverb;
import com.ravecraft.mod.core.acoustics.reverb.SendRoute;
import com.ravecraft.mod.core.audio.mix.OutputTwins;
import com.ravecraft.mod.core.audio.mix.Peaks;
import com.ravecraft.mod.core.speaker.OutputKey;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.signal.ProcessorBand;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.cable.signal.SpeakerPlace;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One speaker a session sounds from, as the renderer sees it: where it is and its state, refreshed each client tick
 * by its {@link RenderSession}, and the audio-thread side, its {@link OutputVoice}. A speaker alone is output 0
 * of its session; a media player has one output per group of touching linked speakers, which plays from the group's
 * centre as one bigger speaker. When the groups change, the outputs that went away fade out while the new ones fade in.
 */
final class RenderOutput {
	/** How long an occlusion change takes to be heard in full. */
	static final double OCCLUSION_RAMP_MS = 200;
	/** How long an output that joins a playing session takes to fade in. */
	static final double FADE_IN_MS = 20;
	/** How long an output that replaces groups fades in, while the outputs it replaces fade out. */
	static final double CROSSFADE_MS = 200;

	final OutputKey key;
	/** Whether it is the only output of its session (labelled by the session alone); client thread. */
	volatile boolean alone = true;

	// Written on the client thread each tick, read on the audio thread. The position is refreshed per tick, not per
	// frame: the audio thread reads it once per 100 ms block anyway.
	volatile double x;
	volatile double y;
	volatile double z;
	volatile double volume;
	/** The gain of its amplifier channel, part of {@code volume}; 0 while it is not here. */
	volatile double ampGain;
	volatile boolean powered;
	/** The overload of its amplifier channel, 0 when none; above 1 the sound is soft-clipped. */
	volatile double drive;
	/** Where the speaker points now (nowhere on the ground), its kind and the profile of that kind. */
	volatile SpeakerAxis axis = SpeakerAxis.GROUND;
	volatile SpeakerKind kind = SpeakerKind.PORTABLE;
	volatile DeviceProfile profile = DeviceProfile.PORTABLE;
	/** What the processor it plays behind lets through; its cuts are already in {@code profile}. */
	volatile ProcessorBand band = ProcessorBand.NONE;
	/** The centres of its speaker blocks (empty: it is heard from x, y, z alone), how many, and the group's shape. */
	volatile List<Vec> members = List.of();
	volatile int count = 1;
	volatile @Nullable GroupShape shape;

	/** The group of speakers the server told, with the channel and the paths it plays; null for a speaker alone. */
	volatile @Nullable Group told;

	/** Client thread, set before it first plays: how long it fades in when it joins a playing session. */
	volatile double fadeInMs = FADE_IN_MS;
	/** Set on the client thread: its group went away, it fades out and then is gone. */
	volatile boolean leaving;
	/** Set on the audio thread: it faded out (or had no source to fade), the client thread may drop it. */
	volatile boolean gone;

	// Written on the client thread by the occlusion scheduler, read on the audio thread: both losses are published
	// before occlusionKnown is set.
	volatile double occlusionLossDb;
	volatile double occlusionHighLossDb;
	volatile boolean occlusionKnown;

	/** Which reverb slot this output's space feeds (0 = listener, 1 = S1, 2 = S2); written by the reverb scheduler. */
	volatile int reverbSlot = SendRoute.LISTENER;

	/** Written on the audio thread each step, read by the occlusion scheduler to trace the loudest outputs first. */
	volatile double heardGain;
	/** Written on the audio thread each step: what part of that sound is its own session's, behind a shared table. */
	volatile double share = 1;
	/** Written on the audio thread each step: the volume its speakers play at, all the players of its table together. */
	volatile double playedVolume;
	/** Written on the audio thread: the output of another session whose voice plays the same speakers, if any. */
	volatile @Nullable RenderOutput carrier;
	/** Written on the audio thread each step: whether this output holds a sound source (for the debug screen). */
	volatile boolean sounding;
	/** Written on the audio thread: the peak of its last block queued, before its amplifier (for the amplifier's meter). */
	private volatile float peak;
	/** Written on the audio thread: the peak its processor output sent with its last block (for the processor's meter). */
	private volatile float sent;
	/** Written on the audio thread: how far its processor's limiter turned its last block down, in dB. */
	volatile double reductionDb;
	/** Client thread only: {@code heardGain} as the scheduler read it before sorting, stable during the sort. */
	double sortGain;

	// Audio thread only.
	OutputVoice voice = new OutputVoice();
	/** The mix it was wired in, null before. */
	@Nullable RenderMix mix;
	/** What the listener's direction does to this step's sound, its loudest band untouched. */
	BandGains radiation = BandGains.FLAT;
	/** This step's distance to the listener, and its gain (propagation, then occlusion). */
	double distance;
	double gain;
	/** This step's smoothed occlusion losses, in dB. */
	double lossDb;
	double highLossDb;
	final OcclusionRamp occlusionRamp = new OcclusionRamp(OCCLUSION_RAMP_MS);
	/** Its fade-out once leaving, from 1 to 0. */
	double leave = 1;

	RenderOutput(OutputKey key) {
		this.key = key;
	}

	/**
	 * How the debug screen and the sound view name it: its session alone, else session and output.
	 *
	 * @return the label
	 */
	String label() {
		return alone ? Integer.toString(key.session()) : key.session() + "." + key.output();
	}

	/** The channel of the stream it plays; both mixed for a single speaker. */
	OutputChannel channel() {
		Group group = told;
		return group == null ? OutputChannel.BOTH : group.channel();
	}

	/** The ways the stream reaches it through mixer tables; none: it plays its channel. */
	List<RoutedPath> paths() {
		Group group = told;
		return group == null ? List.of() : group.paths();
	}

	/** Whether one of its paths crosses a mixer table. */
	boolean crossesTable() {
		return paths().stream().anyMatch(path -> !path.hops().isEmpty());
	}

	/** The output whose voice plays its speakers: itself, unless another session's carries it. */
	RenderOutput playing() {
		RenderOutput other = carrier;
		return other == null ? this : other;
	}

	/** Audio thread: how it is compared with the outputs of the other sessions of its table, once told a group. */
	OutputTwins.Output described() {
		Group group = Objects.requireNonNull(told);
		return new OutputTwins.Output(key, group.kind(),
				group.members().stream().map(SpeakerPlace::pos).collect(Collectors.toSet()), leaving,
				voice.source != null);
	}

	/** Client thread: where it plays from and how, for the audio thread. */
	void place(Vec3 at, SpeakerKind soundKind, SpeakerAxis pointing, double hostVolume, boolean hostPowered) {
		x = at.x;
		y = at.y;
		z = at.z;
		powered = hostPowered;
		axis = pointing;
		kind = soundKind;
		volume = hostVolume;
	}

	/**
	 * Client thread: the tone it plays with, for the audio thread.
	 *
	 * @param kindProfile the profile of its kind of speaker
	 * @param processor the processor band it plays behind, whose cuts narrow that profile
	 */
	void tone(DeviceProfile kindProfile, ProcessorBand processor) {
		band = processor;
		profile = kindProfile.narrowed(processor.lowCutHz(), processor.highCutHz());
	}

	/**
	 * Client thread: the speakers it sounds from.
	 *
	 * @param blocks the centres of its speaker blocks, or none for a speaker heard from where it is placed
	 * @param groupShape the shape of the group, or null for a level speaker alone
	 */
	void group(List<Vec> blocks, @Nullable GroupShape groupShape) {
		members = blocks;
		count = Math.max(1, blocks.size());
		shape = groupShape;
	}

	/**
	 * Any thread, without allocating: the distance from {@code (ex, ey, ez)} to its nearest speaker block, or to
	 * where it is placed when it has none.
	 *
	 * @param ex the x of the ear
	 * @param ey the y of the ear
	 * @param ez the z of the ear
	 * @return the distance, in blocks
	 */
	double nearest(double ex, double ey, double ez) {
		List<Vec> blocks = members;
		int i = nearestIndex(blocks, ex, ey, ez);
		if (i < 0) {
			return Math.sqrt(square(ex - x) + square(ey - y) + square(ez - z));
		}
		Vec block = blocks.get(i);
		return Math.sqrt(square(ex - block.x()) + square(ey - block.y()) + square(ez - block.z()));
	}

	/**
	 * Client thread (the schedulers): where the sound of this output is traced from toward {@code ear}, its speaker
	 * block nearest the ear, or where it is placed when it has none. A group is never traced from its centre: the ray
	 * would cross its own speakers.
	 *
	 * @param ear the ear
	 * @return the point, in blocks
	 */
	Vec source(Vec3 ear) {
		List<Vec> blocks = members;
		int i = nearestIndex(blocks, ear.x, ear.y, ear.z);
		return i < 0 ? new Vec(x, y, z) : blocks.get(i);
	}

	/** The index of the block nearest {@code (ex, ey, ez)}, or -1 when there is none; allocation-free. */
	private static int nearestIndex(List<Vec> blocks, double ex, double ey, double ez) {
		int nearest = -1;
		double best = Double.MAX_VALUE;
		// Indexed, not an iterator: no allocation on the audio thread (the list is an immutable random-access copy).
		for (int i = 0; i < blocks.size(); i++) {
			Vec block = blocks.get(i);
			double d = square(ex - block.x()) + square(ey - block.y()) + square(ez - block.z());
			if (d < best) {
				best = d;
				nearest = i;
			}
		}
		return nearest;
	}

	private static double square(double d) {
		return d * d;
	}

	/**
	 * The volume its sound is traced at: its own, or the one its speakers play at when a louder player shares them.
	 * A player turned down must not mute the others, whose sound may come from its output.
	 */
	double tracedVolume() {
		return Math.max(powered ? volume : 0, playedVolume);
	}

	/** Client thread: silent, where it is. */
	void mute() {
		volume = 0;
		ampGain = 0;
		drive = 0;
	}

	/**
	 * Client thread: whether it plays a speaker.
	 *
	 * @param speaker the speaker's block
	 * @return whether it is one of the speakers last told
	 */
	boolean feeds(DevicePos speaker) {
		Group group = told;
		return group != null && group.members().stream().anyMatch(place -> place.pos().equals(speaker));
	}

	/** The peak of the signal its speakers play now, before their amplifier; 0 while they hold no sound source. */
	float level() {
		return sounding ? playing().peak : 0;
	}

	/** The peak its processor output sends now, after the band, the gain and the limiter; 0 while it holds no source. */
	float sent() {
		return sounding ? playing().sent : 0;
	}

	/**
	 * Audio thread: shapes one block and writes it as PCM into {@code out}, cleared and flipped: float samples when
	 * its source takes them, else 16-bit ones. Several streams may add up beyond full scale, which float samples keep.
	 *
	 * @param samples the block, processed in place
	 * @param out where the filtered block goes
	 * @param highLoss the treble loss, in dB
	 * @param fluid the underwater chorus, or null
	 * @param streams how many streams the block sums
	 */
	void block(float[] samples, ByteBuffer out, double highLoss, @Nullable FluidReverb fluid, int streams) {
		peak = Peaks.of(samples);
		voice.shape(samples, drive, radiation, highLoss, fluid);
		reductionDb = voice.reductionDb();
		sent = voice.sentPeak();
		out.clear();
		if (voice.source != null && voice.source.floats()) {
			for (float sample : samples) {
				out.putFloat(Math.clamp(sample, -streams, streams));
			}
		} else {
			for (float sample : samples) {
				short s = (short) Math.round(Math.clamp(sample, -1f, 32767f / 32768f) * 32768f);
				out.put((byte) s).put((byte) (s >> 8));
			}
		}
		out.flip();
	}
}
