package com.ravecraft.mod.core.cable.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.DeviceProfiles;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpPowers;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.AmpTrips;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.amp.LoadState;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.GraphFixture;
import com.ravecraft.mod.core.dsp.Limiter;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AmpLoadsTest {
	private static final double TOP_WATTS = 150;
	private static final DevicePos PLAYER = at(0);
	private static final DevicePos AMP = at(2);
	private static final SocketRef OUT_A = new SocketRef(AMP, 2);
	private static final SocketRef OUT_B = new SocketRef(AMP, 3);
	private final CableGraph graph = new CableGraph();
	private final GraphFixture store = new GraphFixture(graph);

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private void cable(DevicePos a, int sa, DevicePos b, int sb) {
		store.plugSegment(new Segment(new SocketRef(a, sa), new SocketRef(b, sb), Segment.NO_COLOR));
	}

	/** Player into amp input A, {@code tops} passive tops chained on output A. */
	private Map<SocketRef, ChannelLoad> tops(int tops, AmpSettings settings, AmpTrips trips) {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		store.putDevice(AMP, Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, settings, trips));
		cable(PLAYER, 0, AMP, 0);
		DevicePos previous = AMP;
		int socket = 2;
		for (int i = 0; i < tops; i++) {
			DevicePos top = at(4 + 2 * i);
			store.putDevice(top, Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
			cable(previous, socket, top, 0);
			previous = top;
			socket = 1;
		}
		return load();
	}

	private Map<SocketRef, ChannelLoad> load() {
		return load(AmpPowers.DEFAULT);
	}

	private Map<SocketRef, ChannelLoad> load(AmpPowers powers) {
		Flow flow = SignalFlow.from(graph, PLAYER);
		return AmpLoads.of(flow, pos -> Optional.ofNullable(store.device(pos)), kind -> TOP_WATTS, powers);
	}

	@Test
	void threeTopsOnACompactOutputClip() {
		Map<SocketRef, ChannelLoad> loads = tops(3, AmpSettings.DEFAULT, AmpTrips.NONE);
		assertEquals(LoadState.CLIPPING, loads.get(OUT_A).state());
		assertEquals(450, loads.get(OUT_A).demandWatts(), 1e-6);
	}

	@Test
	void gainOffNeverLoads() {
		Map<SocketRef, ChannelLoad> loads = tops(10, AmpSettings.DEFAULT.withGain(0, AmpSettings.GAIN_OFF), AmpTrips.NONE);
		assertEquals(LoadState.NORMAL, loads.get(OUT_A).state());
		assertEquals(0, loads.get(OUT_A).demandWatts());
	}

	@Test
	void bridgedDoublesOutputAAndLeavesBEmpty() {
		Map<SocketRef, ChannelLoad> loads = tops(5, AmpSettings.DEFAULT.withMode(0, AmpMode.BRIDGED), AmpTrips.NONE);
		assertEquals(800, loads.get(OUT_A).availableWatts());
		assertSame(ChannelLoad.NONE, loads.get(OUT_B));
	}

	@Test
	void bridgedFestivalPairGives5000W() {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		store.putDevice(AMP, Device.amplifier(AmpModel.FESTIVAL, Facing4.NORTH, AmpSettings.DEFAULT.withMode(1, AmpMode.BRIDGED)));
		store.putDevice(at(4), Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
		cable(PLAYER, 0, AMP, 2);
		cable(AMP, 6, at(4), 0);
		Map<SocketRef, ChannelLoad> loads = load();
		assertEquals(5000, loads.get(new SocketRef(AMP, 6)).availableWatts());
		assertEquals(TOP_WATTS, loads.get(new SocketRef(AMP, 6)).demandWatts(), 1e-6);
		assertSame(ChannelLoad.NONE, loads.get(new SocketRef(AMP, 7)));
		assertEquals(2500, loads.get(new SocketRef(AMP, 4)).availableWatts());
		assertEquals(2500, loads.get(new SocketRef(AMP, 5)).availableWatts());
	}

	@Test
	void aLineArraySpeakerAsksFor2000WattsAndTwoChainedFor4000() {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		store.putDevice(AMP, Device.amplifier(AmpModel.FESTIVAL, Facing4.NORTH, AmpSettings.DEFAULT));
		store.putDevice(at(4), Device.speaker(SpeakerKind.LINE_ARRAY, Facing4.NORTH, 1));
		cable(PLAYER, 0, AMP, 0);
		cable(AMP, 4, at(4), 0);
		SocketRef out = new SocketRef(AMP, 4);
		assertEquals(2000, realLoad().get(out).demandWatts(), 1e-6);
		store.putDevice(at(6), Device.speaker(SpeakerKind.LINE_ARRAY, Facing4.NORTH, 2));
		cable(at(4), 1, at(6), 0);
		assertEquals(4000, realLoad().get(out).demandWatts(), 1e-6);
	}

	/** A processor feeds A-B in parallel, C and D: a sub on each of A and B, two mids chained on C, a high on D. */
	@Test
	void aRaveWallTwoBlocksWideLoadsNoFestivalOutputPastItsPower() {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		DevicePos processor = at(1);
		store.putDevice(processor, Device.processor(Facing4.NORTH, ProcessorSettings.DEFAULT));
		store.putDevice(AMP, Device.amplifier(AmpModel.FESTIVAL, Facing4.NORTH,
				AmpSettings.DEFAULT.withMode(0, AmpMode.PARALLEL)));
		cable(PLAYER, 0, processor, 0);
		cable(PLAYER, 1, processor, 1);
		cable(processor, 2, AMP, 0);
		cable(processor, 3, AMP, 2);
		cable(processor, 4, AMP, 3);
		List<SpeakerKind> wall = List.of(SpeakerKind.RAVE_SUB, SpeakerKind.RAVE_SUB, SpeakerKind.RAVE_MID,
				SpeakerKind.RAVE_HIGH, SpeakerKind.RAVE_MID);
		for (int i = 0; i < wall.size(); i++) {
			store.putDevice(at(4 + 2 * i), Device.speaker(wall.get(i), Facing4.NORTH));
		}
		for (int output = 0; output < 4; output++) {
			cable(AMP, 4 + output, at(4 + 2 * output), 0);
		}
		cable(at(8), 1, at(12), 0);
		Map<SocketRef, ChannelLoad> loads = realLoad();
		double[] demands = {2500, 2500, 1200, 300};
		for (int output = 0; output < demands.length; output++) {
			ChannelLoad load = loads.get(new SocketRef(AMP, 4 + output));
			assertEquals(demands[output], load.demandWatts(), 1e-6);
			assertTrue(load.demandWatts() <= load.availableWatts(), load.toString());
		}
	}

	private Map<SocketRef, ChannelLoad> realLoad() {
		return AmpLoads.of(SignalFlow.from(graph, PLAYER), pos -> Optional.ofNullable(store.device(pos)),
				kind -> DeviceProfiles.DEFAULT.of(kind).powerWatts(), AmpPowers.DEFAULT);
	}

	@Test
	void usesConfiguredAmpWatts() {
		AmpPowers powers = new AmpPowers(Map.of(AmpModel.COMPACT, 800.0));
		tops(1, AmpSettings.DEFAULT, AmpTrips.NONE);
		assertEquals(800, load(powers).get(OUT_A).availableWatts());
		store.putDevice(AMP, Device.amplifier(AmpModel.COMPACT, Facing4.NORTH,
				AmpSettings.DEFAULT.withMode(0, AmpMode.BRIDGED)));
		assertEquals(1600, load(powers).get(OUT_A).availableWatts());
	}

	@Test
	void mutedSpeakersDoNotLoad() {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		store.putDevice(AMP, Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT));
		store.putDevice(at(4), Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH));
		cable(PLAYER, 0, AMP, 0);
		cable(AMP, 2, at(4), 0);
		assertEquals(0, load().get(OUT_A).demandWatts());
	}

	@Test
	void trippedChannelIsProtected() {
		Map<SocketRef, ChannelLoad> loads = tops(1, AmpSettings.DEFAULT, AmpTrips.NONE.with(0));
		assertEquals(LoadState.PROTECTED, loads.get(OUT_A).state());
	}

	@Test
	void mergedFlowsCountEachSpeakerOnce() {
		DevicePos second = at(1);
		DevicePos mixer = at(10);
		DevicePos master = at(9);
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		store.putDevice(second, Device.player(Facing4.NORTH, true));
		store.putDevice(mixer, Device.mixer(MixerModel.ANALOG, Facing4.NORTH));
		store.putDevice(master, Device.mixer(MixerModel.ANALOG, Facing4.NORTH));
		store.putDevice(AMP, Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT, AmpTrips.NONE));
		store.putDevice(at(4), Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
		cable(PLAYER, 0, mixer, 0);
		cable(second, 0, mixer, 2);
		cable(master, 5, AMP, 0);
		cable(AMP, 2, at(4), 0);
		Flow merged = Flow.merge(List.of(SignalFlow.from(graph, PLAYER), SignalFlow.from(graph, second)));
		assertEquals(load(), AmpLoads.of(merged, pos -> Optional.ofNullable(store.device(pos)), kind -> TOP_WATTS, AmpPowers.DEFAULT));
	}

	/** Player into input A of a processor at 1, its output 1 into the amp, three passive tops on output A. */
	private Map<SocketRef, ChannelLoad> topsBehindALimiter(boolean limiting) {
		DevicePos processor = at(1);
		Limiter limiter = Limiter.DEFAULT.withOn(limiting).withThreshold(-1);
		ProcessorSettings settings = ProcessorSettings.DEFAULT.with(0, ProcessorSettings.DEFAULT.output(0).withLimiter(limiter));
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		store.putDevice(processor, Device.processor(Facing4.NORTH, settings));
		store.putDevice(AMP, Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT));
		cable(PLAYER, 0, processor, 0);
		cable(processor, 2, AMP, 0);
		DevicePos previous = AMP;
		int socket = 2;
		for (int i = 0; i < 3; i++) {
			DevicePos top = at(4 + 2 * i);
			store.putDevice(top, Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
			cable(previous, socket, top, 0);
			previous = top;
			socket = 1;
		}
		return load();
	}

	@Test
	void limiterKeepsThreeTopsUnderBudget() {
		assertEquals(LoadState.NORMAL, topsBehindALimiter(true).get(OUT_A).state());
	}

	@Test
	void withoutTheLimiterThreeTopsClip() {
		assertEquals(LoadState.CLIPPING, topsBehindALimiter(false).get(OUT_A).state());
	}
}
