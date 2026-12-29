package com.ravecraft.mod.core.cable.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.GraphFixture;
import com.ravecraft.mod.core.dsp.Limiter;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorPreset;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.processor.ProcessorSource;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;

/** The signal through a system processor: player at 0, processor at 2, amps at 4 and 8, tops at 6. */
class SignalFlowProcessorTest {
	private static final DevicePos PLAYER = at(0);
	private static final DevicePos PROCESSOR = at(2);
	private static final int IN_A = 0;
	private static final int IN_B = 1;
	private static final int OUT_1 = 2;
	private static final int OUT_2 = 3;
	private static final int OUT_3 = 4;
	private static final int OUT_4 = 5;
	private final CableGraph graph = new CableGraph();
	private final GraphFixture store = new GraphFixture(graph);

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private void cable(int x0, int s0, int x1, int s1) {
		store.plugSegment(new Segment(new SocketRef(at(x0), s0), new SocketRef(at(x1), s1), Segment.NO_COLOR));
	}

	/** Output 1 changed by {@code change}, the others at their defaults. */
	private void processor(UnaryOperator<ProcessorOutput> change) {
		ProcessorSettings settings = ProcessorSettings.DEFAULT.with(0, change.apply(ProcessorSettings.DEFAULT.output(0)));
		store.putDevice(PROCESSOR, Device.processor(Facing4.NORTH, settings));
	}

	/** The player's left output into input A, processor output {@code out} into an amp at 4, a top at 6 on its output A. */
	private Flow topBehind(int out, UnaryOperator<ProcessorOutput> change, AmpSettings amp) {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		processor(change);
		store.putDevice(at(4), Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, amp));
		store.putDevice(at(6), Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
		cable(0, 0, 2, IN_A);
		cable(2, out, 4, 0);
		cable(4, 2, 6, 0);
		return SignalFlow.from(graph, PLAYER);
	}

	private Fed top(Flow flow) {
		List<Fed> fed = flow.fed();
		assertEquals(List.of(at(6)), fed.stream().map(Fed::pos).toList());
		return fed.get(0);
	}

	@Test
	void topBehindProcessorGetsItsBand() {
		Fed fed = top(topBehind(OUT_1, output -> output.with(ProcessorPreset.TOPS), AmpSettings.DEFAULT));
		assertEquals(100, fed.band().lowCutHz());
		assertEquals(0, fed.band().output());
		assertEquals(PROCESSOR, fed.band().processor());
	}

	@Test
	void mutedOutputSilencesWithReason() {
		Flow flow = topBehind(OUT_1, output -> output.withMuted(true), AmpSettings.DEFAULT);
		assertEquals(Mute.PROCESSOR_MUTED, flow.mute(at(6)));
	}

	@Test
	void outputWithoutItsSourceStaysSilent() {
		assertEquals(List.of(), topBehind(OUT_2, UnaryOperator.identity(), AmpSettings.DEFAULT).fed());
	}

	@Test
	void bothSourceMarksMono() {
		assertTrue(top(topBehind(OUT_1, output -> output.withSource(ProcessorSource.BOTH), AmpSettings.DEFAULT)).band().mono());
	}

	@Test
	void gainAddsToTheSignal() {
		assertEquals(-9, top(topBehind(OUT_1, output -> output.withGain(-6), AmpSettings.DEFAULT.withGain(0, -3))).gainDb(), 1e-9);
	}

	@Test
	void theLimiterLeavesTheGainToTheClient() {
		Flow flow = topBehind(OUT_1, output -> output.withLimiter(Limiter.DEFAULT.withOn(true).withThreshold(-10)),
				AmpSettings.DEFAULT.withGain(0, -3));
		assertEquals(-3, top(flow).gainDb(), 1e-9);
	}

	@Test
	void turningTheLimiterOnChangesNoGain() {
		UnaryOperator<ProcessorOutput> on = output -> output.withGain(-6)
				.withLimiter(Limiter.DEFAULT.withOn(true).withThreshold(-20));
		Fed limited = top(topBehind(OUT_1, on, AmpSettings.DEFAULT));
		Fed free = top(topBehind(OUT_1, output -> output.withGain(-6), AmpSettings.DEFAULT));
		assertEquals(free.gainDb(), limited.gainDb(), 1e-9);
		assertEquals(free.band().gainDb(), limited.band().gainDb(), 1e-9);
	}

