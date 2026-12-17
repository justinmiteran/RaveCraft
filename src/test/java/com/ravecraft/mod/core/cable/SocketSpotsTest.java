package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.speaker.SpeakerKind;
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
		check(Device.speaker(kind, Facing4.NORTH), x0, x1, y, z);
	}

	@Test
	void playerFacingNorth() {
		check(Device.player(Facing4.NORTH, false), 11.5, 4.5, 2.5, 15);
	}

	@ParameterizedTest
	@CsvSource({"0, 5.5", "1, 1.5", "2, 14.5", "3, 10.5"})
	void ampSocketsFacingNorth(int socket, double x) {
		Device amp = Device.amplifier(AmpModel.TOURING, Facing4.NORTH, AmpSettings.DEFAULT);
		assertEquals(new Vec(10 + Pixels.of(x), 64 + Pixels.of(3.5), -3 + Pixels.of(15)), SocketSpots.of(amp, POS, socket));
	}

	@ParameterizedTest
	@CsvSource({"0, 1", "1, 0", "2, 3", "3, 2"})
	void ampSocketsSeenFromBehindGoBAThenBA(int socket, int rank) {
		assertEquals(rank, SocketSpots.ampRearRank(socket));
	}

	@ParameterizedTest
	@CsvSource({"0, 1", "1, 0"})
	void playerLeftOutputIsOnTheRightSeenFromBehind(int socket, int rank) {
		assertEquals(rank, SocketSpots.playerRearRank(socket));
	}

	@Test
	void aimsAtAnyOfTheFourAmpSockets() {
		Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT);
		Vec socket = SocketSpots.of(amp, POS, 3);
		assertEquals(OptionalInt.of(3), SocketSpots.aimed(amp, POS, socket));
	}

	private static void check(Device device, double x0, double x1, double y, double z) {
		assertEquals(new Vec(10 + Pixels.of(x0), 64 + Pixels.of(y), -3 + Pixels.of(z)), SocketSpots.of(device, POS, 0));
		assertEquals(new Vec(10 + Pixels.of(x1), 64 + Pixels.of(y), -3 + Pixels.of(z)), SocketSpots.of(device, POS, 1));
	}

	@Test
	void turnsWithTheDevice() {
		Device south = Device.player(Facing4.SOUTH, false);
		assertEquals(new Vec(10 + Pixels.of(4.5), 64 + Pixels.of(2.5), -3 + Pixels.of(1.0)), SocketSpots.of(south, POS, 0));
		Device east = Device.player(Facing4.EAST, false);
		assertEquals(new Vec(10 + Pixels.of(1.0), 64 + Pixels.of(2.5), -3 + Pixels.of(11.5)), SocketSpots.of(east, POS, 0));
	}

	@Test
	void aimsWithinTwoAndAHalfPixels() {
		Device device = Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH);
		Vec socket = SocketSpots.of(device, POS, 1);
		assertEquals(OptionalInt.of(1), SocketSpots.aimed(device, POS, new Vec(socket.x() + Pixels.of(2), socket.y(), socket.z())));
		assertEquals(OptionalInt.empty(), SocketSpots.aimed(device, POS, new Vec(socket.x() + Pixels.of(3), socket.y(), socket.z())));
	}
}
