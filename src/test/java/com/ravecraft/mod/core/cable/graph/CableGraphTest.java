package com.ravecraft.mod.core.cable.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.ClipLoss;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CableGraphTest {
	static final CableLimits LIMITS = new CableLimits(12, 3, Segment.MAX_CLIPS);
	final CableGraph graph = new CableGraph();

	static Device speaker() {
		return Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH);
	}

	static Device player() {
		return Device.player(Facing4.NORTH, true);
	}

	static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	static CableEnd end(int x, int socket, Device device) {
		return new CableEnd(new SocketRef(at(x), socket), device);
	}

	ConnectResult link(int x0, int s0, Device d0, int x1, int s1, Device d1) {
		return graph.connect(end(x0, s0, d0), end(x1, s1, d1), Segment.NO_COLOR, LIMITS);
	}

	/** Player at 0, tops at 2 and 4 on its output 0. */
	void chain() {
		link(0, 0, player(), 2, 0, speaker());
		link(2, 1, speaker(), 4, 0, speaker());
	}

	static Clip clipAt(int hostX, double x, ClipFace face) {
		return new Clip(new DevicePos(hostX, 0, 1), face, new Vec(x, 0.5, 0.5));
	}

	ConnectResult linkClipped(int x0, int x1, List<Clip> clips) {
		return graph.connect(end(x0, 0, speaker()), end(x1, 0, speaker()), Segment.NO_COLOR, clips, LIMITS);
	}

	@Test
	void aClipLetsACableReachTwiceAsFar() {
		assertEquals(ConnectResult.CONNECTED, linkClipped(0, 20, List.of(clipAt(10, 10.5, ClipFace.UP))));
	}

	@Test
	void aSpanOverTheLimitIsRefused() {
		assertEquals(ConnectResult.TOO_FAR, linkClipped(0, 20, List.of(clipAt(13, 13.5, ClipFace.UP))));
		assertTrue(graph.all().isEmpty());
	}

	@Test
	void losingAClipTightensWhenTheSpanFits() {
		linkClipped(0, 10, List.of(clipAt(5, 5.5, ClipFace.UP)));
		assertEquals(Set.of(new DevicePos(5, 0, 1)), graph.clips().hosts());
		List<ClipLoss> losses = graph.clips().loseAt(new DevicePos(5, 0, 1), face -> true, LIMITS);
		assertEquals(1, losses.size());
		assertEquals(1, losses.get(0).dropped());
		assertEquals(List.of(at(0), at(10)), losses.get(0).ends());
		assertEquals(List.of(), graph.at(new SocketRef(at(0), 0)).orElseThrow().clips());
		assertTrue(graph.clips().hosts().isEmpty());
	}

	@Test
	void losingAClipUnplugsWhenTheSpanIsTooLong() {
		linkClipped(0, 20, List.of(clipAt(10, 10.5, ClipFace.UP)));
		List<ClipLoss> losses = graph.clips().loseAt(new DevicePos(10, 0, 1), face -> true, LIMITS);
		assertEquals(1, losses.size());
		assertEquals(2, losses.get(0).dropped());
		assertEquals(Optional.empty(), graph.at(new SocketRef(at(0), 0)));
		assertEquals(Optional.empty(), graph.device(at(0)));
		assertEquals(Optional.empty(), graph.device(at(20)));
		assertTrue(graph.clips().hosts().isEmpty());
	}

	@Test
	void twoCablesClippedToOneBlockAreJudgedApart() {
		DevicePos host = new DevicePos(10, 0, 1);
		linkClipped(0, 20, List.of(clipAt(10, 10.5, ClipFace.UP)));
		graph.connect(end(8, 0, speaker()), end(14, 0, speaker()), Segment.NO_COLOR,
				List.of(clipAt(10, 10.5, ClipFace.UP)), LIMITS);
		List<ClipLoss> losses = graph.clips().loseAt(host, face -> true, LIMITS);
		assertEquals(2, losses.size());
		assertEquals(1, losses.stream().filter(loss -> loss.dropped() == 1).count());
		assertEquals(1, losses.stream().filter(loss -> loss.dropped() == 2).count());
	}

	@Test
	void onlyClipsOnLostFacesAreRemoved() {
		DevicePos host = new DevicePos(10, 0, 1);
		linkClipped(0, 20, List.of(clipAt(10, 10.5, ClipFace.UP), clipAt(10, 10.6, ClipFace.NORTH)));
		List<ClipLoss> losses = graph.clips().loseAt(host, face -> face == ClipFace.NORTH, LIMITS);
		assertEquals(1, losses.get(0).dropped());
		assertEquals(List.of(ClipFace.UP),
				graph.at(new SocketRef(at(0), 0)).orElseThrow().clips().stream().map(Clip::face).toList());
		assertEquals(Set.of(host), graph.clips().hosts());
	}

	@Test
	void clipsFromReadsBackwardsFromB() {
		Clip first = clipAt(1, 1.5, ClipFace.UP);
		Clip second = clipAt(2, 2.5, ClipFace.UP);
		SocketRef a = new SocketRef(at(0), 0);
		SocketRef b = new SocketRef(at(4), 0);
		Segment segment = new Segment(a, b, Segment.NO_COLOR, List.of(first, second));
		assertEquals(List.of(first, second), segment.clipsFrom(a));
		assertEquals(List.of(second, first), segment.clipsFrom(b));
	}

	@Test
	void moreThan32ClipsAreRejected() {
		List<Clip> clips = Collections.nCopies(Segment.MAX_CLIPS + 1, clipAt(1, 1.5, ClipFace.UP));
		SocketRef a = new SocketRef(at(0), 0);
		SocketRef b = new SocketRef(at(4), 0);
		assertThrows(IllegalArgumentException.class, () -> new Segment(a, b, Segment.NO_COLOR, clips));
	}

	@Test
	void ordersTheSpeakersOfAnOutput() {
		chain();
		assertEquals(List.of(at(2), at(4)), new Signals(graph).flow(at(0)).output(0));
		assertEquals(List.of(), new Signals(graph).flow(at(0)).output(1));
		assertEquals(Optional.of(at(0)), graph.systems().playerOf(at(4)));
	}

	@Test
	void aSystemIsEveryLinkedDeviceWhateverTheWay() {
		chain();
		link(4, 1, speaker(), 6, 1, speaker());
		assertEquals(Set.of(at(0), at(2), at(4), at(6)), graph.systems().system(at(6)));
	}

	@Test
	void aChainBuiltBackwardsReadsFromThePlayer() {
		link(4, 1, speaker(), 2, 0, speaker());
		link(2, 1, speaker(), 0, 1, player());
		assertEquals(List.of(at(2), at(4)), new Signals(graph).flow(at(0)).output(1));
	}

	@Test
	void twelveBlocksAreReachedNotThirteen() {
		assertEquals(ConnectResult.CONNECTED, link(0, 0, speaker(), 12, 0, speaker()));
		assertEquals(ConnectResult.TOO_FAR, link(0, 1, speaker(), -13, 1, speaker()));
	}

	@Test
	void aTakenSocketIsRefused() {
		chain();
		assertEquals(ConnectResult.NO_FREE_SOCKET, link(0, 0, player(), 6, 0, speaker()));
	}

	@Test
	void aLoopIsAllowed() {
		chain();
		assertEquals(ConnectResult.CONNECTED, link(4, 1, speaker(), 0, 1, player()));
	}

	@Test
	void aCableToItselfIsRefused() {
		assertEquals(ConnectResult.SAME_DEVICE, link(6, 0, speaker(), 6, 1, speaker()));
	}

	@Test
	void closingALoopCountsTheSystemOnce() {
		chain();
		CableLimits twoSpeakers = new CableLimits(LIMITS.maxLength(), 2, LIMITS.maxClips());
		assertEquals(ConnectResult.CONNECTED,
				graph.connect(end(4, 1, speaker()), end(0, 1, player()), Segment.NO_COLOR, twoSpeakers));
	}

	@Test
	void ampsAreOutsideTheSpeakerLimit() {
		Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT);
		link(0, 0, player(), 2, 0, amp);
		link(2, 2, amp, 4, 0, speaker());
		link(4, 1, speaker(), 6, 0, speaker());
		assertEquals(ConnectResult.CONNECTED, link(6, 1, speaker(), 8, 0, speaker()));
	}

	@Test
	void anAmpListsItsOutputCables() {
		Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT);
		link(0, 0, player(), 2, 0, amp);
		link(2, 2, amp, 4, 0, speaker());
		link(2, 3, amp, 6, 0, speaker());
		assertEquals(3, graph.segments(at(2)).size());
		assertEquals(3, graph.moves().remove(at(2)).drops().size(), "breaking it drops its output cables too");
	}

	@Test
	void anAmpOffersItsFourSockets() {
		Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT);
		link(0, 0, player(), 2, 0, amp);
		link(0, 1, player(), 2, 1, amp);
		assertEquals(OptionalInt.of(2), graph.freeSocket(at(2)));
	}

	@Test
	void updatingADeviceReplacesItsSettings() {
		Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT);
		link(0, 0, player(), 2, 0, amp);
		Device quieter = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH,
				new AmpSettings(true, List.of(AmpMode.STEREO), List.of(-6, -6)));
		assertTrue(graph.update(at(2), quieter));
		assertEquals(Optional.of(quieter), graph.device(at(2)));
		assertFalse(graph.update(at(2), quieter));
		assertFalse(graph.update(at(9), quieter));
	}

	@Test
	void aSecondPlayerIsRefused() {
		chain();
		assertEquals(ConnectResult.TWO_PLAYERS, link(4, 1, speaker(), 6, 0, player()));
	}

	@Test
	void twoPlayersJoinThroughAMixer() {
		Device mixer = Device.mixer(MixerModel.ANALOG, Facing4.NORTH);
		assertEquals(ConnectResult.CONNECTED, link(0, 0, player(), 2, 0, mixer));
		assertEquals(ConnectResult.CONNECTED, link(4, 0, player(), 2, 1, mixer));
	}

	@Test
	void twoPlayersThroughAMixerMayFeedItsSpeakers() {
		Device mixer = Device.mixer(MixerModel.ANALOG, Facing4.NORTH);
		link(0, 0, player(), 2, 0, mixer);
		link(2, 5, mixer, 6, 0, speaker());
		assertEquals(ConnectResult.CONNECTED, link(4, 0, player(), 2, 1, mixer));
	}

	@Test
	void aSecondPlayerMayNotBypassTheMixer() {
		Device mixer = Device.mixer(MixerModel.ANALOG, Facing4.NORTH);
		link(0, 0, player(), 2, 0, mixer);
		link(2, 5, mixer, 6, 0, speaker());
		assertEquals(ConnectResult.TWO_PLAYERS, link(10, 0, player(), 6, 1, speaker()));
	}

	@Test
	void twoPlayersWithoutAMixerStillRefused() {
		link(0, 0, player(), 2, 0, speaker());
		assertEquals(ConnectResult.TWO_PLAYERS, link(4, 0, player(), 2, 1, speaker()));
	}

	@Test
	void theAmplifiersOfTwoTablesMayNotShareASpeaker() {
		Device mixer = Device.mixer(MixerModel.ANALOG, Facing4.NORTH);
		Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT);
		assertEquals(ConnectResult.CONNECTED, link(0, 0, player(), 2, 0, mixer));
		assertEquals(ConnectResult.CONNECTED, link(2, 5, mixer, 4, 0, amp));
		assertEquals(ConnectResult.CONNECTED, link(4, SocketPlan.AMPLIFIER.socket(Port.AMP_OUT, 0, Side.NONE), amp, 6, 0, speaker()));
		assertEquals(ConnectResult.CONNECTED, link(12, 0, player(), 10, 0, mixer));
		assertEquals(ConnectResult.CONNECTED, link(10, 5, mixer, 8, 0, amp));
		assertEquals(ConnectResult.TWO_PLAYERS, link(8, SocketPlan.AMPLIFIER.socket(Port.AMP_OUT, 0, Side.NONE), amp, 6, 1, speaker()));
	}

	@Test
	void twoOutputsMayNotBeLinked() {
		Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT);
		int ampOut = SocketPlan.AMPLIFIER.socket(Port.AMP_OUT, 0, Side.NONE);
		assertEquals(ConnectResult.TWO_OUTPUTS, link(0, 0, player(), 2, ampOut, amp));
		assertTrue(graph.all().isEmpty());
	}

	@Test
	void twoInputsMayNotBeLinked() {
		Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT);
		Device mixer = Device.mixer(MixerModel.ANALOG, Facing4.NORTH);
		int ampIn = SocketPlan.AMPLIFIER.socket(Port.AMP_IN, 0, Side.NONE);
		assertEquals(ConnectResult.TWO_INPUTS, link(0, ampIn, amp, 2, 0, mixer));
	}

	@Test
	void aSpeakerLinksEitherWay() {
		Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT);
		int ampIn = SocketPlan.AMPLIFIER.socket(Port.AMP_IN, 0, Side.NONE);
		assertEquals(ConnectResult.CONNECTED, link(0, ampIn, amp, 2, 0, speaker()));
		assertEquals(ConnectResult.CONNECTED, link(2, 1, speaker(), 4, 0, speaker()));
	}

	@Test
	void theLimitCountsBothOutputs() {
		chain();
		assertEquals(ConnectResult.CONNECTED, link(0, 1, player(), -2, 0, speaker()));
		assertEquals(ConnectResult.TOO_MANY, link(-2, 1, speaker(), -4, 0, speaker()));
	}

	@Test
	void aRefusalChangesNothing() {
		chain();
		link(4, 1, speaker(), 6, 0, player());
		assertEquals(Optional.empty(), graph.device(at(6)));
		assertEquals(2, graph.all().size());
	}

	@Test
	void unpluggingReturnsTheSegmentAndForgetsLoneDevices() {
		chain();
		Segment cut = graph.disconnect(new SocketRef(at(4), 0)).orElseThrow();
		assertEquals(new SocketRef(at(2), 1), cut.other(new SocketRef(at(4), 0)));
		assertEquals(Optional.empty(), graph.device(at(4)));
		assertEquals(Optional.empty(), graph.disconnect(new SocketRef(at(4), 0)));
	}
}
