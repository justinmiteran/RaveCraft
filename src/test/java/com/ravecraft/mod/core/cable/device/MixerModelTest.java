package com.ravecraft.mod.core.cable.device;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MixerModelTest {
	@Test
	void masterBlockHasOnlyItsLeftVoie() {
		MixerModel analog = MixerModel.ANALOG;
		assertEquals(7, analog.plan().size());
		assertEquals(4, analog.plan().socket(Port.AUX_OUT, 0, Side.NONE));
		assertEquals(5, analog.plan().socket(Port.MASTER_OUT, 0, Side.LEFT));
		assertEquals(Port.VOIE_IN, analog.plan().role(3).port());
		assertEquals(Port.AUX_OUT, analog.plan().role(4).port());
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
		assertEquals(Device.MAX_SOCKETS, Device.mixer(MixerModel.DIGITAL, Facing4.NORTH).plan().size());
		assertTrue(mixer.kind().isEmpty());
	}

	@Test
	void aDigitalBlockAddsAMatrixAfterTheMaster() {
		MixerModel digital = MixerModel.DIGITAL;
		assertEquals(9, digital.plan().size());
		assertEquals(4, digital.plan().socket(Port.AUX_OUT, 0, Side.NONE));
		assertEquals(5, digital.plan().socket(Port.MASTER_OUT, 0, Side.LEFT));
		assertEquals(7, digital.plan().socket(Port.MATRIX_OUT, 0, Side.LEFT));
		assertEquals(15, digital.tableVoies(8));
		assertEquals(1, digital.matrices());
		assertEquals(0, MixerModel.ANALOG.matrices());
		assertEquals(2, digital.effects());
		assertEquals(0, MixerModel.ANALOG.effects());
		for (int socket = 0; socket < digital.plan().size(); socket++) {
			boolean voieTwo = socket == 2 || socket == 3;
			boolean masterOut = socket == 5 || socket == 6;
			assertEquals(!voieTwo, digital.active(socket, true), "Master, socket " + socket);
			assertEquals(!masterOut, digital.active(socket, false), "other, socket " + socket);
		}
	}
}
