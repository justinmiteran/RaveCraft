package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SocketSpotsTest {
	private static final DevicePos POS = new DevicePos(10, 64, -3);

	@ParameterizedTest
	@CsvSource({"RUBBER_TOP, 5.5, 10.5, 7.5, 14", "RUBBER_SUB, 5.5, 10.5, 7.5, 16", "MOLDED_TOP, 5.5, 10.5, 7.5, 14",
			"MOLDED_SUB, 5.5, 10.5, 9.5, 16"})
	void speakersFacingNorth(SpeakerKind kind, double x0, double x1, double y, double z) {
		check(Optional.of(kind), x0, x1, y, z);
	}

	@Test
	void playerFacingNorth() {
		check(Optional.empty(), 4.5, 11.5, 2.5, 15);
	}

	private static void check(Optional<SpeakerKind> kind, double x0, double x1, double y, double z) {
		Device device = new Device(kind, Facing4.NORTH, false);
		assertEquals(new Vec(10 + x0 / 16, 64 + y / 16, -3 + z / 16), SocketSpots.of(device, POS, 0));
		assertEquals(new Vec(10 + x1 / 16, 64 + y / 16, -3 + z / 16), SocketSpots.of(device, POS, 1));
	}

	@Test
	void turnsWithTheDevice() {
		Device south = new Device(Optional.empty(), Facing4.SOUTH, false);
		assertEquals(new Vec(10 + 11.5 / 16, 64 + 2.5 / 16, -3 + 1.0 / 16), SocketSpots.of(south, POS, 0));
		Device east = new Device(Optional.empty(), Facing4.EAST, false);
		assertEquals(new Vec(10 + 1.0 / 16, 64 + 2.5 / 16, -3 + 4.5 / 16), SocketSpots.of(east, POS, 0));
	}

	@Test
	void aimsWithinTwoAndAHalfPixels() {
		Device device = new Device(Optional.of(SpeakerKind.RUBBER_TOP), Facing4.NORTH, false);
		Vec socket = SocketSpots.of(device, POS, 1);
		assertEquals(OptionalInt.of(1), SocketSpots.aimed(device, POS, new Vec(socket.x() + 2 / 16.0, socket.y(), socket.z())));
		assertEquals(OptionalInt.empty(), SocketSpots.aimed(device, POS, new Vec(socket.x() + 3 / 16.0, socket.y(), socket.z())));
	}
}
