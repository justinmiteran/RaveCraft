package com.ravecraft.mod.core.cable.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.CableLimits;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.cable.graph.GraphFixture;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.processor.ProcessorSource;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/** The signal through a line splitter: player at 0, splitter at 2, speakers from 4. */
class SignalFlowSplitterTest {
	private static final DevicePos PLAYER = at(0);
	private static final DevicePos SPLITTER = at(2);
	private static final int IN = 0;
	private static final int OUT_1 = 1;
	private static final int OUTPUTS = 4;
	private final CableGraph graph = new CableGraph();
	private final GraphFixture store = new GraphFixture(graph);

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private static Device splitter() {
		return Device.splitter(Facing4.NORTH);
	}

	private static Device shelf() {
		return Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH);
	}

	private void cable(int x0, int s0, int x1, int s1) {
		store.plugSegment(new Segment(new SocketRef(at(x0), s0), new SocketRef(at(x1), s1), Segment.NO_COLOR));
	}

	/** The player's output {@code out} into a splitter, an active speaker on each of its outputs. */
	private Flow fourSpeakers(int out) {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		store.putDevice(SPLITTER, splitter());
		cable(0, out, 2, IN);
		for (int i = 0; i < OUTPUTS; i++) {
			store.putDevice(at(4 + i), shelf());
			cable(2, OUT_1 + i, 4 + i, 0);
		}
		return SignalFlow.from(graph, PLAYER);
	}

	@Test
	void copiesTheSignalToFourOutputs() {
		Flow flow = fourSpeakers(0);
		assertEquals(List.of(at(4), at(5), at(6), at(7)), flow.speakers());
		for (Fed fed : flow.fed()) {
			assertEquals(0, fed.gainDb());
			assertEquals(1, fed.step());
			assertEquals(ProcessorBand.NONE, fed.band());
		}
		assertEquals(OptionalInt.of(0), flow.playerOutput(new SocketRef(SPLITTER, IN)));
		assertEquals(4, MixPaths.of(graph, PLAYER).size());
	}

	@Test
	void keepsTheChannel() {
		assertEquals(List.of(1, 1, 1, 1), fourSpeakers(1).fed().stream().map(Fed::output).toList());
	}

	@Test
	void anInputWithoutSignalIsNotLit() {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, false));
		store.putDevice(SPLITTER, splitter());
		cable(0, 0, 2, IN);
		assertEquals(OptionalInt.empty(), SignalFlow.from(graph, PLAYER).playerOutput(new SocketRef(SPLITTER, IN)));
	}

	/** A splitter has one input, so a loop needs a device with two: here a processor. */
	@Test
	void splitterLoopIsALoop() {
		ProcessorSettings settings = ProcessorSettings.DEFAULT.with(0, ProcessorOutput.fresh(ProcessorSource.BOTH));
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		store.putDevice(at(8), Device.processor(Facing4.NORTH, settings));
		store.putDevice(SPLITTER, splitter());
		store.putDevice(at(4), shelf());
		cable(0, 0, 8, 0);
		cable(8, 2, 2, IN);
		cable(2, OUT_1, 8, 1);
		cable(2, OUT_1 + 1, 4, 0);
		Flow flow = SignalFlow.from(graph, PLAYER);
		assertEquals(true, flow.loop());
		assertEquals(Mute.LOOP, flow.mute(at(4)));
		assertEquals(List.of(), flow.speakers());
	}

	@Test
	void splittersRespectTheSpeakerLimit() {
		List<ConnectResult> split = connects(true);
		assertEquals(connects(false), split);
		assertEquals(ConnectResult.TOO_MANY, split.get(2));
	}

	/** Two speakers allowed: the verdicts of three speakers cabled straight or behind a tree of splitters. */
	private static List<ConnectResult> connects(boolean split) {
		CableLimits limits = new CableLimits(CableLimits.DEFAULT.maxLength(), 2, CableLimits.DEFAULT.maxClips());
		CableGraph cables = new CableGraph();
		Map<Integer, Device> devices = Map.of(0, Device.player(Facing4.NORTH, true), 1, splitter(), 2, splitter());
		if (split) {
			cables.connect(end(0, 0, devices.get(0)), end(1, IN, devices.get(1)), Segment.NO_COLOR, limits);
			cables.connect(end(1, OUT_1, devices.get(1)), end(2, IN, devices.get(2)), Segment.NO_COLOR, limits);
		}
		return List.of(
				cables.connect(split ? end(2, OUT_1, splitter()) : end(0, 0, devices.get(0)), end(3, 0, shelf()), Segment.NO_COLOR, limits),
				cables.connect(end(3, 1, shelf()), end(4, 0, shelf()), Segment.NO_COLOR, limits),
				cables.connect(end(4, 1, shelf()), end(5, 0, shelf()), Segment.NO_COLOR, limits));
	}

	private static CableEnd end(int x, int socket, Device device) {
		return new CableEnd(new SocketRef(at(x), socket), device);
	}
}
