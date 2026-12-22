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
	 * The table a mixer block belongs to.
	 *
	 * @param pos the block
	 * @param facing where its front looks
	 * @param sameModule whether a position holds a block of the same model facing the same way
	 * @return its table
	 */
	public static Table tableOf(DevicePos pos, Facing4 facing, Predicate<DevicePos> sameModule) {
		DevicePos leftmost = pos;
		int index = 0;
		while (sameModule.test(step(leftmost, facing, -1))) {
			leftmost = step(leftmost, facing, -1);
			index++;
		}
		DevicePos first = step(leftmost, facing, index / MAX_BLOCKS * MAX_BLOCKS);
		List<DevicePos> blocks = new ArrayList<>();
		for (DevicePos at = first; blocks.size() < MAX_BLOCKS && sameModule.test(at); at = step(at, facing, 1)) {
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
	 * @return the tables, empty when {@code pos} holds no such block
	 */
	public static List<Table> rowOf(DevicePos pos, Facing4 facing, Predicate<DevicePos> sameModule) {
		DevicePos at = pos;
		while (sameModule.test(step(at, facing, -1))) {
			at = step(at, facing, -1);
		}
		List<Table> tables = new ArrayList<>();
		while (sameModule.test(at)) {
			Table table = tableOf(at, facing, sameModule);
			tables.add(table);
			at = step(table.master(), facing, 1);
		}
		return List.copyOf(tables);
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
