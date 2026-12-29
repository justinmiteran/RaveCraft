package com.ravecraft.mod.core.acoustics.radiation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.radiation.GroupShape.Member;
import com.ravecraft.mod.core.acoustics.radiation.GroupShape.Oriented;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.speaker.ColumnCurve;
import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class GroupShapeTest {
	@Test
	void isTheSameWhateverTheFacingOfTheRow() {
		GroupShape north = GroupShape.of(SpeakerKind.RUBBER_TOP, List.of(
				new Oriented(new DevicePos(0, 0, 0), 0, -1), new Oriented(new DevicePos(1, 0, 0), 0, -1)));
		GroupShape east = GroupShape.of(SpeakerKind.RUBBER_TOP, List.of(
				new Oriented(new DevicePos(0, 0, 0), 1, 0), new Oriented(new DevicePos(0, 0, 1), 1, 0)));
		assertEquals(List.of(new Member(0, 0, 0, 0), new Member(1, 0, 0, 0)), north.members());
		assertEquals(north, east);
	}

	@Test
	void turnsTheDriversOfATurnedMember() {
		GroupShape shape = GroupShape.of(SpeakerKind.RUBBER_TOP, List.of(
				new Oriented(new DevicePos(0, 0, 0), 0, -1), new Oriented(new DevicePos(1, 0, 0), 1, 0)));
		assertEquals(new Member(1, 0, 0, 1), shape.members().get(1));
		List<Driver> drivers = shape.cabinet(Cabinets.of(SpeakerKind.RUBBER_TOP)).drivers();
		assertEquals(4, drivers.size());
		assertEquals(0, drivers.get(0).azimuthDeg(), 1e-9);
		assertEquals(0, drivers.get(1).azimuthDeg(), 1e-9);
		assertEquals(90, drivers.get(2).azimuthDeg(), 1e-9);
		assertEquals(90, drivers.get(3).azimuthDeg(), 1e-9);
	}

	@Test
	void enclosesTheGroup() {
		Cabinet cabinet = twoSubs().cabinet(Cabinets.of(SpeakerKind.RUBBER_SUB));
		assertEquals(2, cabinet.width(), 1e-9);
		assertEquals(1, cabinet.height(), 1e-9);
		assertEquals(1, cabinet.depth(), 1e-9);
		assertEquals(2, cabinet.drivers().size());
		assertEquals(-0.5, cabinet.drivers().get(0).right(), 1e-9);
		assertEquals(0.5, cabinet.drivers().get(1).right(), 1e-9);
	}

	@Test
	void keepsEachMemberAtItsOwnCentre() {
		GroupShape shape = GroupShape.of(SpeakerKind.RUBBER_TOP, List.of(
				new Oriented(new DevicePos(0, 0, 0), 0, -1), new Oriented(new DevicePos(1, 0, 0), 1, 0)));
		Cabinet single = Cabinets.of(SpeakerKind.RUBBER_TOP);
		List<Cabinet> members = shape.members(single);
		assertEquals(2, members.size());
		assertEquals(single, members.get(0));
		Driver turned = members.get(1).drivers().get(0);
		assertEquals(90, turned.azimuthDeg(), 1e-9);
		assertEquals(0, turned.right(), 1e-9);
		assertEquals(single.drivers().get(0).up(), turned.up(), 1e-9);
		assertEquals(single.width(), members.get(1).width(), 1e-9);
	}

	@ParameterizedTest
	@EnumSource(Facing4.class)
	void twoWideSubsSideBySideMakeOneWideCabinet(Facing4 facing) {
		int stepX = -facing.rightZ();
		int stepZ = facing.rightX();
		DevicePos second = new DevicePos(2 * facing.rightX(), 0, 2 * facing.rightZ());
		Cabinet cabinet = GroupShape.of(SpeakerKind.RAVE_SUB, List.of(new Oriented(new DevicePos(0, 0, 0), stepX, stepZ),
				new Oriented(second, stepX, stepZ))).cabinet(Cabinets.of(SpeakerKind.RAVE_SUB));
		assertEquals(4, cabinet.width(), 1e-9);
		assertEquals(0, cabinet.drivers().stream().mapToDouble(Driver::right).average().orElseThrow(), 1e-9);
	}

	private static GroupShape twoSubs() {
		return GroupShape.of(SpeakerKind.RUBBER_SUB, List.of(
				new Oriented(new DevicePos(0, 0, 0), 0, -1), new Oriented(new DevicePos(1, 0, 0), 0, -1)));
	}

	@Test
	void tiltLowersEveryDriver() {
		GroupShape shape = GroupShape.of(SpeakerKind.LINE_ARRAY, List.of(
				new Oriented(new DevicePos(0, 0, 0), 0, -1, 7), new Oriented(new DevicePos(0, 1, 0), 0, -1, 0)));
		assertEquals(new Member(0, 0, 0, 0, 7), shape.members().get(0));
		Cabinet single = Cabinets.of(SpeakerKind.LINE_ARRAY);
		List<Driver> tilted = shape.members(single).get(0).drivers();
		for (int i = 0; i < single.drivers().size(); i++) {
			assertEquals(single.drivers().get(i).elevationDeg() - 7, tilted.get(i).elevationDeg(), 1e-9);
			Driver flat = single.drivers().get(i);
			double tilt = Math.toRadians(7);
			assertEquals(flat.up() * Math.cos(tilt) - flat.front() * Math.sin(tilt), tilted.get(i).up(), 1e-9);
			assertEquals(flat.up() * Math.sin(tilt) + flat.front() * Math.cos(tilt), tilted.get(i).front(), 1e-9);
		}
		assertEquals(-7, shape.cabinet(single).drivers().get(0).elevationDeg(), 1e-9);
		assertEquals(0, shape.cabinet(single).drivers().get(single.drivers().size()).elevationDeg(), 1e-9);
	}

	@Test
	void tiltsMakeDistinctShapes() {
		DevicePos pos = new DevicePos(0, 0, 0);
		GroupShape straight = GroupShape.of(SpeakerKind.LINE_ARRAY, List.of(new Oriented(pos, 0, -1)));
		GroupShape tilted = GroupShape.of(SpeakerKind.LINE_ARRAY, List.of(new Oriented(pos, 0, -1, 5)));
		assertNotEquals(straight, tilted);
		assertEquals(straight, GroupShape.of(SpeakerKind.LINE_ARRAY, List.of(new Oriented(pos, 0, -1, 0))));
	}

	@Test
	void loneTiltedSpeakerIsNotPlain() {
		assertFalse(lone(1).plain());
	}

	@Test
	void loneLevelSpeakerIsPlain() {
		assertTrue(lone(0).plain());
	}

	@Test
	void twoSpeakersAreNeverPlain() {
		assertFalse(twoSubs().plain());
	}

	/** Place 8, facing north: an ear in front and below hears more than one as far in front and above. */
	@Test
	void positiveTiltPointsTheSoundDown() {
		GroupShape shape = lone(ColumnCurve.aimDeg(ColumnRules.MAX_BLOCKS));
		Cabinet single = Cabinets.of(SpeakerKind.LINE_ARRAY);
		RadiationPattern pattern = RadiationPattern.ofGroup(shape.cabinet(single), shape.members(single), single);
		SpeakerAxis north = SpeakerAxis.block(0, -1);
		BandGains below = north.heard(pattern, 0, -6, -20);
		BandGains above = north.heard(pattern, 0, 6, -20);
		assertTrue(below.mid() > above.mid(), below + " / " + above);
		assertTrue(below.high() > above.high(), below + " / " + above);
	}

	private static GroupShape lone(int tiltDeg) {
		return GroupShape.of(SpeakerKind.LINE_ARRAY, List.of(new Oriented(new DevicePos(0, 0, 0), 0, -1, tiltDeg)));
	}
}
