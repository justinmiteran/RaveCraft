package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.PeakHold;
import com.ravecraft.mod.core.mixer.VoieGauge;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The streams, levels and settings a mix reads. */
final class MixRig implements TableMix.Input, TableMix.Taps {
	static final int RATE = 48_000;
	static final int N = 4_800;
	static final int BLOCKS = 10;
	static final String ROOM = "room";

	final Map<Integer, MixBus> now = new HashMap<>();
	/** How many blocks of each session were made. */
	final Map<Integer, Integer> made = new HashMap<>();
	final Map<Integer, Float> constant = new HashMap<>();
	final Map<Integer, Double> levels = new HashMap<>();
	final Map<Hop, HopSettings> settings = new HashMap<>();
	final Map<BusKey, MatrixSettings> matrices = new HashMap<>();
	final Map<BusKey, List<EffectReturn>> returns = new HashMap<>();
	final Map<BusKey, PeakHold> outs = new HashMap<>();
	final Map<Integer, VoieGauge> gauges = new HashMap<>();
	final Map<BusKey, VoieGauge> outGauges = new HashMap<>();
	final TableMix<String> mix = new TableMix<>(RATE, N, this);
	double unit = 1;

	@Override
	public MixBus block(int session) {
		return now.get(session);
	}

	@Override
	public double level(int session) {
		return levels.getOrDefault(session, 1.0);
	}

	@Override
	public double unit() {
		return unit;
	}

	@Override
	public HopSettings settings(Hop hop) {
		return settings.get(hop);
	}

	@Override
	public MatrixSettings matrix(BusKey key) {
		return matrices.get(key);
	}

	/** What a test set, else the reverb of an analog table. */
	@Override
	public List<EffectReturn> effects(BusKey key) {
		return returns.containsKey(key) ? returns.get(key) : AnalogRig.effects(settings, key);
	}

	@Override
	public PeakHold voie(Hop hop) {
		return new PeakHold();
	}

	@Override
	public PeakHold out(BusKey bus) {
		return outs.computeIfAbsent(bus, key -> new PeakHold());
	}

	@Override
	public VoieGauge gauge(Hop hop) {
		return gauges.computeIfAbsent(hop.voie(), key -> new VoieGauge());
	}

	@Override
	public VoieGauge gauge(BusKey bus) {
		return outGauges.computeIfAbsent(bus, key -> new VoieGauge());
	}

	/** Sets the voie a hop enters by; the Aux and the Master stay fresh. */
	void set(Hop hop, VoieSettings voie) {
		settings.put(hop, new HopSettings(voie, AuxSettings.DEFAULT, MasterSettings.DEFAULT));
	}

	/** The next block of some sessions: their constant, else noise, at their level. */
	void feedStreams(int... sessions) {
		for (int session : sessions) {
			int block = made.merge(session, 1, Integer::sum);
			byte[] pcm = constant.containsKey(session) ? MixFeeds.constant(constant.get(session), N)
					: MixFeeds.noise(session, block, N);
			MixBus bus = new MixBus(N);
			bus.add(pcm, 1, level(session));
			now.put(session, bus);
		}
	}

	float[] play(long block) {
		mix.render(block, this);
		float[] out = new float[N];
		mix.take(ROOM, block, out);
		return out;
	}
}
