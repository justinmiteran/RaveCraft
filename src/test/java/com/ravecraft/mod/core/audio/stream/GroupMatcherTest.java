package com.ravecraft.mod.core.audio.stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups.Group;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups;
import com.ravecraft.mod.core.audio.stream.GroupMatcher.Numbered;
import com.ravecraft.mod.core.audio.stream.GroupMatcher.Result;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.cable.signal.ProcessorBand;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.cable.signal.SpeakerPlace;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GroupMatcherTest {
	private static SpeakerPlace at(int x, int y, int z) {
		return new SpeakerPlace(new DevicePos(x, y, z), SpeakerKind.RUBBER_TOP, OutputChannel.BOTH);
	}

	private static List<Group> groups(SpeakerPlace... places) {
		return SpeakerGroups.of(List.of(places));
	}

	@Test
	void anUnchangedGroupKeepsItsNumber() {
		List<Group> row = groups(at(0, 0, 0), at(1, 0, 0));
		Result result = GroupMatcher.match(List.of(new Numbered(3, row.get(0), false)), row);
		assertEquals(List.of(new Numbered(3, row.get(0), false)), result.now());
		assertTrue(result.left().isEmpty());
	}

	@Test
	void aChangedBandIsNotTheSameGroup() {
		ProcessorBand cut = new ProcessorBand(new DevicePos(5, 0, 0), 0, 100, 0, 0, false, false, 0);
		List<Group> before = groups(at(0, 0, 0), at(1, 0, 0));
		List<Group> now = groups(banded(0, cut), banded(1, cut));
		Result result = GroupMatcher.match(List.of(new Numbered(3, before.get(0), false)), now);
		assertEquals(List.of(new Numbered(4, now.get(0), true)), result.now());
	}

	private static SpeakerPlace banded(int x, ProcessorBand band) {
		return new SpeakerPlace(new DevicePos(x, 0, 0), SpeakerKind.RUBBER_TOP, OutputChannel.BOTH, 0, 0, List.of(), band,
				Facing4.NORTH);
	}

	@Test
	void aRaisedSingleKeepsItsNumber() {
		List<Group> before = groups(at(0, 0, 0));
		List<Group> now = groups(at(0, 1, 0));
		Result result = GroupMatcher.match(List.of(new Numbered(0, before.get(0), false)), now);
		assertEquals(List.of(new Numbered(0, now.get(0), false)), result.now());
		assertTrue(result.left().isEmpty());
	}

	@Test
	void joiningAGroupCrossfades() {
		List<Group> before = groups(at(0, 0, 0));
		List<Group> now = groups(at(0, 0, 0), at(1, 0, 0));
		Result result = GroupMatcher.match(List.of(new Numbered(0, before.get(0), false)), now);
		assertEquals(List.of(new Numbered(1, now.get(0), true)), result.now());
		assertEquals(Set.of(0), result.left());
	}

	@Test
	void splittingARowCrossfadesBothHalves() {
		List<Group> before = groups(at(0, 0, 0), at(1, 0, 0), at(2, 0, 0));
		List<Group> now = groups(at(0, 0, 0), at(2, 0, 0));
		Result result = GroupMatcher.match(List.of(new Numbered(4, before.get(0), false)), now);
		assertEquals(List.of(new Numbered(5, now.get(0), true), new Numbered(6, now.get(1), true)), result.now());
		assertEquals(Set.of(4), result.left());
	}

	@Test
	void aNewSpeakerAloneDoesNotCrossfade() {
		List<Group> before = groups(at(0, 0, 0));
		List<Group> now = groups(at(0, 0, 0), at(9, 0, 0));
		Result result = GroupMatcher.match(List.of(new Numbered(0, before.get(0), false)), now);
		assertEquals(0, result.now().get(0).output());
		assertEquals(1, result.now().get(1).output());
		assertFalse(result.now().get(1).crossfade());
		assertTrue(result.left().isEmpty());
	}

	@Test
	void freshNumbersStartAtTheFloorWhenItIsHigher() {
		List<Group> before = groups(at(0, 0, 0));
		List<Group> now = groups(at(0, 0, 0), at(1, 0, 0));
		Result result = GroupMatcher.match(List.of(new Numbered(0, before.get(0), false)), now, 7);
		assertEquals(List.of(new Numbered(7, now.get(0), true)), result.now());
		assertEquals(Set.of(0), result.left());
	}

	@Test
	void freshNumbersStayAboveTheGroupsBeforeWhenTheFloorIsLower() {
		List<Group> before = groups(at(0, 0, 0));
		List<Group> now = groups(at(0, 0, 0), at(1, 0, 0));
		Result result = GroupMatcher.match(List.of(new Numbered(4, before.get(0), false)), now, 2);
		assertEquals(5, result.now().get(0).output());
	}

	/** Two speakers side by side on the Master of a table. */
	private static Group onTable(DevicePos... table) {
		DevicePos master = table[table.length - 1];
		RoutedPath path = new RoutedPath(OutputChannel.LEFT, List.of(
				new Hop(master, 0, 0, true, HopOut.MASTER_L, master, 0, -1, List.of(table))));
		return groups(with(at(0, 0, 0), path), with(at(1, 0, 0), path)).getFirst();
	}

	private static SpeakerPlace with(SpeakerPlace place, RoutedPath path) {
		return new SpeakerPlace(place.pos(), place.kind(), place.channel(), 0, 0, List.of(path), ProcessorBand.NONE,
				place.facing());
	}

	@Test
	void aLargerTableKeepsTheNumber() {
		DevicePos master = new DevicePos(9, 0, 0);
		Group before = onTable(master);
		Group now = onTable(new DevicePos(10, 0, 0), master);
		Result result = GroupMatcher.match(List.of(new Numbered(3, before, false)), List.of(now));
		assertEquals(List.of(new Numbered(3, now, false)), result.now());
	}

	@Test
	void aWideSpeakerTurnedAroundIsAnotherGroup() {
		List<Group> north = groups(sub(0, Facing4.NORTH), sub(2, Facing4.NORTH));
		List<Group> south = groups(sub(0, Facing4.SOUTH), sub(2, Facing4.SOUTH));
		Result result = GroupMatcher.match(List.of(new Numbered(3, north.get(0), false)), south);
		assertEquals(List.of(new Numbered(4, south.get(0), true)), result.now());
	}

	@Test
	void aRowOfOneBlockSpeakersTurnedInPlaceKeepsItsNumber() {
		List<Group> north = groups(placed(0, SpeakerKind.RUBBER_TOP, Facing4.NORTH),
				placed(1, SpeakerKind.RUBBER_TOP, Facing4.NORTH));
		List<Group> turned = groups(placed(0, SpeakerKind.RUBBER_TOP, Facing4.NORTH),
				placed(1, SpeakerKind.RUBBER_TOP, Facing4.EAST));
		Result result = GroupMatcher.match(List.of(new Numbered(3, north.get(0), false)), turned);
		assertEquals(List.of(new Numbered(3, turned.get(0), false)), result.now());
	}

	private static SpeakerPlace sub(int x, Facing4 facing) {
		return placed(x, SpeakerKind.RAVE_SUB, facing);
	}

	private static SpeakerPlace placed(int x, SpeakerKind kind, Facing4 facing) {
		return new SpeakerPlace(new DevicePos(x, 0, 0), kind, OutputChannel.BOTH, 0, 0, List.of(),
				ProcessorBand.NONE, facing);
	}
}