	@Test
	void aMutedOutputFeedsNoAmpInput() {
		Flow flow = topBehind(OUT_1, output -> output.withMuted(true), AmpSettings.DEFAULT);
		assertFalse(flow.ampInputs().containsKey(new SocketRef(at(4), 0)));
	}

	@Test
	void aMutedOutputFeedsNoInputOfTheNextProcessor() {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		processor(output -> output.withMuted(true));
		store.putDevice(at(4), Device.processor(Facing4.NORTH, ProcessorSettings.DEFAULT));
		cable(0, 0, 2, IN_A);
		cable(2, OUT_1, 4, IN_A);
		Flow flow = SignalFlow.from(graph, PLAYER);
		assertTrue(flow.ampInputs().containsKey(new SocketRef(PROCESSOR, IN_A)));
		assertFalse(flow.ampInputs().containsKey(new SocketRef(at(4), IN_A)));
	}

	@Test
	void anAmpAfterTheProcessorLeavesTheGainAtItsOutput() {
		UnaryOperator<ProcessorOutput> change = output -> output.withGain(-6)
				.withLimiter(Limiter.DEFAULT.withOn(true).withThreshold(-10));
		assertEquals(-6, top(topBehind(OUT_1, change, AmpSettings.DEFAULT.withGain(0, -12))).band().gainDb(), 1e-9);
	}

	@Test
	void loopThroughProcessorIsSilenced() {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		processor(UnaryOperator.identity());
		store.putDevice(at(4), Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT));
		store.putDevice(at(6), Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
		cable(0, 0, 2, IN_A);
		cable(2, OUT_1, 2, IN_B);
		cable(2, OUT_3, 4, 0);
		cable(4, 2, 6, 0);
		Flow flow = SignalFlow.from(graph, PLAYER);
		assertTrue(flow.loop());
		assertEquals(Mute.LOOP, flow.mute(at(6)));
	}

	@Test
	void aLoopSilencesEveryOutputOfTheProcessor() {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		processor(UnaryOperator.identity());
		for (int x = 10; x <= 16; x += 2) {
			store.putDevice(at(x), Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH));
		}
		cable(0, 0, 2, IN_A);
		cable(2, OUT_1, 10, 0);
		cable(10, 1, 2, IN_B);
		cable(2, OUT_2, 12, 0);
		cable(2, OUT_3, 14, 0);
		cable(2, OUT_4, 16, 0);
		Flow flow = SignalFlow.from(graph, PLAYER);
		assertTrue(flow.loop());
		assertEquals(List.of(), flow.fed());
		for (int x = 10; x <= 16; x += 2) {
			assertEquals(Mute.LOOP, flow.mute(at(x)), "speaker at " + x);
		}
	}

	@Test
	void aLoopLeavesASpeakerOutsideItAlone() {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		processor(UnaryOperator.identity());
		store.putDevice(at(10), Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH));
		DevicePos other = at(20);
		store.putDevice(other, Device.player(Facing4.NORTH, true));
		store.putDevice(at(22), Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH));
		cable(0, 0, 2, IN_A);
		cable(2, OUT_1, 10, 0);
		cable(10, 1, 2, IN_B);
		cable(20, 0, 22, 0);
		assertEquals(Mute.NO_PLAYER, SignalFlow.from(graph, PLAYER).mute(at(22)));
		assertEquals(Mute.NONE, SignalFlow.from(graph, other).mute(at(22)));
	}

	@Test
	void oneSpeakerThroughTwoOutputsIsFedTwice() {
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		processor(UnaryOperator.identity());
		store.putDevice(at(4), Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT));
		store.putDevice(at(8), Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT));
		store.putDevice(at(6), Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
		cable(0, 0, 2, IN_A);
		cable(0, 1, 2, IN_B);
		cable(2, OUT_1, 4, 0);
		cable(2, OUT_2, 8, 0);
		cable(4, 2, 6, 0);
		cable(8, 2, 6, 1);
		assertEquals(Mute.FED_TWICE, SignalFlow.from(graph, PLAYER).mute(at(6)));
	}
}
