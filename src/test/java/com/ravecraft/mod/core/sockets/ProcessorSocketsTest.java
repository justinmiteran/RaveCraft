package com.ravecraft.mod.core.sockets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpPowers;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.GraphFixture;
import com.ravecraft.mod.core.cable.graph.SavedCables;
import com.ravecraft.mod.core.cable.signal.AmpLoads;
import com.ravecraft.mod.core.cable.signal.Flow;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorPreset;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.processor.ProcessorSource;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** A player at 0 into both inputs of a processor at 2; amps at 4 and 8, tops at 6 and 10. */
class ProcessorSocketsTest {
	private static final DevicePos PLAYER = at(0);
	private static final DevicePos PROCESSOR = at(2);
	private static final int OUT_1 = 2;
	private static final int OUT_2 = 3;
	private static final double TOP_WATTS = 150;
	private static final ProcessorOutput FLAT = ProcessorOutput.fresh(ProcessorSource.A);

	private final Map<DevicePos, Device> devices = new HashMap<>();
	private final List<Segment> segments = new ArrayList<>();

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private void cable(DevicePos a, int sa, DevicePos b, int sb) {
		segments.add(new Segment(new SocketRef(a, sa), new SocketRef(b, sb), Segment.NO_COLOR));
	}

	/** The player's two outputs into inputs A and B, then an amp and a top behind outputs 1 and 2. */
	private void system(ProcessorSettings settings) {
		devices.put(PLAYER, Device.player(Facing4.NORTH, true));
		devices.put(PROCESSOR, Device.processor(Facing4.NORTH, settings));
		cable(PLAYER, 0, PROCESSOR, 0);
		cable(PLAYER, 1, PROCESSOR, 1);
		for (int out = 0; out < 2; out++) {
			DevicePos amp = at(4 + 4 * out);
			DevicePos top = at(6 + 4 * out);
			devices.put(amp, Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT));
			devices.put(top, Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
			cable(PROCESSOR, OUT_1 + out, amp, 0);
			cable(amp, 2, top, 0);
		}
	}

	private SocketReport report() {
		CableGraph graph = SavedCables.restore(devices, segments);
		Flow flow = new Signals(graph).systemFlow(PROCESSOR);
		Map<SocketRef, ChannelLoad> loads = AmpLoads.of(flow, at -> Optional.ofNullable(devices.get(at)), kind -> TOP_WATTS, AmpPowers.DEFAULT);
		return SocketReports.of(graph, flow, PROCESSOR, devices.get(PROCESSOR), true, loads).orElseThrow();
	}

	private static SocketLine line(SocketReport report, int socket) {
		return report.lines().stream().filter(line -> line.socket() == socket).findFirst().orElseThrow();
	}

	@Test
	void bandTextShowsTheCuts() {
		assertEquals("100 Hz – 20 kHz", ProcessorSockets.bandText(FLAT.with(ProcessorPreset.TOPS), '.'));
		assertEquals("20 Hz – 100 Hz", ProcessorSockets.bandText(FLAT.withHighCutHz(100), '.'));
		assertEquals("20 Hz – 20 kHz", ProcessorSockets.bandText(FLAT, '.'));
		assertEquals("120 Hz – 1,2 kHz", ProcessorSockets.bandText(FLAT.withLowCutHz(120).withHighCutHz(1200), ','));
		assertEquals("1 kHz", ProcessorSockets.hz(1000, ','));
		assertEquals("12,5 kHz", ProcessorSockets.hz(12500, ','));
	}

	@Test
	void sourceIsReported() {
		system(ProcessorSettings.DEFAULT.with(0, FLAT.withSource(ProcessorSource.BOTH)));
		SocketReport report = report();
		assertEquals(6, report.lines().size());
		assertTrue(line(report, 0).lit());
		assertTrue(line(report, 1).lit());
		assertTrue(line(report, OUT_1).lit());
		assertEquals(Channel.MONO, line(report, OUT_1).channel());
		assertEquals(Channel.RIGHT, line(report, OUT_2).channel());
		assertFalse(line(report, 4).lit());
	}

	@Test
	void mutedOutputWarnsAndGoesDark() {
		system(ProcessorSettings.DEFAULT.with(0, FLAT.withMuted(true)));
		SocketLine out = line(report(), OUT_1);
		assertFalse(out.lit());
		assertTrue(out.warnings().contains(SocketWarning.OUTPUT_MUTED));
	}

	@Test
	void anOutputShowsTheLoadOfTheAmpBehind() {
		system(ProcessorSettings.DEFAULT);
		SocketLine out = line(report(), OUT_1);
		assertTrue(out.load().demandWatts() > 0);
		assertEquals(ChannelLoad.NONE, line(report(), 0).load());
	}

	/** Built without the connect rules: the festival amp has no socket spots yet. */
	@Test
	void aFestivalInputCReadsTheLoadOfItsOwnPair() {
		DevicePos amp = at(4);
		DevicePos top = at(6);
		CableGraph graph = new CableGraph();
		GraphFixture store = new GraphFixture(graph);
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		store.putDevice(PROCESSOR, Device.processor(Facing4.NORTH, ProcessorSettings.DEFAULT));
		store.putDevice(amp, Device.amplifier(AmpModel.FESTIVAL, Facing4.NORTH, AmpSettings.DEFAULT.withMode(1, AmpMode.PARALLEL)));
		store.putDevice(top, Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
		store.plugSegment(new Segment(new SocketRef(PLAYER, 0), new SocketRef(PROCESSOR, 0), Segment.NO_COLOR));
		store.plugSegment(new Segment(new SocketRef(PROCESSOR, OUT_1), new SocketRef(amp, 2), Segment.NO_COLOR));
		store.plugSegment(new Segment(new SocketRef(amp, 7), new SocketRef(top, 0), Segment.NO_COLOR));
		Flow flow = new Signals(graph).systemFlow(PROCESSOR);
		Map<SocketRef, ChannelLoad> loads = AmpLoads.of(flow, at -> Optional.ofNullable(store.device(at)), kind -> TOP_WATTS, AmpPowers.DEFAULT);
		SocketReport report = SocketReports.of(graph, flow, PROCESSOR, store.device(PROCESSOR), true, loads).orElseThrow();
		assertTrue(line(report, OUT_1).load().demandWatts() > 0);
	}
}
