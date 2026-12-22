package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.PeakHold;
import com.ravecraft.mod.core.mixer.VoieGauge;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** The streams, levels and settings a mix reads. */
final class MixRig implements TableMix.Input, TableMix.Taps {
	static final int RATE = 48_000;
	static final int N = 4_800;
	static final int BLOCKS = 10;
	static final String ROOM = "room";

	final Map<Integer, MixBus> now = new HashMap<>();
	final Map<Integer, Random> noise = new HashMap<>();
	final Map<Integer, Float> constant = new HashMap<>();
	final Map<Integer, Double> levels = new HashMap<>();
	final Map<Hop, HopSettings> settings = new HashMap<>();
	final Map<BusKey, MatrixSettings> matrices = new HashMap<>();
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
			Random random = noise.computeIfAbsent(session, Random::new);
			byte[] pcm = new byte[N * 2];
			for (int i = 0; i < N; i++) {
				int s = constant.containsKey(session) ? (int) (constant.get(session) * 32768)
						: random.nextInt(8_000) - 4_000;
				pcm[2 * i] = (byte) s;
				pcm[2 * i + 1] = (byte) (s >> 8);
			}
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
