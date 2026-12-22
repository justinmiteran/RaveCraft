package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MixerModelTest {
	@Test
	void masterBlockHasOnlyItsLeftVoie() {
		MixerModel analog = MixerModel.ANALOG;
		assertEquals(7, analog.sockets());
		assertEquals(4, analog.auxSocket(0));
		assertEquals(5, analog.masterLeft());
		assertTrue(analog.isInput(3));
		assertFalse(analog.isInput(4));
		assertTrue(analog.active(2, false));
		assertFalse(analog.active(2, true));
		assertFalse(analog.active(3, true));
		assertTrue(analog.active(5, true));
		assertFalse(analog.active(5, false));
		assertTrue(analog.active(4, true));
	}

	@Test
	void aTableHasTwoVoiesPerBlockLessTheMastersRight() {
		assertEquals(1, MixerModel.ANALOG.tableVoies(1));
		assertEquals(3, MixerModel.ANALOG.tableVoies(2));
		assertEquals(15, MixerModel.ANALOG.tableVoies(8));
	}

	@Test
	void aMixerIsAlwaysOnAndHasNoKind() {
		Device mixer = Device.mixer(MixerModel.ANALOG, Facing4.NORTH);
		assertTrue(mixer.isMixer());
		assertTrue(mixer.powered());
		assertEquals(mixer, mixer.withPowered(false));
		assertEquals(Device.MAX_SOCKETS, mixer.sockets());
		assertTrue(mixer.kind().isEmpty());
	}
}
