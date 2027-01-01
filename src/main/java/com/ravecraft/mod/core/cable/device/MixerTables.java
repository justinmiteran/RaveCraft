package com.ravecraft.mod.core.cable.device;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Cuts a row of mixer blocks into tables, and finds the Master of each: the rightmost block seen from the front. */
public final class MixerTables {
	/** The most blocks one table holds; the next block starts a new table. */
	public static final int MAX_BLOCKS = 8;

	private MixerTables() {
	}

	/**
	 * The table a mixer block belongs to. A Master ends its table, even with more blocks on its right; where no Master is
	 * known, the row is cut every {@link #MAX_BLOCKS} blocks from the left.
	 *
	 * @param pos the block
	 * @param facing where its front looks
	 * @param sameModule whether a position holds a block of the same model facing the same way
	 * @param master whether the block at a position is the Master of its table
	 * @return its table
	 */
	public static Table tableOf(DevicePos pos, Facing4 facing, Predicate<DevicePos> sameModule,
			Predicate<DevicePos> master) {
		Predicate<DevicePos> goesOn = sameModule.and(master.negate());
		DevicePos leftmost = pos;
		int index = 0;
		while (goesOn.test(step(leftmost, facing, -1))) {
			leftmost = step(leftmost, facing, -1);
			index++;
		}
		DevicePos at = step(leftmost, facing, index / MAX_BLOCKS * MAX_BLOCKS);
		List<DevicePos> blocks = new ArrayList<>(List.of(at));
		while (blocks.size() < MAX_BLOCKS && !master.test(at) && sameModule.test(step(at, facing, 1))) {
			at = step(at, facing, 1);
			blocks.add(at);
		}
		return new Table(List.copyOf(blocks));
	}

	/**
	 * Every table of the row a mixer block stands in, left to right seen from the front.
	 *
	 * @param pos a block of the row
	 * @param facing where its front looks
	 * @param sameModule whether a position holds a block of the same model facing the same way
	 * @param master whether the block at a position is the Master of its table
	 * @return the tables, empty when {@code pos} holds no such block
	 */
	public static List<Table> rowOf(DevicePos pos, Facing4 facing, Predicate<DevicePos> sameModule,
			Predicate<DevicePos> master) {
		DevicePos at = pos;
		while (sameModule.test(step(at, facing, -1))) {
			at = step(at, facing, -1);
		}
		List<Table> tables = new ArrayList<>();
		while (sameModule.test(at)) {
			Table table = tableOf(at, facing, sameModule, master);
			tables.add(table);
			at = step(table.master(), facing, 1);
		}
		return List.copyOf(tables);
	}

	/**
	 * Every table of a row once a block is placed in it. The block joins the table on its left, then the one on its
	 * right, each only if the whole still fits in one table; the tables already there are never cut.
	 *
	 * @param fresh the block just placed
	 * @param facing where its front looks
	 * @param sameModule whether a position holds a block of the same model facing the same way
	 * @param master whether the block at a position was the Master of its table before
	 * @return the tables, left to right seen from the front
	 */
	public static List<Table> rowWith(DevicePos fresh, Facing4 facing, Predicate<DevicePos> sameModule,
			Predicate<DevicePos> master) {
		Predicate<DevicePos> others = sameModule.and(at -> !at.equals(fresh));
		DevicePos left = step(fresh, facing, -1);
		int onLeft = sizeAt(left, facing, others, master);
		boolean joinsLeft = onLeft < MAX_BLOCKS;
		int soFar = joinsLeft ? onLeft + 1 : 1;
		boolean joinsRight = soFar + sizeAt(step(fresh, facing, 1), facing, others, master) <= MAX_BLOCKS;
		return rowOf(fresh, facing, sameModule, at -> {
			if (at.equals(left)) {
				return !joinsLeft;
			}
			return at.equals(fresh) ? !joinsRight : master.test(at);
		});
	}

	/** How many blocks the table at {@code pos} holds, 0 when no such block is there. */
	private static int sizeAt(DevicePos pos, Facing4 facing, Predicate<DevicePos> sameModule,
			Predicate<DevicePos> master) {
		return sameModule.test(pos) ? tableOf(pos, facing, sameModule, master).blocks().size() : 0;
	}

	private static DevicePos step(DevicePos from, Facing4 facing, int count) {
		return new DevicePos(from.x() + facing.rightX() * count, from.y(), from.z() + facing.rightZ() * count);
	}

	/**
	 * One table: its blocks, left to right seen from the front.
	 *
	 * @param blocks the blocks, never empty
	 */
	public record Table(List<DevicePos> blocks) {
		/**
		 * The Master block: the last one.
		 *
		 * @return its position
		 */
		public DevicePos master() {
			return blocks.getLast();
		}

		/**
		 * Where a block sits in the table.
		 *
		 * @param pos the block
		 * @return its index from the left, or -1 when it is not in this table
		 */
		public int indexOf(DevicePos pos) {
			return blocks.indexOf(pos);
		}
	}
}
