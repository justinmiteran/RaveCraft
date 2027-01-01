package com.ravecraft.mod.core.cable.device;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class MixerTablesTest {
	private static final DevicePos ORIGIN = new DevicePos(0, 64, 0);

	private static final Predicate<DevicePos> NO_MASTER = pos -> false;

	private static DevicePos step(DevicePos from, Facing4 facing, int count) {
		return new DevicePos(from.x() + facing.rightX() * count, from.y(), from.z() + facing.rightZ() * count);
	}

	private static Predicate<DevicePos> row(Facing4 facing, int length) {
		Set<DevicePos> blocks = Set.copyOf(IntStream.range(0, length).mapToObj(i -> step(ORIGIN, facing, i)).toList());
		return blocks::contains;
	}

	@Test
	void aloneIsItsOwnMaster() {
		MixerTables.Table table = MixerTables.tableOf(ORIGIN, Facing4.NORTH, ORIGIN::equals, NO_MASTER);
		assertEquals(List.of(ORIGIN), table.blocks());
		assertEquals(ORIGIN, table.master());
	}

	@Test
	void threeInARowMasterIsTheRightmostSeenFromTheFront() {
		// Seen from the front of a north-facing block (standing at -z, looking +z), the right is -x.
		assertEquals(-1, Facing4.NORTH.rightX());
		assertEquals(0, Facing4.NORTH.rightZ());
		for (Facing4 facing : Facing4.values()) {
			MixerTables.Table table = MixerTables.tableOf(step(ORIGIN, facing, 1), facing, row(facing, 3), NO_MASTER);
			assertEquals(step(ORIGIN, facing, 2), table.master(), facing.name());
			assertEquals(ORIGIN, table.blocks().getFirst(), facing.name());
		}
	}

	@Test
	void otherModulesCutTheRow() {
		DevicePos cut = step(ORIGIN, Facing4.EAST, 2);
		Predicate<DevicePos> sameModule = row(Facing4.EAST, 5).and(pos -> !pos.equals(cut));
		MixerTables.Table left = MixerTables.tableOf(ORIGIN, Facing4.EAST, sameModule, NO_MASTER);
		assertEquals(List.of(ORIGIN, step(ORIGIN, Facing4.EAST, 1)), left.blocks());
		MixerTables.Table right = MixerTables.tableOf(step(ORIGIN, Facing4.EAST, 4), Facing4.EAST, sameModule, NO_MASTER);
		assertEquals(step(ORIGIN, Facing4.EAST, 3), right.blocks().getFirst());
	}

	@Test
	void ninthBlockStartsANewTable() {
		Predicate<DevicePos> nine = row(Facing4.SOUTH, 9);
		MixerTables.Table first = MixerTables.tableOf(ORIGIN, Facing4.SOUTH, nine, NO_MASTER);
		assertEquals(MixerTables.MAX_BLOCKS, first.blocks().size());
		assertEquals(step(ORIGIN, Facing4.SOUTH, 7), first.master());
		DevicePos ninth = step(ORIGIN, Facing4.SOUTH, 8);
		assertEquals(List.of(ninth), MixerTables.tableOf(ninth, Facing4.SOUTH, nine, NO_MASTER).blocks());
	}

	@Test
	void indexCountsFromTheLeft() {
		MixerTables.Table table = MixerTables.tableOf(ORIGIN, Facing4.WEST, row(Facing4.WEST, 3), NO_MASTER);
		assertEquals(0, table.indexOf(ORIGIN));
		assertEquals(2, table.indexOf(step(ORIGIN, Facing4.WEST, 2)));
	}

	@Test
	void rowListsEveryTableFromTheLeft() {
		List<MixerTables.Table> row = MixerTables.rowOf(step(ORIGIN, Facing4.NORTH, 3), Facing4.NORTH, row(Facing4.NORTH, 10), NO_MASTER);
		assertEquals(2, row.size());
		assertEquals(step(ORIGIN, Facing4.NORTH, 7), row.get(0).master());
		assertEquals(List.of(step(ORIGIN, Facing4.NORTH, 8), step(ORIGIN, Facing4.NORTH, 9)), row.get(1).blocks());
	}

	/** The sizes of the tables of a row of tables of these sizes, once a block fills the place {@code gap} from the left. */
	private static List<Integer> sizesWith(int gap, int... sizes) {
		Set<DevicePos> masters = new HashSet<>();
		int end = gap == 0 ? 1 : 0;
		for (int size : sizes) {
			end += size;
			masters.add(step(ORIGIN, Facing4.EAST, end - 1));
			end += end == gap ? 1 : 0;
		}
		return MixerTables.rowWith(step(ORIGIN, Facing4.EAST, gap), Facing4.EAST, row(Facing4.EAST, end), masters::contains)
				.stream().map(table -> table.blocks().size()).toList();
	}

	@Test
	void aBlockPlacedOnEitherSideJoinsATableWithRoom() {
		assertEquals(List.of(4), sizesWith(0, 3));
		assertEquals(List.of(4), sizesWith(3, 3));
		assertEquals(List.of(8), sizesWith(3, 3, 4));
	}

	@Test
	void aBlockPlacedBesideAFullTableStaysApart() {
		assertEquals(List.of(1, 8), sizesWith(0, 8));
		assertEquals(List.of(8, 1), sizesWith(8, 8));
		assertEquals(List.of(2, 8), sizesWith(0, 1, 8));
		assertEquals(List.of(8, 4), sizesWith(8, 8, 3));
	}

	@Test
	void aBlockBetweenTwoTablesTooLongForOneJoinsTheLeftOne() {
		assertEquals(List.of(4, 6), sizesWith(3, 3, 6));
	}

	@Test
	void aMasterEndsItsTable() {
		DevicePos master = step(ORIGIN, Facing4.EAST, 1);
		List<MixerTables.Table> row = MixerTables.rowOf(ORIGIN, Facing4.EAST, row(Facing4.EAST, 5), master::equals);
		assertEquals(List.of(2, 3), row.stream().map(table -> table.blocks().size()).toList());
	}
}
