package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.DeviceProfile;
import com.ravecraft.mod.core.acoustics.Equalizer;
import com.ravecraft.mod.core.acoustics.SpeakerAxis;
import com.ravecraft.mod.core.acoustics.occlusion.LossSmoother;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionFilter;
import com.ravecraft.mod.core.acoustics.radiation.BandGains;
import com.ravecraft.mod.core.acoustics.radiation.RadiationFilter;
import com.ravecraft.mod.core.acoustics.reverb.Chorus;
import com.ravecraft.mod.core.acoustics.reverb.FluidReverb;
import com.ravecraft.mod.core.acoustics.reverb.SendRoute;
import com.ravecraft.mod.core.audio.stream.OutputKey;
import com.ravecraft.mod.core.audio.stream.StreamFormat;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.nio.ByteBuffer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One speaker a session sounds from, as the renderer sees it: where it is and its state, refreshed each client tick
 * by its {@link RenderSession}, and the audio-thread side (equalizer, filters, source). A speaker alone is output 0
 * of its session; a media player has one output per linked speaker.
 */
final class RenderOutput {
	/** How long an occlusion change takes to be heard in full. */
	static final double OCCLUSION_RAMP_MS = 200;
	/** How long an output that joins a playing session takes to fade in. */
	static final double FADE_IN_MS = 20;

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
	/** Where the speaker points now (nowhere on the ground), its kind and the profile of that kind. */
	volatile SpeakerAxis axis = SpeakerAxis.GROUND;
	volatile SpeakerKind kind = SpeakerKind.PORTABLE;
	volatile DeviceProfile profile = DeviceProfile.PORTABLE;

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
	final LossSmoother lossRamp = new LossSmoother(OCCLUSION_RAMP_MS);
	final LossSmoother highRamp = new LossSmoother(OCCLUSION_RAMP_MS);
	/** The number of the next block of the session's ring this output queues. */
	long nextBlock;
	/** Its fade-in, from 0 to 1. */
	double fade = 1;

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
	void place(Vec3 at, SpeakerKind soundKind, SpeakerAxis pointing, double hostVolume, boolean hostPowered) {
		x = at.x;
		y = at.y;
		z = at.z;
		powered = hostPowered;
		axis = pointing;
		kind = soundKind;
		profile = AcousticSettingsClient.get().profile(soundKind);
		volume = hostVolume;
	}

	/** Client thread: silent, where it is. */
	void mute() {
		volume = 0;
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

	/**
	 * Audio thread: one block of the session through the equalizer, the filter of the listener's direction and the
	 * occlusion low-pass at {@code highLoss}, then the underwater {@code fluid} chorus when given. Written as 16-bit
	 * PCM into {@code out}, cleared and flipped.
	 *
	 * @param pcm the block, 16-bit little-endian mono
	 * @param scratch room for the block's samples
	 * @param out where the filtered block goes
	 * @param highLoss the treble loss, in dB
	 * @param fluid the chorus, or null
	 */
	void block(byte[] pcm, float[] scratch, ByteBuffer out, double highLoss, @Nullable FluidReverb fluid) {
		int samples = pcm.length / 2;
		for (int i = 0; i < samples; i++) {
			short s = (short) ((pcm[2 * i] & 0xFF) | (pcm[2 * i + 1] << 8));
			scratch[i] = s / 32768f;
		}
		if (eq != null) {
			eq.process(scratch, samples);
		}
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
