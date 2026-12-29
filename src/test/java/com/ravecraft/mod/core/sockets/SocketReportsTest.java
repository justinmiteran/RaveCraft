package com.ravecraft.mod.core.sockets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpPowers;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.AmpTrips;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.SavedCables;
import com.ravecraft.mod.core.cable.signal.AmpLoads;
import com.ravecraft.mod.core.cable.signal.Flow;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.processor.ProcessorSource;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SocketReportsTest {
	private static final DevicePos PLAYER = at(0);
	private static final DevicePos AMP = at(2);
	private static final double TOP_WATTS = 150;
	private static final int RED = 0xFFB02E26;

	private final Map<DevicePos, Device> devices = new HashMap<>();
	private final List<Segment> segments = new ArrayList<>();

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private static AmpSettings mode(AmpMode mode) {
		return new AmpSettings(true, List.of(mode), List.of(AmpSettings.MAX_GAIN, AmpSettings.MAX_GAIN));
	}

	private void player() {
		devices.put(PLAYER, Device.player(Facing4.NORTH, true));
	}

	private void amp(AmpSettings settings) {
		devices.put(AMP, Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, settings));
	}

	private void speaker(int x, SpeakerKind kind) {
		devices.put(at(x), Device.speaker(kind, Facing4.NORTH));
	}

	private void cable(DevicePos a, int sa, DevicePos b, int sb) {
		segments.add(new Segment(new SocketRef(a, sa), new SocketRef(b, sb), RED));
	}

	private SocketReport report(DevicePos pos, boolean stereo) {
		CableGraph graph = SavedCables.restore(devices, segments);
		Flow flow = graph.systems().playerOf(pos).map(new Signals(graph)::flow)
				.orElse(new Flow(List.of(), Map.of(), Map.of()));
		Map<SocketRef, ChannelLoad> loads = AmpLoads.of(flow, at -> Optional.ofNullable(devices.get(at)), kind -> TOP_WATTS, AmpPowers.DEFAULT);
		return SocketReports.of(graph, flow, pos, devices.get(pos), stereo, loads).orElseThrow();
	}

	private SocketLine line(DevicePos pos, boolean stereo, int socket) {
		return report(pos, stereo).lines().get(socket);
	}

	/** Player outputs into amp input A only. */
	private void playerIntoInputA(AmpSettings settings) {
		player();
		amp(settings);
		cable(PLAYER, 0, AMP, 0);
	}

	/** Player into amp input A, three passive tops in a row on output A. */
	private void threeTopsOnOutputA(AmpTrips trips) {
		player();
		devices.put(AMP, Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT, trips));
		cable(PLAYER, 0, AMP, 0);
		speaker(4, SpeakerKind.RUBBER_TOP);
		speaker(6, SpeakerKind.RUBBER_TOP);
		speaker(8, SpeakerKind.RUBBER_TOP);
		cable(AMP, 2, at(4), 0);
		cable(at(4), 1, at(6), 0);
		cable(at(6), 1, at(8), 0);
	}

	@Test
	void overloadedAmpOutputWarns() {
		threeTopsOnOutputA(AmpTrips.NONE);
		assertTrue(report(AMP, true).lines().get(2).warnings().contains(SocketWarning.OVERLOAD));
		assertEquals(450, report(AMP, true).lines().get(2).load().demandWatts(), 1e-6);
	}

	@Test
	void protectedAmpOutputWarns() {
		threeTopsOnOutputA(AmpTrips.NONE.with(0));
		assertTrue(report(AMP, true).lines().get(2).warnings().contains(SocketWarning.PROTECTED));
	}

	@Test
	void freeSocketHasNoPeer() {
		amp(AmpSettings.DEFAULT);
		SocketReport report = report(AMP, true);
		assertEquals(Setting.STEREO, report.setting());
		assertEquals(4, report.lines().size());
		for (SocketLine line : report.lines()) {
			assertInstanceOf(Peer.Free.class, line.peer());
			assertFalse(line.lit());
			assertEquals(List.of(), line.warnings());
		}
	}

	@Test
	void ampInputShowsThePlayerAndItsSide() {
		playerIntoInputA(AmpSettings.DEFAULT);
		SocketLine line = line(AMP, true, 0);
		assertTrue(line.lit());
		assertEquals(Channel.LEFT, line.channel());
		Peer.Linked peer = assertInstanceOf(Peer.Linked.class, line.peer());
		assertEquals(PeerKind.PLAYER, peer.kind());
		assertEquals(RED, peer.color());
	}

	@Test
	void parallelOutputsCarryInputA() {
		playerIntoInputA(mode(AmpMode.PARALLEL));
		speaker(4, SpeakerKind.RUBBER_TOP);
		speaker(6, SpeakerKind.RUBBER_TOP);
		cable(AMP, 2, at(4), 0);
		cable(AMP, 3, at(6), 0);
		SocketReport report = report(AMP, true);
		assertEquals(Setting.PARALLEL, report.setting());
		for (int socket = 2; socket < 4; socket++) {
			assertTrue(report.lines().get(socket).lit());
			assertEquals(Channel.LEFT, report.lines().get(socket).channel());
		}
	}

	@Test
	void ignoredInputWarns() {
		for (AmpMode mode : List.of(AmpMode.PARALLEL, AmpMode.BRIDGED)) {
			devices.clear();
			segments.clear();
			playerIntoInputA(mode(mode));
			cable(PLAYER, 1, AMP, 1);
			assertEquals(List.of(SocketWarning.IGNORED_INPUT), line(AMP, true, 1).warnings());
		}
	}

	@Test
	void bridgedOutputBIsCut() {
		playerIntoInputA(mode(AmpMode.BRIDGED));
		speaker(6, SpeakerKind.RUBBER_TOP);
		cable(AMP, 3, at(6), 0);
		assertTrue(line(AMP, true, 3).warnings().contains(SocketWarning.CUT_OUTPUT));
	}

	@Test
	void ampOffWarnsOnCabledOutputs() {
		playerIntoInputA(new AmpSettings(false, List.of(AmpMode.STEREO), List.of(AmpSettings.MAX_GAIN, AmpSettings.MAX_GAIN)));
		speaker(4, SpeakerKind.RUBBER_TOP);
		cable(AMP, 2, at(4), 0);
		assertTrue(line(AMP, true, 2).warnings().contains(SocketWarning.AMP_OFF));
		assertEquals(List.of(), line(AMP, true, 3).warnings());
	}

	@Test
	void channelOffWarns() {
		playerIntoInputA(new AmpSettings(true, List.of(AmpMode.PARALLEL), List.of(AmpSettings.MAX_GAIN, AmpSettings.GAIN_OFF)));
		speaker(6, SpeakerKind.RUBBER_TOP);
		cable(AMP, 3, at(6), 0);
		SocketLine line = line(AMP, true, 3);
		assertEquals(List.of(SocketWarning.CHANNEL_OFF), line.warnings());
		assertFalse(line.lit());
	}

	@Test
	void activeSpeakerOnAmpWarns() {
		playerIntoInputA(AmpSettings.DEFAULT);
		speaker(4, SpeakerKind.BOOKSHELF);
		cable(AMP, 2, at(4), 0);
		SocketLine line = line(AMP, true, 2);
		assertEquals(List.of(SocketWarning.ACTIVE_ON_AMP), line.warnings());
		assertEquals(PeerKind.HOME, ((Peer.Linked) line.peer()).kind());
	}

	@Test
	void passiveSpeakerOnPlayerWarns() {
		player();
		speaker(4, SpeakerKind.RUBBER_TOP);
		cable(PLAYER, 0, at(4), 0);
		assertEquals(List.of(SocketWarning.PASSIVE_ON_PLAYER), line(PLAYER, false, 0).warnings());
	}

	@Test
	void fedTwiceWarns() {
		playerIntoInputA(mode(AmpMode.PARALLEL));
		speaker(4, SpeakerKind.RUBBER_TOP);
		cable(AMP, 2, at(4), 0);
		cable(AMP, 3, at(4), 1);
		assertTrue(line(AMP, true, 2).warnings().contains(SocketWarning.FED_TWICE));
		assertTrue(line(AMP, true, 3).warnings().contains(SocketWarning.FED_TWICE));
	}

	@Test
	void stereoSideMissingWarns() {
		player();
		speaker(4, SpeakerKind.BOOKSHELF);
		cable(PLAYER, 0, at(4), 0);
		assertEquals(List.of(SocketWarning.SIDE_MISSING), line(PLAYER, true, 1).warnings());
		assertEquals(List.of(), line(PLAYER, true, 0).warnings());
		assertEquals(List.of(), line(PLAYER, false, 1).warnings());
	}

	@Test
	void chainCountsSpeakers() {
		playerIntoInputA(AmpSettings.DEFAULT);
		speaker(4, SpeakerKind.RUBBER_TOP);
		speaker(6, SpeakerKind.RUBBER_TOP);
		speaker(8, SpeakerKind.RUBBER_TOP);
		cable(AMP, 2, at(4), 0);
		cable(at(4), 1, at(6), 0);
		cable(at(6), 1, at(8), 0);
		Peer.Linked peer = (Peer.Linked) line(AMP, true, 2).peer();
		assertEquals(3, peer.count());
		assertEquals(PeerKind.TOP, peer.kind());
		assertFalse(peer.mixed());
	}

	@Test
	void chainOfATopAndASubIsMixed() {
		playerIntoInputA(AmpSettings.DEFAULT);
		speaker(4, SpeakerKind.RUBBER_TOP);
		speaker(6, SpeakerKind.RUBBER_SUB);
		cable(AMP, 2, at(4), 0);
		cable(at(4), 1, at(6), 0);
		Peer.Linked peer = (Peer.Linked) line(AMP, true, 2).peer();
		assertEquals(2, peer.count());
		assertTrue(peer.mixed());
	}

	@Test
	void chainLoopStops() {
		playerIntoInputA(AmpSettings.DEFAULT);
		speaker(4, SpeakerKind.RUBBER_TOP);
		speaker(6, SpeakerKind.RUBBER_TOP);
		cable(AMP, 3, at(4), 0);
		cable(at(4), 1, at(6), 0);
		cable(at(6), 1, AMP, 2);
		assertEquals(2, ((Peer.Linked) line(AMP, true, 3).peer()).count());
	}

	@Test
	void passiveSubPlaysItsChannel() {
		playerIntoInputA(AmpSettings.DEFAULT);
		speaker(4, SpeakerKind.RUBBER_SUB);
		cable(AMP, 2, at(4), 0);
		assertEquals(Channel.LEFT, line(AMP, true, 2).channel());
	}

	@Test
	void noPlayerLightsNothing() {
		amp(AmpSettings.DEFAULT);
		speaker(4, SpeakerKind.BOOKSHELF);
		cable(AMP, 2, at(4), 0);
		SocketLine line = line(AMP, true, 2);
		assertFalse(line.lit());
		assertEquals(Channel.NONE, line.channel());
		assertEquals(List.of(), line.warnings());
	}

	@Test
	void notADeviceIsEmpty() {
		speaker(4, SpeakerKind.RUBBER_TOP);
		CableGraph graph = SavedCables.restore(devices, segments);
		assertEquals(Optional.empty(),
				SocketReports.of(graph, new Flow(List.of(), Map.of(), Map.of()), at(4), devices.get(at(4)), true, Map.of()));
	}

	@Test
	void speakerBehindAMonoProcessorOutputIsMono() {
		player();
		DevicePos processor = at(12);
		ProcessorSettings settings = ProcessorSettings.DEFAULT.with(0,
				ProcessorSettings.DEFAULT.output(0).withSource(ProcessorSource.BOTH));
		devices.put(processor, Device.processor(Facing4.NORTH, settings));
		amp(AmpSettings.DEFAULT);
		speaker(4, SpeakerKind.RUBBER_TOP);
		cable(PLAYER, 0, processor, 0);
		cable(PLAYER, 1, processor, 1);
		cable(processor, 2, AMP, 0);
		cable(AMP, 2, at(4), 0);
		assertEquals(Channel.MONO, line(AMP, true, 2).channel());
	}

	@Test
	void warningsFollowDeclarationOrder() {
		playerIntoInputA(new AmpSettings(false, List.of(AmpMode.BRIDGED), List.of(AmpSettings.MAX_GAIN, AmpSettings.GAIN_OFF)));
		speaker(6, SpeakerKind.RUBBER_TOP);
		cable(AMP, 3, at(6), 0);
		assertEquals(List.of(SocketWarning.CUT_OUTPUT, SocketWarning.AMP_OFF, SocketWarning.CHANNEL_OFF),
				line(AMP, true, 3).warnings());
	}

	/** A festival amp: player L into input A, R into input D; pair A-B stereo, pair C-D bridged. */
	@Test
	void festivalPairsFollowTheirOwnMode() {
		player();
		devices.put(AMP, Device.amplifier(AmpModel.FESTIVAL, Facing4.NORTH,
				AmpSettings.DEFAULT.withMode(1, AmpMode.BRIDGED)));
		cable(PLAYER, 0, AMP, 0);
		cable(PLAYER, 1, AMP, 3);
		speaker(4, SpeakerKind.RUBBER_TOP);
		speaker(6, SpeakerKind.RUBBER_TOP);
		cable(AMP, 4, at(4), 0);
		cable(AMP, 7, at(6), 0);
		SocketReport report = report(AMP, true);
		assertEquals(8, report.lines().size());
		assertEquals(List.of(SocketWarning.IGNORED_INPUT), report.lines().get(3).warnings());
		assertTrue(report.lines().get(4).lit(), "output A sounds");
		assertEquals(Channel.LEFT, report.lines().get(4).channel());
		assertEquals(TOP_WATTS, report.lines().get(4).load().demandWatts(), 1e-6);
		assertTrue(report.lines().get(7).warnings().contains(SocketWarning.CUT_OUTPUT));
		assertFalse(report.lines().get(7).lit());
	}

	/** A festival amp, pair A-B stereo and C-D parallel: input D's warning and the badges name each pair's own mode. */
	@Test
	void festivalWarningsNameTheirOwnPairsMode() {
		player();
		devices.put(AMP, Device.amplifier(AmpModel.FESTIVAL, Facing4.NORTH,
				AmpSettings.DEFAULT.withMode(1, AmpMode.PARALLEL)));
		cable(PLAYER, 1, AMP, 3);
		SocketReport report = report(AMP, true);
		assertEquals(List.of(SocketWarning.IGNORED_INPUT), report.lines().get(3).warnings());
		assertEquals(Setting.PARALLEL, report.setting(3), "input D names C-D's mode");
		assertEquals(Setting.STEREO, report.setting(1), "input B names A-B's mode");
		assertEquals(Setting.PARALLEL, report.setting(7), "output D");
		assertEquals(Setting.STEREO, report.setting(4), "output A");
		assertEquals(List.of(Setting.STEREO, Setting.PARALLEL), report.settings());
	}
}
