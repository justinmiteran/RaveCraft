package com.ravecraft.mod.core.acoustics.radiation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups.Group;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.cable.signal.ProcessorBand;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.cable.signal.SpeakerPlace;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class SpeakerGroupsTest {
	private static SpeakerPlace at(int x, int y, int z, SpeakerKind kind) {
		return at(x, y, z, kind, OutputChannel.BOTH);
	}

	private static SpeakerPlace at(int x, int y, int z, SpeakerKind kind, OutputChannel channel) {
		return new SpeakerPlace(new DevicePos(x, y, z), kind, channel);
	}

	private static SpeakerPlace sub(int x, int y, int z) {
		return at(x, y, z, SpeakerKind.RUBBER_SUB);
	}

	private static List<Integer> counts(List<Group> groups) {
		return groups.stream().map(Group::count).toList();
	}

	private static List<SpeakerPlace> row(int length) {
		List<SpeakerPlace> places = new ArrayList<>();
		for (int x = 0; x < length; x++) {
			places.add(at(x, 0, 0, SpeakerKind.RUBBER_TOP));
		}
		return places;
	}

	@Test
	void differentGainsDoNotJoin() {
		DevicePos left = new DevicePos(0, 0, 0);
		DevicePos right = new DevicePos(1, 0, 0);
		SpeakerPlace full = new SpeakerPlace(left, SpeakerKind.RUBBER_TOP, OutputChannel.BOTH, 0.0, 0);
		SpeakerPlace lowered = new SpeakerPlace(right, SpeakerKind.RUBBER_TOP, OutputChannel.BOTH, -6.0, 0);
		SpeakerPlace same = new SpeakerPlace(right, SpeakerKind.RUBBER_TOP, OutputChannel.BOTH, 0.0, 0);
		assertEquals(List.of(1, 1), counts(SpeakerGroups.of(List.of(full, lowered))));
		assertEquals(List.of(2), counts(SpeakerGroups.of(List.of(full, same))));
		assertEquals(-6.0, SpeakerGroups.of(List.of(lowered)).get(0).gainDb());
	}

	@Test
	void differentPathsDoNotGroup() {
		DevicePos mixer = new DevicePos(5, 0, 0);
		RoutedPath voie1 = new RoutedPath(OutputChannel.LEFT,
				List.of(new Hop(mixer, 0, 0, false, HopOut.MASTER_L, mixer, 0, 0, List.of())));
		RoutedPath voie2 = new RoutedPath(OutputChannel.LEFT,
				List.of(new Hop(mixer, 1, 0, false, HopOut.MASTER_L, mixer, 0, 0, List.of())));
		SpeakerPlace one = new SpeakerPlace(new DevicePos(0, 0, 0), SpeakerKind.RUBBER_TOP, OutputChannel.LEFT, 0.0, 0,
				List.of(voie1), ProcessorBand.NONE, Facing4.NORTH);
		SpeakerPlace two = new SpeakerPlace(new DevicePos(1, 0, 0), SpeakerKind.RUBBER_TOP, OutputChannel.LEFT, 0.0, 0,
				List.of(voie2), ProcessorBand.NONE, Facing4.NORTH);
		SpeakerPlace twin = new SpeakerPlace(new DevicePos(1, 0, 0), SpeakerKind.RUBBER_TOP, OutputChannel.LEFT, 0.0, 0,
				List.of(voie1), ProcessorBand.NONE, Facing4.NORTH);
		assertEquals(List.of(1, 1), counts(SpeakerGroups.of(List.of(one, two))));
		assertEquals(List.of(2), counts(SpeakerGroups.of(List.of(one, twin))));
	}

	@Test
	void differentBandsDoNotGroup() {
		DevicePos processor = new DevicePos(5, 0, 0);
		ProcessorBand one = new ProcessorBand(processor, 0, 100, 0, 0, false, false, 0);
		ProcessorBand two = new ProcessorBand(processor, 1, 100, 0, 0, false, false, 0);
		assertEquals(List.of(1, 1), counts(SpeakerGroups.of(List.of(banded(0, one), banded(1, two)))));
		assertEquals(List.of(2), counts(SpeakerGroups.of(List.of(banded(0, one), banded(1, one)))));
		assertEquals(one, SpeakerGroups.of(List.of(banded(0, one))).get(0).band());
	}

	private static SpeakerPlace banded(int x, ProcessorBand band) {
		return new SpeakerPlace(new DevicePos(x, 0, 0), SpeakerKind.RUBBER_TOP, OutputChannel.BOTH, 0.0, 0, List.of(), band,
			Facing4.NORTH);
	}

	@Test
	void differentDrivesDoNotGroup() {
		SpeakerPlace calm = new SpeakerPlace(new DevicePos(0, 0, 0), SpeakerKind.RUBBER_TOP, OutputChannel.BOTH, 0.0, 0);
		SpeakerPlace driven = new SpeakerPlace(new DevicePos(1, 0, 0), SpeakerKind.RUBBER_TOP, OutputChannel.BOTH, 0.0, 1.4);
		assertEquals(List.of(1, 1), counts(SpeakerGroups.of(List.of(calm, driven))));
		assertEquals(1.4, SpeakerGroups.of(List.of(driven)).get(0).drive());
	}

	@Test
	void touchingSpeakersFormOneGroup() {
		List<Group> groups = SpeakerGroups.of(List.of(sub(0, 0, 0), sub(1, 0, 0), sub(1, 1, 0)));
		assertEquals(List.of(3), counts(groups));
	}

	@Test
	void cornersAndGapsDoNotTouch() {
		assertEquals(2, SpeakerGroups.of(List.of(sub(0, 0, 0), sub(1, 1, 0))).size());
		assertEquals(2, SpeakerGroups.of(List.of(sub(0, 0, 0), sub(2, 0, 0))).size());
	}

	@Test
	void differentModelsNeverGroup() {
		List<Group> groups = SpeakerGroups.of(List.of(
			sub(0, 0, 0), at(0, 1, 0, SpeakerKind.RUBBER_TOP), at(1, 1, 0, SpeakerKind.MOLDED_TOP)));
		assertEquals(List.of(1, 1, 1), counts(groups));
	}

	@Test
	void differentChannelsNeverGroup() {
		SpeakerKind top = SpeakerKind.RUBBER_TOP;
		assertEquals(List.of(1, 1), counts(SpeakerGroups.of(List.of(
			at(0, 0, 0, top, OutputChannel.LEFT), at(1, 0, 0, top, OutputChannel.RIGHT)))));
		assertEquals(List.of(2), counts(SpeakerGroups.of(List.of(
			at(0, 0, 0, top, OutputChannel.LEFT), at(1, 0, 0, top, OutputChannel.LEFT)))));
	}

	@Test
	void aGroupPlaysItsMembersChannel() {
		SpeakerKind top = SpeakerKind.RUBBER_TOP;
		List<Group> groups = SpeakerGroups.of(List.of(
			at(0, 0, 0, top, OutputChannel.RIGHT), at(1, 0, 0, top, OutputChannel.RIGHT)));
		assertEquals(OutputChannel.RIGHT, groups.get(0).channel());
	}

	@Test
	void aGroupFitsInABoxOfEight() {
		assertEquals(List.of(8, 2), counts(SpeakerGroups.of(row(10))));
		List<SpeakerPlace> slab = new ArrayList<>();
		for (int x = 0; x < 9; x++) {
			for (int z = 0; z < 9; z++) {
				slab.add(sub(x, 0, z));
			}
		}
		List<Group> groups = SpeakerGroups.of(slab);
		int total = 0;
		for (Group group : groups) {
			total += group.count();
			int width = group.members().stream().mapToInt(p -> p.pos().x()).max().orElseThrow()
				- group.members().stream().mapToInt(p -> p.pos().x()).min().orElseThrow() + 1;
			int depth = group.members().stream().mapToInt(p -> p.pos().z()).max().orElseThrow()
				- group.members().stream().mapToInt(p -> p.pos().z()).min().orElseThrow() + 1;
			assertTrue(width <= SpeakerGroups.MAX_SIDE && depth <= SpeakerGroups.MAX_SIDE);
		}
		assertEquals(81, total);
	}

	@Test
	void theOrderOfPlacingDoesNotMatter() {
		List<SpeakerPlace> l = List.of(sub(0, 0, 0), sub(1, 0, 0), sub(2, 0, 0), sub(0, 1, 0), sub(0, 2, 0));
		for (List<SpeakerPlace> shape : List.of(row(10), l)) {
			List<Group> expected = SpeakerGroups.of(shape);
			for (int seed = 0; seed < 20; seed++) {
				List<SpeakerPlace> shuffled = new ArrayList<>(shape);
				Collections.shuffle(shuffled, new Random(seed));
				assertEquals(expected, SpeakerGroups.of(shuffled));
			}
		}
	}

	@Test
	void measuresFromTheNearestMember() {
		Group group = SpeakerGroups.of(List.of(sub(0, 0, 0), sub(1, 0, 0), sub(2, 0, 0), sub(3, 0, 0))).get(0);
		assertEquals(new Vec(2, 0.5, 0.5), group.centre());
		assertEquals(5.0, group.nearest(new Vec(3.5, 0.5, 5.5)), 1e-9);
	}

	@Test
	void aTowerIsHeardFromItsCabinetCentre() {
		Group group = SpeakerGroups.of(List.of(at(0, 0, 0, SpeakerKind.TOWER), at(1, 0, 0, SpeakerKind.TOWER))).get(0);
		assertEquals(new Vec(1, 0.75, 0.5), group.centre());
		assertEquals(4.0, group.nearest(new Vec(1.5, 0.75, 4.5)), 1e-9);
	}

	@Test
	void sizesFollowTheGivenOrder() {
		assertEquals(List.of(2, 1, 2), SpeakerGroups.sizes(List.of(sub(0, 0, 0), sub(5, 0, 0), sub(1, 0, 0))));
	}

	private static List<SpeakerPlace> column(int height, SpeakerKind kind) {
		List<SpeakerPlace> places = new ArrayList<>();
		for (int y = 0; y < height; y++) {
			places.add(at(0, y, 0, kind));
		}
		return places;
	}

	@Test
	void eightStackedLineArraySpeakersAreOneGroup() {
		assertEquals(List.of(8), counts(SpeakerGroups.of(column(8, SpeakerKind.LINE_ARRAY))));
		assertEquals(List.of(8, 1), counts(SpeakerGroups.of(column(9, SpeakerKind.LINE_ARRAY))));
		assertEquals(List.of(8, 1), counts(SpeakerGroups.of(column(9, SpeakerKind.RUBBER_TOP))));
	}

	@Test
	void festivalSubsGroupLikeOtherSubs() {
		List<SpeakerPlace> subs = List.of(at(0, 0, 0, SpeakerKind.FESTIVAL_SUB), at(1, 0, 0, SpeakerKind.FESTIVAL_SUB),
			at(0, 1, 0, SpeakerKind.FESTIVAL_SUB), at(3, 0, 0, SpeakerKind.FESTIVAL_SUB), sub(2, 0, 0));
		assertEquals(List.of(3, 1, 1), counts(SpeakerGroups.of(subs)));
	}

	private static SpeakerPlace rave(int x, int y, int z, Facing4 facing) {
		return rave(x, y, z, SpeakerKind.RAVE_SUB, facing);
	}

	private static SpeakerPlace rave(int x, int y, int z, SpeakerKind kind, Facing4 facing) {
		return new SpeakerPlace(new DevicePos(x, y, z), kind, OutputChannel.BOTH, 0, 0, List.of(), ProcessorBand.NONE, facing);
	}

	@ParameterizedTest
	@EnumSource(Facing4.class)
	void wideSpeakersTouchByAnyCell(Facing4 facing) {
		int x = facing.rightX();
		int z = facing.rightZ();
		List<Group> bricks = SpeakerGroups.of(List.of(rave(0, 0, 0, facing), rave(2 * x, 0, 2 * z, facing), rave(x, 1, z, facing)));
		assertEquals(List.of(3), counts(bricks));
		assertEquals(new Vec(0.5 + 1.5 * x, 1, 0.5 + 1.5 * z), bricks.getFirst().centre());
		assertEquals(List.of(1, 1), counts(SpeakerGroups.of(List.of(rave(0, 0, 0, facing), rave(3 * x, 0, 3 * z, facing)))));
	}

	/** Facing north the filler is to the west, facing south to the east: the first covers x -1 and 0, the second 1 and 2. */
	@Test
	void wideSpeakersFacingApartDoNotGroup() {
		assertEquals(List.of(1, 1), counts(SpeakerGroups.of(List.of(rave(0, 0, 0, Facing4.NORTH), rave(1, 0, 0, Facing4.SOUTH)))));
	}

	@Test
	void narrowSpeakersFacingApartStillGroup() {
		assertEquals(List.of(2), counts(SpeakerGroups.of(List.of(rave(0, 0, 0, SpeakerKind.RAVE_MID, Facing4.NORTH),
			rave(1, 0, 0, SpeakerKind.RAVE_MID, Facing4.SOUTH)))));
	}

	@Test
	void aWideGroupStaysWithinEightBlocks() {
		List<SpeakerPlace> row = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			row.add(rave(2 * i, 0, 0, Facing4.NORTH));
		}
		assertEquals(List.of(4, 1), counts(SpeakerGroups.of(row)));
	}

	@Test
	void aRaveHighIsHeardFromBetweenItsHalves() {
		Group group = SpeakerGroups.of(List.of(rave(0, 0, 0, SpeakerKind.RAVE_HIGH, Facing4.NORTH))).getFirst();
		assertEquals(new Vec(0, 0.25, 0.5), group.centre());
		assertEquals(3.0, group.nearest(new Vec(0, 0.25, 3.5)), 1e-9);
	}
}
