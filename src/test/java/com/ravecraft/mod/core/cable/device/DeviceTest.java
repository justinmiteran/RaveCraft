package com.ravecraft.mod.core.cable.device;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class DeviceTest {
	@Test
	void aPlayerHasTwoSocketsAndNoKind() {
		Device player = Device.player(Facing4.SOUTH, true);
		assertTrue(player.isPlayer());
		assertEquals(Optional.empty(), player.kind());
		assertEquals(2, player.plan().size());
		assertTrue(player.powered());
		assertFalse(player.withPowered(false).powered());
	}

	@Test
	void aSpeakerHasTwoSocketsAndIsNeverPowered() {
		Device top = Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.WEST);
		assertFalse(top.isPlayer());
		assertEquals(Optional.of(SpeakerKind.RUBBER_TOP), top.kind());
		assertEquals(Facing4.WEST, top.facing());
		assertEquals(2, top.plan().size());
		assertSame(top, top.withPowered(true));
		assertFalse(top.powered());
	}

	@Test
	void anAmpHasFourSockets() {
		Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT);
		assertEquals(4, amp.plan().size());
		assertInstanceOf(Device.Amplifier.class, amp);
		assertFalse(amp.isPlayer());
		assertEquals(Optional.empty(), amp.kind());
		assertTrue(amp.powered());
		assertFalse(amp.withPowered(false).powered());
	}

	@Test
	void onlyPaTopsAndSubsArePassive() {
		assertEquals(Set.of(SpeakerKind.RUBBER_TOP, SpeakerKind.RUBBER_SUB, SpeakerKind.MOLDED_TOP,
				SpeakerKind.MOLDED_SUB, SpeakerKind.LINE_ARRAY, SpeakerKind.FESTIVAL_SUB,
				SpeakerKind.RAVE_SUB, SpeakerKind.RAVE_MID, SpeakerKind.RAVE_HIGH),
				EnumSet.allOf(SpeakerKind.class).stream().filter(SpeakerKind::passive).collect(Collectors.toSet()));
	}

	@Test
	void aDeviceIsOnlyOfItsOwnModel() {
		Device mixer = Device.mixer(MixerModel.DIGITAL, Facing4.NORTH);
		assertTrue(mixer.isMixer(MixerModel.DIGITAL));
		assertFalse(mixer.isMixer(MixerModel.ANALOG));
		assertFalse(mixer.isAmplifier(AmpModel.COMPACT));
		Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT);
		assertTrue(amp.isAmplifier(AmpModel.COMPACT));
		assertFalse(amp.isAmplifier(AmpModel.TOURING));
		assertFalse(amp.isSpeaker(SpeakerKind.TOWER));
		Device tower = Device.speaker(SpeakerKind.TOWER, Facing4.NORTH);
		assertTrue(tower.isSpeaker(SpeakerKind.TOWER));
		assertFalse(tower.isSpeaker(SpeakerKind.BOOKSHELF));
	}

	@Test
	void aPlaceStaysWithinTheColumn() {
		assertEquals(Device.speaker(SpeakerKind.LINE_ARRAY, Facing4.NORTH, 8),
				Device.speaker(SpeakerKind.LINE_ARRAY, Facing4.NORTH, 12));
		assertEquals(Device.speaker(SpeakerKind.LINE_ARRAY, Facing4.NORTH),
				Device.speaker(SpeakerKind.LINE_ARRAY, Facing4.NORTH, -1));
	}
}
