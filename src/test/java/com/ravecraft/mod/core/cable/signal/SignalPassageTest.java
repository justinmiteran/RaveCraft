package com.ravecraft.mod.core.cable.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.GraphFixture;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import org.junit.jupiter.api.Test;

class SignalPassageTest {
	private static final DevicePos HERE = new DevicePos(2, 0, 0);
	private final CableGraph graph = new CableGraph();
	private final GraphFixture store = new GraphFixture(graph);

	private SignalPassage line(int socket) {
		return SignalPassage.of(graph, new SocketRef(HERE, socket), false);
	}

	private SignalPassage power(int socket) {
		return SignalPassage.of(graph, new SocketRef(HERE, socket), true);
	}

	@Test
	void aSpeakerTakesBothSignalsAndPassesThemOn() {
		store.putDevice(HERE, Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH));
		assertEquals(new SignalPassage.Sounded(new SocketRef(HERE, 1)), line(0));
		assertEquals(new SignalPassage.Sounded(new SocketRef(HERE, 0)), power(1));
	}

	@Test
	void anUnknownDeviceIsASpeaker() {
		assertEquals(new SignalPassage.Sounded(new SocketRef(HERE, 1)), line(0));
		assertEquals(new SignalPassage.Sounded(new SocketRef(HERE, 1)), power(0));
	}

	@Test
	void aPlayerStopsEverything() {
		store.putDevice(HERE, Device.player(Facing4.NORTH, true));
		assertEquals(SignalPassage.STOPPED, line(0));
		assertEquals(SignalPassage.STOPPED, power(0));
	}

	@Test
	void anAmplifierTakesALineSignalOnItsInputsOnly() {
		store.putDevice(HERE, Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT));
		SignalPassage.Amplified amplified = assertInstanceOf(SignalPassage.Amplified.class, line(0));
		assertEquals(new SocketRef(HERE, Device.Amplifier.OUTPUT_A), amplified.channels().getFirst().output());
		assertEquals(SignalPassage.STOPPED, power(0));
		assertEquals(SignalPassage.STOPPED, line(Device.Amplifier.OUTPUT_A));
	}

	@Test
	void aMixerTakesALineSignalOnAnActiveVoieOnly() {
		store.putDevice(HERE, Device.mixer(MixerModel.ANALOG, Facing4.NORTH));
		assertEquals(HERE, assertInstanceOf(SignalPassage.Mixed.class, line(0)).route().master());
		assertEquals(SignalPassage.STOPPED, power(0));
		assertEquals(SignalPassage.STOPPED, line(MixerModel.ANALOG.masterLeft()));
	}
}
