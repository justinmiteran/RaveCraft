package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.mix.GainRamp;
import com.ravecraft.mod.core.audio.mix.HopChain;
import com.ravecraft.mod.core.audio.mix.HopGain;
import com.ravecraft.mod.core.audio.mix.MixerReverb;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.cable.HopOut;
import com.ravecraft.mod.core.cable.RoutedPath;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.PeakHold;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

/**
 * One way the stream reaches an output through mixer tables: the processing of each hop, the settings each hop reads,
 * published once per client tick, and the meters it feeds.
 */
final class PathRender {
	final RoutedPath path;
	private final List<Hop> hops;
	private final HopChain[] chains;
	private final GainRamp[] ramps;
	/** The table's reverb on each hop to the Master, null on a hop to an Aux; ramped by {@link #wetRamps}. */
	private final MixerReverb[] reverbs;
	private final GainRamp[] wetRamps;
	/** Audio thread: a hop's filtered signal, sent to the reverb at its own gain, and what comes back. */
	private final float[] send = new float[StreamFormat.CHUNK_SAMPLES];
	private final float[] wet = new float[StreamFormat.CHUNK_SAMPLES];
	/** Set on the client thread once the path is gone: the next block fades it out. */
	volatile boolean leaving;
	/** Set on the audio thread once a leaving path has faded out: the next read drops it. */
	volatile boolean done;
	private final PeakHold[] voieTaps;
	/** The meter of the output each hop ends on, the Master side or the Aux. */
	private final PeakHold[] outTaps;
	/** Written on the client thread once per tick, read on the audio thread. */
	private volatile List<HopSettings> settings;

	/** What a hop reads from its tables. */
	record HopSettings(VoieSettings voie, AuxSettings aux, MasterSettings master) {
		static final HopSettings DEFAULT = new HopSettings(VoieSettings.DEFAULT, AuxSettings.DEFAULT,
				MasterSettings.DEFAULT);
	}

	/** Client thread: a path, its meters taken from {@code meters}. */
	PathRender(RoutedPath path, MixerMeters meters) {
		this.path = path;
		this.hops = path.hops();
		this.chains = new HopChain[hops.size()];
		this.ramps = new GainRamp[hops.size()];
		this.reverbs = new MixerReverb[hops.size()];
		this.wetRamps = new GainRamp[hops.size()];
		this.voieTaps = new PeakHold[hops.size()];
		this.outTaps = new PeakHold[hops.size()];
		for (int i = 0; i < hops.size(); i++) {
			Hop hop = hops.get(i);
			chains[i] = new HopChain(StreamFormat.SAMPLE_RATE);
			ramps[i] = new GainRamp();
			wetRamps[i] = new GainRamp();
			if (hop.out() != HopOut.AUX) {
				reverbs[i] = new MixerReverb(StreamFormat.SAMPLE_RATE, hop.out() == HopOut.MASTER_R);
			}
			voieTaps[i] = meters.tap(blockPos(hop.voieBlock()), hop.voie());
			outTaps[i] = meters.tap(blockPos(hop.outBlock()), switch (hop.out()) {
				case MASTER_L -> MixerMeters.MASTER_L;
				case MASTER_R -> MixerMeters.MASTER_R;
				case AUX -> MixerMeters.aux(hop.outSlot());
			});
		}
		this.settings = hops.stream().map(hop -> HopSettings.DEFAULT).toList();
	}

	/**
	 * Client thread: reads the settings of each hop's tables in {@code level}, by position; a block not loaded reads
	 * as fresh.
	 *
	 * @param level the client's level
	 */
	void read(ClientLevel level) {
		settings = hops.stream().map(hop -> read(level, hop)).toList();
	}

	/** Client thread: what {@code hop} reads from its tables in {@code level}; a block not loaded reads as fresh. */
	static HopSettings read(ClientLevel level, Hop hop) {
		MixerSettings voieBlock = settingsAt(level, hop.voieBlock());
		MixerSettings outBlock = settingsAt(level, hop.outBlock());
		VoieSettings voie = hop.voie() < voieBlock.voies().size() ? voieBlock.voies().get(hop.voie()) : VoieSettings.DEFAULT;
		AuxSettings aux = hop.outSlot() >= 0 && hop.outSlot() < outBlock.auxes().size()
				? outBlock.auxes().get(hop.outSlot()) : AuxSettings.DEFAULT;
		return new HopSettings(voie, aux, outBlock.master());
	}

	private static MixerSettings settingsAt(ClientLevel level, DevicePos pos) {
		return level.getBlockEntity(blockPos(pos)) instanceof MixerBlockEntity mixer ? mixer.settings()
				: MixerSettings.DEFAULT;
	}

	/**
	 * Audio thread: runs {@code samples} through every hop, raising the meter of each voie with its signal after its
	 * fader, and adding the path's peak to the sum of the output it ends on, to {@link PeakHold#commit() commit} once
	 * the output's paths are done. A hop to the Master adds the table's reverb of its signal. A leaving path fades to
	 * silence over the block, then is done.
	 *
	 * @param samples the stream's channel this path starts from, processed in place
	 * @param count the samples
	 */
	void process(float[] samples, int count) {
		List<HopSettings> now = settings;
		boolean out = leaving;
		for (int i = 0; i < chains.length; i++) {
			HopSettings hop = now.get(i);
			chains[i].filter(samples, count, hop.voie());
			voieTaps[i].raise((float) (peak(samples, count) * HopGain.fader(hop.voie())));
			if (reverbs[i] != null) {
				System.arraycopy(samples, 0, send, 0, count);
			}
			ramps[i].apply(samples, count, out ? 0 : HopGain.of(hop.voie(), hops.get(i), hop.aux(), hop.master()));
			if (reverbs[i] != null) {
				addReverb(i, hop, samples, count, out);
			}
		}
		done = out;
		if (outTaps.length > 0) {
			outTaps[outTaps.length - 1].add(peak(samples, count));
		}
	}

	/**
	 * Adds to a hop's output the reverb of its filtered signal, sent after the fader. The reverb always runs, so that
	 * its tail fades out naturally when the send closes.
	 */
	// shortcut: runs the reverb even when nothing was ever sent to it; skip it once silent if the CPU cost shows
	private void addReverb(int i, HopSettings hop, float[] samples, int count, boolean out) {
		wetRamps[i].apply(send, count, out ? 0 : HopGain.reverb(hop.voie(), hops.get(i), hop.master()));
		reverbs[i].process(send, wet, count, hop.master().reverb());
		for (int k = 0; k < count; k++) {
			samples[k] += wet[k];
		}
	}

	/** Audio thread: commits the output sum this path added to. */
	void commit() {
		if (outTaps.length > 0) {
			outTaps[outTaps.length - 1].commit();
		}
	}

	/** The loudest amplitude of the first {@code count} samples. */
	static float peak(float[] samples, int count) {
		float peak = 0;
		for (int i = 0; i < count; i++) {
			peak = Math.max(peak, Math.abs(samples[i]));
		}
		return peak;
	}

	private static BlockPos blockPos(DevicePos pos) {
		return new BlockPos(pos.x(), pos.y(), pos.z());
	}
}
