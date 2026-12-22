package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.DeviceProfile;
import com.ravecraft.mod.core.acoustics.Equalizer;
import com.ravecraft.mod.core.acoustics.SoftClip;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerAxis;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionRamp;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionFilter;
import com.ravecraft.mod.core.acoustics.radiation.BandGains;
import com.ravecraft.mod.core.acoustics.radiation.GroupShape;
import com.ravecraft.mod.core.acoustics.radiation.RadiationFilter;
import com.ravecraft.mod.core.acoustics.reverb.Chorus;
import com.ravecraft.mod.core.acoustics.reverb.FluidReverb;
import com.ravecraft.mod.core.acoustics.reverb.SendRoute;
import com.ravecraft.mod.core.audio.stream.OutputKey;
import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.nio.ByteBuffer;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One speaker a session sounds from, as the renderer sees it: where it is and its state, refreshed each client tick
 * by its {@link RenderSession}, and the audio-thread side (equalizer, filters, source). A speaker alone is output 0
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
	volatile boolean powered;
	/** The overload of its amplifier channel, 0 when none; above 1 the sound is soft-clipped. */
	volatile double drive;
	/** Where the speaker points now (nowhere on the ground), its kind and the profile of that kind. */
	volatile SpeakerAxis axis = SpeakerAxis.GROUND;
	volatile SpeakerKind kind = SpeakerKind.PORTABLE;
	volatile DeviceProfile profile = DeviceProfile.PORTABLE;
	/** The centres of its speaker blocks (empty: it is heard from x, y, z alone), how many, and the group's shape. */
	volatile List<Vec> members = List.of();
	volatile int count = 1;
	volatile @Nullable GroupShape shape;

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
	/** Written on the audio thread each step: whether this output holds a sound source (for the debug screen). */
	volatile boolean sounding;
	/** Written on the audio thread: the peak of its last block queued, before its amplifier (for the amplifier's meter). */
	private volatile float peak;
	/** Client thread only: {@code heardGain} as the scheduler read it before sorting, stable during the sort. */
	double sortGain;

	// Audio thread only.
	@Nullable Equalizer eq;
	/** The profile {@code eq} was built for. */
	@Nullable DeviceProfile eqProfile;
	/** What the listener's direction does to this step's sound, its loudest band untouched. */
	BandGains radiation = BandGains.FLAT;
	private RadiationFilter radiationFilter = new RadiationFilter(StreamFormat.SAMPLE_RATE);
	private OcclusionFilter occlusionFilter = new OcclusionFilter(StreamFormat.SAMPLE_RATE);
	private Chorus chorus = new Chorus(StreamFormat.SAMPLE_RATE);
	@Nullable AlSource source;
	/** Fades the reverb send between slots when {@code reverbSlot} changes. */
	final SendRoute route = new SendRoute();
	/** This step's distance to the listener, and its gain (propagation, then occlusion). */
	double distance;
	double gain;
	/** This step's smoothed occlusion losses, in dB. */
	double lossDb;
	double highLossDb;
	final OcclusionRamp occlusionRamp = new OcclusionRamp(OCCLUSION_RAMP_MS);
	/** The channel of the stereo stream it plays, told by the server; both mixed for a single speaker. */
	volatile OutputChannel channel = OutputChannel.BOTH;
	/** The ways the stream reaches it through mixer tables; none: it plays its channel. */
	final OutputPaths paths = new OutputPaths();
	/** The number of the next block of the session's ring this output queues. */
	long nextBlock;
	/** Its fade-in, from 0 to 1. */
	double fade = 1;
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

	/** Client thread: where it plays from and how, for the audio thread. */
	void place(Vec3 at, SpeakerKind soundKind, SpeakerAxis pointing, double hostVolume, boolean hostPowered,
			DeviceProfile kindProfile) {
		x = at.x;
		y = at.y;
		z = at.z;
		powered = hostPowered;
		axis = pointing;
		kind = soundKind;
		profile = kindProfile;
		volume = hostVolume;
	}

	/**
	 * Client thread: the speakers it sounds from.
	 *
	 * @param blocks the centres of its speaker blocks, or none for a speaker heard from where it is placed
	 * @param groupShape the shape of the group, or null for a speaker alone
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

	/** Client thread: silent, where it is. */
	void mute() {
		volume = 0;
		drive = 0;
	}

	/** Audio thread: (re)builds the equalizer for the profile of the speaker's kind, as last refreshed. */
	void configure() {
		DeviceProfile current = profile;
		eq = new Equalizer(StreamFormat.SAMPLE_RATE, current);
		eqProfile = current;
	}

	/** Audio thread: forgets what its filters heard, before it gets a source again. */
	void resetFilters() {
		radiationFilter = new RadiationFilter(StreamFormat.SAMPLE_RATE);
		occlusionFilter = new OcclusionFilter(StreamFormat.SAMPLE_RATE);
		chorus = new Chorus(StreamFormat.SAMPLE_RATE);
		configure();
	}

	/** The peak of the signal it plays now, before its amplifier; 0 while it holds no sound source. */
	float level() {
		return sounding ? peak : 0;
	}

	/**
	 * Audio thread: one block of this output's channel, taken from the bus, through the equalizer, the soft clip of
	 * its amplifier, the filter of the listener's direction and the occlusion low-pass at {@code highLoss}, then the
	 * underwater {@code fluid} chorus when given. Processed in place, then written as 16-bit PCM into {@code out},
	 * cleared and flipped.
	 *
	 * @param scratch the block's samples, processed in place
	 * @param samples how many samples the block has
	 * @param out where the filtered block goes
	 * @param highLoss the treble loss, in dB
	 * @param fluid the chorus, or null
	 */
	void block(float[] scratch, int samples, ByteBuffer out, double highLoss, @Nullable FluidReverb fluid) {
		peak = PathRender.peak(scratch, samples);
		if (eq != null) {
			eq.process(scratch, samples);
		}
		SoftClip.process(scratch, samples, drive);
		radiationFilter.process(scratch, samples, radiation);
		occlusionFilter.process(scratch, samples, highLoss);
		chorus.process(scratch, samples, fluid);
		out.clear();
		for (int i = 0; i < samples; i++) {
			short s = (short) Math.round(Math.clamp(scratch[i], -1f, 32767f / 32768f) * 32768f);
			out.put((byte) s).put((byte) (s >> 8));
		}
		out.flip();
	}
}
