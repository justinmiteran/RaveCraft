package com.ravecraft.mod.world.speaker;

import com.ravecraft.mod.core.speaker.ColumnAngles;
import com.ravecraft.mod.core.speaker.ColumnRules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;

/**
 * The line array columns of a level, found by walking their blocks from a module. Called only on events (placement,
 * break, neighbour change, angle change), never per tick; each walk reads at most {@link ColumnRules#MAX_MODULES}
 * blocks up and as many down.
 */
public final class LineColumns {
	// shortcut: 10 tilted models 4 degrees apart, until Task 8 draws the final ones.
	private static final int AIM_BUCKET_DEG = 4;
	private static final int MAX_AIM = 9;

	private LineColumns() {
	}

	/**
	 * A column as found in the level.
	 *
	 * @param column its size, its head and whether it is held
	 * @param modules the positions of its modules, from top to bottom
	 */
	public record Found(ColumnRules.Column column, List<BlockPos> modules) {
		/**
		 * A column, its modules kept as given.
		 *
		 * @param column its size, its head and whether it is held
		 * @param modules the positions of its modules, from top to bottom
		 */
		public Found {
			modules = List.copyOf(modules);
		}
	}

	/**
	 * The column the module at {@code module} belongs to.
	 *
	 * @param level the level
	 * @param module a module's position
	 * @return its column; held from above when both a bumper and a festival sub hold it
	 */
	public static Found of(BlockGetter level, BlockPos module) {
		List<BlockPos> modules = new ArrayList<>();
		for (int up = count(level, module.above(), Direction.UP); up > 0; up--) {
			modules.add(module.above(up).immutable());
		}
		modules.add(module.immutable());
		int down = count(level, module.below(), Direction.DOWN);
		for (int i = 1; i <= down; i++) {
			modules.add(module.below(i).immutable());
		}
		int size = modules.size();
		if (anchors(level, modules.getFirst().above(), Direction.DOWN)) {
			return new Found(new ColumnRules.Column(size, 0, true), modules);
		}
		boolean standing = anchors(level, modules.getLast().below(), Direction.UP);
		return new Found(new ColumnRules.Column(size, standing ? size - 1 : 0, standing), modules);
	}

	/**
	 * How many modules follow one another from {@code from} towards {@code direction}.
	 *
	 * @param level the level
	 * @param from the first position looked at
	 * @param direction where to walk
	 * @return the modules found, at most {@link ColumnRules#MAX_MODULES}
	 */
	public static int count(BlockGetter level, BlockPos from, Direction direction) {
		int modules = 0;
		while (modules < ColumnRules.MAX_MODULES
				&& level.getBlockEntity(from.relative(direction, modules)) instanceof PlacedLineModule) {
			modules++;
		}
		return modules;
	}

	/**
	 * Shows on each module of the column at {@code module} whether it is the head and where it aims. Does nothing on a
	 * client, or when there is no module there.
	 *
	 * @param level the level
	 * @param module a position in the column
	 */
	public static void refresh(Level level, BlockPos module) {
		if (level.isClientSide() || !(level.getBlockEntity(module) instanceof PlacedLineModule)) {
			return;
		}
		Found found = of(level, module);
		List<PlacedLineModule> placed = found.modules().stream()
				.map(pos -> (PlacedLineModule) level.getBlockEntity(pos)).toList();
		List<Integer> angles = ColumnAngles.cumulative(placed.stream().map(PlacedLineModule::step).toList());
		ColumnRules.Column column = found.column();
		for (int i = 0; i < placed.size(); i++) {
			boolean head = column.anchored() && i == column.headIndex();
			placed.get(i).show(head, ColumnAngles.aimBucket(angles.get(i), AIM_BUCKET_DEG, MAX_AIM));
		}
	}

	private static boolean anchors(BlockGetter level, BlockPos pos, Direction modules) {
		return level.getBlockState(pos).getBlock() instanceof ColumnAnchor anchor && anchor.anchors(modules);
	}
}
