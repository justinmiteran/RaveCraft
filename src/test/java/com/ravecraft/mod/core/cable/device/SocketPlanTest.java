package com.ravecraft.mod.core.cable.device;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import org.junit.jupiter.api.Test;

class SocketPlanTest {
	private static final SocketRole PLAYER_L = new SocketRole(Port.PLAYER_OUT, 0, Side.LEFT);
	private static final SocketRole PLAYER_R = new SocketRole(Port.PLAYER_OUT, 0, Side.RIGHT);

	@Test
	void thePlayerHasALeftThenARightOutput() {
		assertEquals(List.of(PLAYER_L, PLAYER_R), SocketPlan.PLAYER.roles());
	}

	@Test
	void aSpeakerHasTwoLinkedSockets() {
		assertEquals(List.of(new SocketRole(Port.SPEAKER_LINK, 0, Side.LEFT), new SocketRole(Port.SPEAKER_LINK, 0, Side.RIGHT)),
				SocketPlan.SPEAKER.roles());
		assertEquals(Direction.THROUGH, Port.SPEAKER_LINK.direction());
	}

	@Test
	void anAmplifierHasInputsAThenBThenOutputsAThenB() {
		assertEquals(List.of(new SocketRole(Port.AMP_IN, 0, Side.NONE), new SocketRole(Port.AMP_IN, 1, Side.NONE),
				new SocketRole(Port.AMP_OUT, 0, Side.NONE), new SocketRole(Port.AMP_OUT, 1, Side.NONE)), SocketPlan.AMPLIFIER.roles());
		assertEquals(2, SocketPlan.AMPLIFIER.socket(Port.AMP_OUT, 0, Side.NONE));
		assertEquals(3, SocketPlan.AMPLIFIER.socket(Port.AMP_OUT, 1, Side.NONE));
	}

	@Test
	void anAnalogBlockHasTwoVoiesAnAuxAndTheMaster() {
		assertEquals(List.of(voie(0, Side.LEFT), voie(0, Side.RIGHT), voie(1, Side.LEFT), voie(1, Side.RIGHT),
				new SocketRole(Port.AUX_OUT, 0, Side.NONE),
				new SocketRole(Port.MASTER_OUT, 0, Side.LEFT), new SocketRole(Port.MASTER_OUT, 0, Side.RIGHT)),
				MixerModel.ANALOG.plan().roles());
	}

	@Test
	void aDigitalBlockAddsAMatrixAfterTheMaster() {
		List<SocketRole> roles = MixerModel.DIGITAL.plan().roles();
		assertEquals(MixerModel.ANALOG.plan().roles(), roles.subList(0, 7));
		assertEquals(List.of(new SocketRole(Port.MATRIX_OUT, 0, Side.LEFT), new SocketRole(Port.MATRIX_OUT, 0, Side.RIGHT)),
				roles.subList(7, 9));
		assertEquals(List.of(7, 8), MixerModel.DIGITAL.plan().sockets(Port.MATRIX_OUT));
		assertEquals(List.of(), MixerModel.ANALOG.plan().sockets(Port.MATRIX_OUT));
	}

	@Test
	void eachSocketIsFoundBackByItsRole() {
		for (SocketPlan plan : allPlans()) {
			for (int socket = 0; socket < plan.size(); socket++) {
				SocketRole role = plan.role(socket);
				assertEquals(socket, plan.socket(role.port(), role.number(), role.side()), plan + " socket " + socket);
			}
		}
	}

	@Test
	void partnersAreTheOtherSideOfAPair() {
		assertEquals(1, SocketPlan.PLAYER.partner(0).orElseThrow());
		assertEquals(0, SocketPlan.SPEAKER.partner(1).orElseThrow());
		assertEquals(3, MixerModel.ANALOG.plan().partner(2).orElseThrow());
		assertEquals(5, MixerModel.ANALOG.plan().partner(6).orElseThrow());
		assertEquals(true, MixerModel.ANALOG.plan().partner(4).isEmpty());
		assertEquals(true, SocketPlan.AMPLIFIER.partner(0).isEmpty());
		for (SocketPlan plan : allPlans()) {
			for (int socket = 0; socket < plan.size(); socket++) {
				int at = socket;
				plan.partner(socket).ifPresent(other -> assertEquals(at, plan.partner(other).orElseThrow()));
			}
		}
	}

	@Test
	void anUnknownRoleOrSocketFails() {
		assertThrows(IllegalArgumentException.class, () -> SocketPlan.PLAYER.socket(Port.AMP_OUT, 0, Side.NONE));
		assertThrows(IllegalArgumentException.class, () -> SocketPlan.PLAYER.role(2));
	}

	@Test
	void eachDeviceGivesItsPlan() {
		assertEquals(SocketPlan.PLAYER, Device.player(Facing4.NORTH, true).plan());
		assertEquals(SocketPlan.SPEAKER, Device.speaker(SpeakerKind.PORTABLE, Facing4.NORTH).plan());
		assertEquals(SocketPlan.AMPLIFIER, Device.amplifier(AmpModel.values()[0], Facing4.NORTH, AmpSettings.DEFAULT).plan());
		assertEquals(MixerModel.DIGITAL.plan(), Device.mixer(MixerModel.DIGITAL, Facing4.NORTH).plan());
		assertEquals(Device.MAX_SOCKETS, MixerModel.DIGITAL.plan().size());
	}

	private static SocketRole voie(int number, Side side) {
		return new SocketRole(Port.VOIE_IN, number, side);
	}

	private static List<SocketPlan> allPlans() {
		return List.of(SocketPlan.PLAYER, SocketPlan.SPEAKER, SocketPlan.AMPLIFIER, MixerModel.ANALOG.plan(), MixerModel.DIGITAL.plan());
	}
}
