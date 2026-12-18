package com.ravecraft.mod.core.acoustics.radiation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.acoustics.radiation.GroupShape.Member;
import com.ravecraft.mod.core.acoustics.radiation.GroupShape.Oriented;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import org.junit.jupiter.api.Test;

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

	private static GroupShape twoSubs() {
		return GroupShape.of(SpeakerKind.RUBBER_SUB, List.of(
				new Oriented(new DevicePos(0, 0, 0), 0, -1), new Oriented(new DevicePos(1, 0, 0), 0, -1)));
	}
}
