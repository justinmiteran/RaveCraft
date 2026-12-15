package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DeviceTest {
	@Test
	void aPlayerHasTwoSocketsAndNoKind() {
		Device player = Device.player(Facing4.SOUTH, true);
		assertTrue(player.isPlayer());
		assertEquals(Optional.empty(), player.kind());
		assertEquals(2, player.sockets());
		assertTrue(player.powered());
		assertFalse(player.withPowered(false).powered());
	}

	@Test
	void aSpeakerHasTwoSocketsAndIsNeverPowered() {
		Device top = Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.WEST);
		assertFalse(top.isPlayer());
		assertEquals(Optional.of(SpeakerKind.RUBBER_TOP), top.kind());
		assertEquals(Facing4.WEST, top.facing());
		assertEquals(2, top.sockets());
		assertSame(top, top.withPowered(true));
		assertFalse(top.powered());
	}
}
