package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.Pixels;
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
			"MOLDED_SUB, 5.5, 10.5, 9.5, 16", "BOOKSHELF, 10, 6, 4, 13", "TOWER, 10, 6, 6, 12.5",
			"HOME_SUB, 10.5, 5.5, 4.5, 14.5"})
	void speakersFacingNorth(SpeakerKind kind, double x0, double x1, double y, double z) {
		check(new Device(Optional.of(kind), Facing4.NORTH, false), x0, x1, y, z);
	}

	@ParameterizedTest
	@CsvSource({"BOOKSHELF, 2", "TOWER, 2", "HOME_SUB, 3", "RUBBER_TOP, 3", "MOLDED_SUB, 3"})
	void socketsAreAsWideAsTheirTexture(SpeakerKind kind, int width) {
		assertEquals(width, SocketSpots.width(new Device(Optional.of(kind), Facing4.NORTH, false)));
	}

	@Test
	void thePlayerHasWideSockets() {
		assertEquals(3, SocketSpots.width(new Device(Optional.empty(), Facing4.NORTH, false)));
	}

	@Test
	void playerFacingNorth() {
		check(new Device(Optional.empty(), Facing4.NORTH, false), 11.5, 4.5, 2.5, 15);
	}

	private static void check(Device device, double x0, double x1, double y, double z) {
		assertEquals(new Vec(10 + Pixels.of(x0), 64 + Pixels.of(y), -3 + Pixels.of(z)), SocketSpots.of(device, POS, 0));
		assertEquals(new Vec(10 + Pixels.of(x1), 64 + Pixels.of(y), -3 + Pixels.of(z)), SocketSpots.of(device, POS, 1));
	}

	@Test
	void turnsWithTheDevice() {
		Device south = new Device(Optional.empty(), Facing4.SOUTH, false);
		assertEquals(new Vec(10 + Pixels.of(4.5), 64 + Pixels.of(2.5), -3 + Pixels.of(1.0)), SocketSpots.of(south, POS, 0));
		Device east = new Device(Optional.empty(), Facing4.EAST, false);
		assertEquals(new Vec(10 + Pixels.of(1.0), 64 + Pixels.of(2.5), -3 + Pixels.of(11.5)), SocketSpots.of(east, POS, 0));
	}

	@Test
	void aimsWithinTwoAndAHalfPixels() {
		Device device = new Device(Optional.of(SpeakerKind.RUBBER_TOP), Facing4.NORTH, false);
		Vec socket = SocketSpots.of(device, POS, 1);
		assertEquals(OptionalInt.of(1), SocketSpots.aimed(device, POS, new Vec(socket.x() + Pixels.of(2), socket.y(), socket.z())));
		assertEquals(OptionalInt.empty(), SocketSpots.aimed(device, POS, new Vec(socket.x() + Pixels.of(3), socket.y(), socket.z())));
	}
}
