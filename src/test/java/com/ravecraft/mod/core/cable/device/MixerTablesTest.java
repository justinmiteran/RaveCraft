package com.ravecraft.mod.core.cable.device;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class MixerTablesTest {
	private static final DevicePos ORIGIN = new DevicePos(0, 64, 0);

	private static DevicePos step(DevicePos from, Facing4 facing, int count) {
		return new DevicePos(from.x() + facing.rightX() * count, from.y(), from.z() + facing.rightZ() * count);
	}

	private static Predicate<DevicePos> row(Facing4 facing, int length) {
		Set<DevicePos> blocks = Set.copyOf(IntStream.range(0, length).mapToObj(i -> step(ORIGIN, facing, i)).toList());
		return blocks::contains;
	}

	@Test
	void aloneIsItsOwnMaster() {
		MixerTables.Table table = MixerTables.tableOf(ORIGIN, Facing4.NORTH, ORIGIN::equals);
		assertEquals(List.of(ORIGIN), table.blocks());
		assertEquals(ORIGIN, table.master());
	}

	@Test
	void threeInARowMasterIsTheRightmostSeenFromTheFront() {
		// Seen from the front of a north-facing block (standing at -z, looking +z), the right is -x.
		assertEquals(-1, Facing4.NORTH.rightX());
		assertEquals(0, Facing4.NORTH.rightZ());
		for (Facing4 facing : Facing4.values()) {
			MixerTables.Table table = MixerTables.tableOf(step(ORIGIN, facing, 1), facing, row(facing, 3));
			assertEquals(step(ORIGIN, facing, 2), table.master(), facing.name());
			assertEquals(ORIGIN, table.blocks().getFirst(), facing.name());
		}
	}

	@Test
	void otherModulesCutTheRow() {
		DevicePos cut = step(ORIGIN, Facing4.EAST, 2);
		Predicate<DevicePos> sameModule = row(Facing4.EAST, 5).and(pos -> !pos.equals(cut));
		MixerTables.Table left = MixerTables.tableOf(ORIGIN, Facing4.EAST, sameModule);
		assertEquals(List.of(ORIGIN, step(ORIGIN, Facing4.EAST, 1)), left.blocks());
		MixerTables.Table right = MixerTables.tableOf(step(ORIGIN, Facing4.EAST, 4), Facing4.EAST, sameModule);
		assertEquals(step(ORIGIN, Facing4.EAST, 3), right.blocks().getFirst());
	}

	@Test
	void ninthBlockStartsANewTable() {
		Predicate<DevicePos> nine = row(Facing4.SOUTH, 9);
		MixerTables.Table first = MixerTables.tableOf(ORIGIN, Facing4.SOUTH, nine);
		assertEquals(MixerTables.MAX_BLOCKS, first.blocks().size());
		assertEquals(step(ORIGIN, Facing4.SOUTH, 7), first.master());
		DevicePos ninth = step(ORIGIN, Facing4.SOUTH, 8);
		assertEquals(List.of(ninth), MixerTables.tableOf(ninth, Facing4.SOUTH, nine).blocks());
	}

	@Test
	void indexCountsFromTheLeft() {
		MixerTables.Table table = MixerTables.tableOf(ORIGIN, Facing4.WEST, row(Facing4.WEST, 3));
		assertEquals(0, table.indexOf(ORIGIN));
		assertEquals(2, table.indexOf(step(ORIGIN, Facing4.WEST, 2)));
	}

	@Test
	void rowListsEveryTableFromTheLeft() {
		List<MixerTables.Table> row = MixerTables.rowOf(step(ORIGIN, Facing4.NORTH, 3), Facing4.NORTH, row(Facing4.NORTH, 10));
		assertEquals(2, row.size());
		assertEquals(step(ORIGIN, Facing4.NORTH, 7), row.get(0).master());
		assertEquals(List.of(step(ORIGIN, Facing4.NORTH, 8), step(ORIGIN, Facing4.NORTH, 9)), row.get(1).blocks());
	}
}
