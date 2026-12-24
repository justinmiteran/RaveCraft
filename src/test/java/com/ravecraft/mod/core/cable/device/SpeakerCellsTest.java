package com.ravecraft.mod.core.cable.device;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class SpeakerCellsTest {
	@ParameterizedTest
	@CsvSource({"NORTH, -1, 0", "EAST, 0, -1", "SOUTH, 1, 0", "WEST, 0, 1"})
	void theFillerIsOnTheRightSeenFromTheFront(Facing4 facing, int dx, int dz) {
		DevicePos pos = new DevicePos(4, 5, 6);
		assertEquals(List.of(pos, new DevicePos(4 + dx, 5, 6 + dz)), SpeakerCells.of(SpeakerKind.RAVE_SUB, pos, facing));
		assertEquals(List.of(pos), SpeakerCells.of(SpeakerKind.RAVE_MID, pos, facing));
		Vec centre = SpeakerCells.centre(SpeakerKind.RAVE_HIGH, pos, facing);
		assertEquals(new Vec(4.5 + dx / 2.0, 5.25, 6.5 + dz / 2.0), centre);
	}

	@ParameterizedTest
	@EnumSource(Facing4.class)
	void aWideSpeakerIsTracedFromItsMainBlock(Facing4 facing) {
		for (int at : new int[] {0, 4, -1, -7, 29_999_999, -30_000_000}) {
			DevicePos pos = new DevicePos(at, 5, at);
			Vec point = SpeakerCells.tracePoint(SpeakerKind.RAVE_SUB, pos, facing);
			assertEquals(pos, new DevicePos((int) Math.floor(point.x()), (int) Math.floor(point.y()),
					(int) Math.floor(point.z())), "at " + at);
			assertEquals(0, point.distance(SpeakerCells.centre(SpeakerKind.RAVE_SUB, pos, facing)), 1e-5);
		}
	}

	@Test
	void aNarrowSpeakerSoundsFromItsOwnBlock() {
		DevicePos pos = new DevicePos(4, 5, 6);
		assertEquals(new Vec(4.5, 5.5, 6.5), SpeakerCells.centre(SpeakerKind.RAVE_MID, pos, Facing4.EAST));
		assertEquals(new Vec(4.5, 5.75, 6.5), SpeakerCells.centre(SpeakerKind.TOWER, pos, Facing4.EAST));
		assertEquals(new Vec(4.5, 5.75, 6.5), SpeakerCells.tracePoint(SpeakerKind.TOWER, pos, Facing4.EAST));
	}
}
