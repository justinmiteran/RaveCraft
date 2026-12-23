package com.ravecraft.mod.core.cable.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.AmpTrips;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.GraphFixture;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SignalFlowTest {
	private static final DevicePos PLAYER = at(0);
	private final CableGraph graph = new CableGraph();
	private final GraphFixture store = new GraphFixture(graph);

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private void player(int x) {
		store.putDevice(at(x), Device.player(Facing4.NORTH, true));
	}

	/** A passive top. */
	private void top(int x) {
		store.putDevice(at(x), Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
	}

	/** An active speaker. */
	private void bookshelf(int x) {
		store.putDevice(at(x), Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH));
	}

	private void amp(int x, AmpSettings settings) {
		store.putDevice(at(x), Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, settings));
	}

	private void amp(int x, AmpSettings settings, AmpTrips trips) {
		store.putDevice(at(x), Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, settings, trips));
	}

	private void cable(int x0, int s0, int x1, int s1) {
		store.plugSegment(new Segment(new SocketRef(at(x0), s0), new SocketRef(at(x1), s1), Segment.NO_COLOR));
	}

	private static SocketRef out(int x, int socket) {
		return new SocketRef(at(x), socket);
	}

	/** A speaker fed with no processor on its way. */
	private static Fed fed(int x, int output, int step, double gainDb, SocketRef source) {
		return new Fed(at(x), output, step, gainDb, source, ProcessorBand.NONE);
	}

	private Flow flow() {
		return SignalFlow.from(graph, PLAYER);
	}

	/** Player at 0, amp at 2 on output 0, a passive top at 4 on its output A. */
	private void topBehindAmp(AmpSettings settings) {
		player(0);
		amp(2, settings);
		top(4);
		cable(0, 0, 2, 0);
		cable(2, 2, 4, 0);
	}

	/** Player outputs into amp inputs A and B, tops at 4 and 6 on amp outputs A and B. */
	private void twoChannels(AmpSettings settings) {
		player(0);
		amp(2, settings);
		top(4);
		top(6);
		cable(0, 0, 2, 0);
		cable(0, 1, 2, 1);
		cable(2, 2, 4, 0);
		cable(2, 3, 6, 0);
	}

	@Test
	void fedRemembersTheAmpOutput() {
		topBehindAmp(AmpSettings.DEFAULT);
		assertEquals(out(2, 2), flow().fed().get(0).source());
	}

	@Test
	void fedRemembersThePlayerOutput() {
		player(0);
		bookshelf(2);
		cable(0, 1, 2, 0);
		assertEquals(out(0, 1), flow().fed().get(0).source());
	}

	@Test
	void trippedChannelMutesItsSpeakers() {
		player(0);
		amp(2, AmpSettings.DEFAULT, AmpTrips.NONE.with(0));
		top(4);
		cable(0, 0, 2, 0);
		cable(2, 2, 4, 0);
		assertEquals(Mute.PROTECTED, flow().mute(at(4)));
	}

	@Test
	void otherChannelStillSounds() {
		twoChannels(AmpSettings.DEFAULT);
		store.putDevice(at(2), Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT, AmpTrips.NONE.with(0)));
		assertEquals(Mute.PROTECTED, flow().mute(at(4)));
		assertEquals(Mute.NONE, flow().mute(at(6)));
	}

	@Test
	void aChainIsReadInOrder() {
		player(0);
		bookshelf(2);
		bookshelf(4);
		cable(0, 0, 2, 0);
		cable(2, 1, 4, 0);
		assertEquals(List.of(fed(2, 0, 1, 0.0, out(0, 0)), fed(4, 0, 2, 0.0, out(0, 0))), flow().fed());
		assertEquals(List.of(), flow().output(1));
	}

	@Test
	void aChainBuiltBackwardsReadsTheSame() {
		player(0);
		bookshelf(2);
		bookshelf(4);
		cable(4, 1, 2, 0);
		cable(2, 1, 0, 1);
		assertEquals(List.of(at(2), at(4)), flow().output(1));
	}

	@Test
	void bothOutputsAreReadLeftFirst() {
		player(0);
		bookshelf(2);
		bookshelf(-2);
		cable(0, 1, 2, 0);
		cable(0, 0, -2, 0);
		assertEquals(List.of(at(-2), at(2)), flow().speakers());
	}

	@Test
	void aLoopThroughThePlayerFeedsItsSpeakersTwice() {
		player(0);
		bookshelf(2);
		bookshelf(4);
		cable(0, 0, 2, 0);
		cable(2, 1, 4, 0);
		cable(4, 1, 0, 1);
		assertEquals(List.of(), flow().fed());
		assertEquals(Mute.FED_TWICE, flow().mute(at(2)));
		assertEquals(Mute.FED_TWICE, flow().mute(at(4)));
	}

	@Test
	void anUnknownDeviceStillPassesTheSignal() {
		player(0);
		bookshelf(4);
		cable(0, 0, 2, 0);
		cable(2, 1, 4, 0);
		assertEquals(List.of(at(2), at(4)), flow().output(0));
	}

	@Test
	void aSpeakerWithNoPlayerIsNotFed() {
		bookshelf(2);
		bookshelf(4);
		cable(2, 1, 4, 0);
		assertEquals(List.of(), SignalFlow.from(graph, at(2)).fed());
	}

	@Test
	void aPassiveTopOnThePlayerHasNoAmp() {
		player(0);
		top(2);
		cable(0, 0, 2, 0);
		assertEquals(List.of(), flow().fed());
		assertEquals(Mute.NO_AMP, flow().mute(at(2)));
	}

	@Test
	void aPassiveTopBehindAnAmpSounds() {
		topBehindAmp(AmpSettings.DEFAULT);
		assertEquals(List.of(fed(4, 0, 1, 0.0, out(2, 2))), flow().fed());
		assertEquals(Mute.NONE, flow().mute(at(4)));
	}

	@Test
	void anActiveSpeakerOnAnAmpIsMuted() {
		player(0);
		amp(2, AmpSettings.DEFAULT);
		bookshelf(4);
		cable(0, 0, 2, 0);
		cable(2, 2, 4, 0);
		assertEquals(Mute.ON_AMP, flow().mute(at(4)));
	}

	@Test
	void aSwitchedOffAmpMutesItsSpeakers() {
		topBehindAmp(AmpSettings.DEFAULT.withOn(false));
		assertEquals(List.of(), flow().fed());
		assertEquals(Mute.AMP_OFF, flow().mute(at(4)));
	}

	@Test
	void aSwitchedOffPlayerFeedsNothing() {
		topBehindAmp(AmpSettings.DEFAULT);
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, false));
		assertEquals(List.of(), flow().fed());
		assertEquals(Mute.PLAYER_OFF, flow().mute(at(4)));
		assertEquals(Set.of(), flow().ampsWithSignal(0));
	}

	@Test
	void stereoKeepsTheSides() {
		twoChannels(AmpSettings.DEFAULT);
		assertEquals(List.of(at(4)), flow().output(0));
		assertEquals(List.of(at(6)), flow().output(1));
	}

	@Test
	void parallelSendsInputAToBothOutputs() {
		twoChannels(AmpSettings.DEFAULT.withMode(0, AmpMode.PARALLEL).withGain(1, -6));
		assertEquals(List.of(fed(4, 0, 1, 0.0, out(2, 2)), fed(6, 0, 1, -6.0, out(2, 3))), flow().fed());
	}

	@Test
	void bridgedUsesOutputAOnly() {
		twoChannels(AmpSettings.DEFAULT.withMode(0, AmpMode.BRIDGED));
		assertEquals(List.of(at(4)), flow().speakers());
		assertEquals(Mute.NO_PLAYER, flow().mute(at(6)));
	}

	@Test
	void theGainFollowsTheChain() {
		topBehindAmp(AmpSettings.DEFAULT.withGain(0, -6));
		top(6);
		cable(4, 1, 6, 0);
		assertEquals(List.of(fed(4, 0, 1, -6.0, out(2, 2)), fed(6, 0, 2, -6.0, out(2, 2))), flow().fed());
	}

	@Test
	void theStepIgnoresAmps() {
		player(0);
		bookshelf(2);
		amp(4, AmpSettings.DEFAULT);
		top(6);
		cable(0, 0, 2, 0);
		cable(2, 1, 4, 0);
		cable(4, 2, 6, 0);
		assertEquals(List.of(fed(2, 0, 1, 0.0, out(0, 0)), fed(6, 0, 2, 0.0, out(4, 2))), flow().fed());
	}

	@Test
	void aSubBehindAnAmpSounds() {
		player(0);
		amp(2, AmpSettings.DEFAULT);
		store.putDevice(at(4), Device.speaker(SpeakerKind.RUBBER_SUB, Facing4.NORTH));
		cable(0, 0, 2, 0);
		cable(2, 2, 4, 0);
		assertEquals(List.of(at(4)), flow().output(0));
	}

	@Test
	void fedTwiceWinsOverOtherReasons() {
		player(0);
		top(2);
		top(4);
		cable(0, 0, 2, 0);
		cable(2, 1, 4, 0);
		cable(4, 1, 0, 1);
		assertEquals(Mute.FED_TWICE, flow().mute(at(2)));
		assertEquals(Mute.FED_TWICE, flow().mute(at(4)));
	}

	@Test
	void anOffGainStillSounds() {
		topBehindAmp(AmpSettings.DEFAULT.withGain(0, AmpSettings.GAIN_OFF));
		assertEquals(Double.NEGATIVE_INFINITY, flow().fed().get(0).gainDb());
	}

	@Test
	void theAmpInputLightsItsSignal() {
		topBehindAmp(AmpSettings.DEFAULT);
		assertEquals(Set.of(at(2)), flow().ampsWithSignal(0));
		assertEquals(Set.of(), flow().ampsWithSignal(1));
	}

	@Test
	void powerIntoAnAmpInputStops() {
		topBehindAmp(AmpSettings.DEFAULT);
		amp(6, AmpSettings.DEFAULT);
		top(8);
		cable(4, 1, 6, 0);
		cable(6, 2, 8, 0);
		assertEquals(Mute.NO_PLAYER, flow().mute(at(8)));
		assertEquals(Set.of(at(2)), flow().ampsWithSignal(0));
	}

	@Test
	void muteIdsAreSnakeCase() {
		assertEquals("no_amp", Mute.NO_AMP.id());
		assertEquals("fed_twice", Mute.FED_TWICE.id());
	}

	@Test
	void ampInputKeepsThePlayerOutputThatFeedsIt() {
		player(0);
		amp(2, AmpSettings.DEFAULT);
		cable(0, 0, 2, 0);
		cable(0, 1, 2, 1);
		assertEquals(OptionalInt.of(0), flow().playerOutput(new SocketRef(at(2), 0)));
		assertEquals(OptionalInt.of(1), flow().playerOutput(new SocketRef(at(2), 1)));
		assertEquals(OptionalInt.empty(), flow().playerOutput(new SocketRef(at(2), 2)));
	}
}
