package com.ravecraft.mod.core.cable.device;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.speaker.ColumnCurve;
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
			"HOME_SUB, 10.5, 5.5, 4.5, 14.5", "FESTIVAL_SUB, 5.5, 10.5, 7.5, 15",
			"LINE_ARRAY, 5.5, 10.5, 4, 14", "RAVE_SUB, -2.5, 2.5, 7.5, 16", "RAVE_MID, 5.5, 10.5, 7.5, 14",
			"RAVE_HIGH, -2.5, 2.5, 3.5, 11"})
	void speakersFacingNorth(SpeakerKind kind, double x0, double x1, double y, double z) {
		check(Device.speaker(kind, Facing4.NORTH), x0, x1, y, z);
	}

	/** Facing east, the other block is north of the main one: the sockets stay round the edge between the two. */
	@ParameterizedTest
	@CsvSource({"RAVE_SUB, 7.5, 16", "RAVE_HIGH, 3.5, 11"})
	void wideSpeakersFacingEast(SpeakerKind kind, double y, double z) {
		Device east = Device.speaker(kind, Facing4.EAST);
		for (int socket = 0; socket < 2; socket++) {
			double along = socket == 0 ? -2.5 : 2.5;
			assertEquals(new Vec(10 + Pixels.of(16 - z), 64 + Pixels.of(y), -3 + Pixels.of(along)),
					SocketSpots.of(east, POS, socket));
		}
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

	/** Inputs A-D on the top row over outputs A-D, each B (D) west of its A (C), as on the festival amp's back. */
	@ParameterizedTest
	@CsvSource({"0, 5.5, 5.5", "1, 1.5, 5.5", "2, 14.5, 5.5", "3, 10.5, 5.5", "4, 5.5, 2.5", "5, 1.5, 2.5", "6, 14.5, 2.5",
			"7, 10.5, 2.5"})
	void festivalInputsSitOverTheirOutputs(int socket, double x, double y) {
		Device amp = Device.amplifier(AmpModel.FESTIVAL, Facing4.NORTH, AmpSettings.DEFAULT);
		Vec spot = SocketSpots.of(amp, POS, socket);
		assertEquals(new Vec(10 + Pixels.of(x), 64 + Pixels.of(y), -3 + Pixels.of(15)), spot);
		assertEquals(OptionalInt.of(socket), SocketSpots.aimed(amp, POS, spot, false));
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

	@ParameterizedTest
	@CsvSource({"0, 7.5, 5.5", "1, 14.5, 2.5", "2, 10.5, 2.5", "3, 5.5, 2.5", "4, 1.5, 2.5"})
	void splitterInputSitsOverItsFourOutputs(int socket, double x, double y) {
		Device splitter = Device.splitter(Facing4.NORTH);
		Vec spot = SocketSpots.of(splitter, POS, socket);
		assertEquals(new Vec(10 + Pixels.of(x), 64 + Pixels.of(y), -3 + Pixels.of(15)), spot);
		assertEquals(OptionalInt.of(socket), SocketSpots.aimed(splitter, POS, spot, false));
	}

	@ParameterizedTest
	@CsvSource({"0, 5.5, 5.5", "1, 1.5, 5.5", "2, 14.5, 2.5", "3, 10.5, 2.5", "4, 5.5, 2.5", "5, 1.5, 2.5"})
	void processorInputsSitOverTheLastTwoOutputs(int socket, double x, double y) {
		Device processor = Device.processor(Facing4.NORTH, ProcessorSettings.DEFAULT);
		Vec spot = SocketSpots.of(processor, POS, socket);
		assertEquals(new Vec(10 + Pixels.of(x), 64 + Pixels.of(y), -3 + Pixels.of(15)), spot);
		assertEquals(OptionalInt.of(socket), SocketSpots.aimed(processor, POS, spot, false));
	}

	@Test
	void aimsAtAnyOfTheFourAmpSockets() {
		Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, AmpSettings.DEFAULT);
		Vec socket = SocketSpots.of(amp, POS, 3);
		assertEquals(OptionalInt.of(3), SocketSpots.aimed(amp, POS, socket, false));
	}

	private static void check(Device device, double x0, double x1, double y, double z) {
		assertEquals(new Vec(10 + Pixels.of(x0), 64 + Pixels.of(y), -3 + Pixels.of(z)), SocketSpots.of(device, POS, 0));
		assertEquals(new Vec(10 + Pixels.of(x1), 64 + Pixels.of(y), -3 + Pixels.of(z)), SocketSpots.of(device, POS, 1));
	}

	/** The highest place hangs far behind its block: its sockets follow the curve. */
	@Test
	void aHangingLineArraySocketFollowsTheCurve() {
		Device north = Device.speaker(SpeakerKind.LINE_ARRAY, Facing4.NORTH, 8);
		assertSpot(5.5, 8.458, 26.299, SocketSpots.of(north, POS, 0));
		assertSpot(10.5, 8.458, 26.299, SocketSpots.of(north, POS, 1));
		Device east = Device.speaker(SpeakerKind.LINE_ARRAY, Facing4.EAST, 8);
		assertSpot(16 - 26.299, 8.458, 5.5, SocketSpots.of(east, POS, 0));
		assertSpot(16 - 26.299, 8.458, 10.5, SocketSpots.of(east, POS, 1));
	}

	/** A click from behind lands on the back of the outline, up to 2.3 pixels before the socket at place 8. */
	@ParameterizedTest
	@CsvSource({"7, NORTH, 0, 1", "7, EAST, -1, 0", "7, SOUTH, 0, -1", "7, WEST, 1, 0",
			"8, NORTH, 0, 1", "8, EAST, -1, 0", "8, SOUTH, 0, -1", "8, WEST, 1, 0"})
	void aHangingLineArraySocketIsAimedFromBehind(int place, Facing4 facing, int backX, int backZ) {
		Device speaker = Device.speaker(SpeakerKind.LINE_ARRAY, facing, place);
		double before = Pixels.of(ColumnCurve.outline(place, false).maxZ() - ColumnCurve.socket(place, 1).z());
		for (int socket = 0; socket < 2; socket++) {
			Vec spot = SocketSpots.of(speaker, POS, socket);
			Vec hit = new Vec(spot.x() + backX * before, spot.y(), spot.z() + backZ * before);
			assertEquals(OptionalInt.of(socket), SocketSpots.aimed(speaker, POS, off(hit, 2), false));
			assertEquals(OptionalInt.empty(), SocketSpots.aimed(speaker, POS, off(hit, 3), false));
		}
	}

	private static Vec off(Vec hit, double pixelsUp) {
		return new Vec(hit.x(), hit.y() + Pixels.of(pixelsUp), hit.z());
	}

	private static void assertSpot(double x, double y, double z, Vec actual) {
		assertEquals(10 + Pixels.of(x), actual.x(), 1e-4);
		assertEquals(64 + Pixels.of(y), actual.y(), 1e-4);
		assertEquals(-3 + Pixels.of(z), actual.z(), 1e-4);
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
		assertEquals(OptionalInt.of(1), SocketSpots.aimed(device, POS, new Vec(socket.x() + Pixels.of(2), socket.y(), socket.z()), false));
		assertEquals(OptionalInt.empty(), SocketSpots.aimed(device, POS, new Vec(socket.x() + Pixels.of(3), socket.y(), socket.z()), false));
	}

	@Test
	void masterSocketsNotAimedOffTheMaster() {
		Device mixer = Device.mixer(MixerModel.ANALOG, Facing4.NORTH);
		Vec masterLeft = SocketSpots.of(mixer, POS, 5);
		assertEquals(OptionalInt.of(5), SocketSpots.aimed(mixer, POS, masterLeft, true));
		assertEquals(OptionalInt.of(2), SocketSpots.aimed(mixer, POS, masterLeft, false));
	}

	@Test
	void mixerSocketsSitWhereTheRearTextureDrawsThem() {
		Device mixer = Device.mixer(MixerModel.ANALOG, Facing4.NORTH);
		for (int socket = 0; socket < mixer.plan().size(); socket++) {
			double height = socket == 4 ? 2.5 : 6.5;
			assertEquals(POS.y() + height / 16, SocketSpots.of(mixer, POS, socket).y(), 1e-9, "socket " + socket);
		}
	}

	@Test
	void rightVoieNotAimedOnTheMaster() {
		Device mixer = Device.mixer(MixerModel.ANALOG, Facing4.NORTH);
		assertEquals(OptionalInt.of(6), SocketSpots.aimed(mixer, POS, SocketSpots.of(mixer, POS, 3), true));
		assertEquals(OptionalInt.of(4), SocketSpots.aimed(mixer, POS, SocketSpots.of(mixer, POS, 4), true));
		// Voie 1 L is on the left seen from the front, like the player's left output: east on a block facing north.
		assertTrue(SocketSpots.of(mixer, POS, 0).x() > SocketSpots.of(mixer, POS, 1).x());
	}

	@Test
	void everyDigitalSocketIsAimedWhereItSits() {
		Device mixer = Device.mixer(MixerModel.DIGITAL, Facing4.NORTH);
		for (boolean master : new boolean[] {true, false}) {
			for (int socket = 0; socket < mixer.plan().size(); socket++) {
				if (MixerModel.DIGITAL.active(socket, master)) {
					assertEquals(OptionalInt.of(socket),
							SocketSpots.aimed(mixer, POS, SocketSpots.of(mixer, POS, socket), master));
				}
			}
		}
	}

	@Test
	void digitalSocketsSitWhereTheRearTextureDrawsThem() {
		Device mixer = Device.mixer(MixerModel.DIGITAL, Facing4.NORTH);
		double[] x = {13.5, 10.5, 5.5, 2.5, 11.5, 5.5, 2.5, 5.5, 2.5};
		double[] y = {8.5, 8.5, 8.5, 8.5, 2.5, 8.5, 8.5, 2.5, 2.5};
		for (int socket = 0; socket < mixer.plan().size(); socket++) {
			Vec spot = SocketSpots.of(mixer, POS, socket);
			assertEquals(POS.x() + x[socket] / 16, spot.x(), 1e-9, "socket " + socket);
			assertEquals(POS.y() + y[socket] / 16, spot.y(), 1e-9, "socket " + socket);
		}
	}
}
