package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.mix.HopChain;
import com.ravecraft.mod.core.audio.mix.HopGain;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.cable.HopOut;
import com.ravecraft.mod.core.cable.RoutedPath;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * One way the stream reaches an output through mixer tables: the processing of each hop, the settings each hop reads,
 * published once per client tick, and the meters it feeds.
 */
final class PathRender {
	final RoutedPath path;
	private final List<Hop> hops;
	private final HopChain[] chains;
	private final MixerMeters.Tap[] voieTaps;
	private final MixerMeters.@Nullable Tap[] masterTaps;
	/** Written on the client thread once per tick, read on the audio thread. */
	private volatile List<HopSettings> settings;

	/** What a hop reads from its tables. */
	private record HopSettings(VoieSettings voie, AuxSettings aux, MasterSettings master) {
		static final HopSettings DEFAULT = new HopSettings(VoieSettings.DEFAULT, AuxSettings.DEFAULT,
				MasterSettings.DEFAULT);
	}

	/** Client thread: a path, its meters taken from {@code meters}. */
	PathRender(RoutedPath path, MixerMeters meters) {
		this.path = path;
		this.hops = path.hops();
		this.chains = new HopChain[hops.size()];
		this.voieTaps = new MixerMeters.Tap[hops.size()];
		this.masterTaps = new MixerMeters.Tap[hops.size()];
		for (int i = 0; i < hops.size(); i++) {
			Hop hop = hops.get(i);
			chains[i] = new HopChain(StreamFormat.SAMPLE_RATE);
			voieTaps[i] = meters.tap(blockPos(hop.voieBlock()), hop.voie());
			masterTaps[i] = hop.out() == HopOut.AUX ? null
					: meters.tap(blockPos(hop.outBlock()), hop.out() == HopOut.MASTER_L ? MixerMeters.MASTER_L
							: MixerMeters.MASTER_R);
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

	private static HopSettings read(ClientLevel level, Hop hop) {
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
	 * Audio thread: runs {@code samples} through every hop, raising the meters of its voies and adding its peak to
	 * the sum of the Master it ends on, to {@link MixerMeters.Tap#commit() commit} once the output's paths are done.
	 *
	 * @param samples the stream's channel this path starts from, processed in place
	 * @param count the samples
	 */
	void process(float[] samples, int count) {
		List<HopSettings> now = settings;
		float peak = 0;
		for (int i = 0; i < chains.length; i++) {
			HopSettings hop = now.get(i);
			chains[i].process(samples, count, hop.voie(), HopGain.of(hop.voie(), hops.get(i), hop.aux(), hop.master()));
			peak = peak(samples, count);
			voieTaps[i].raise(peak);
		}
		MixerMeters.Tap master = masterTaps.length == 0 ? null : masterTaps[masterTaps.length - 1];
		if (master != null) {
			master.add(peak);
		}
	}

	/** Audio thread: commits the Master sum this path added to. */
	void commit() {
		MixerMeters.Tap master = masterTaps.length == 0 ? null : masterTaps[masterTaps.length - 1];
		if (master != null) {
			master.commit();
		}
	}

	private static float peak(float[] samples, int count) {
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
