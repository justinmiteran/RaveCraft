package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.Clicks.click;

import com.ravecraft.mod.block.BumperBlock;
import com.ravecraft.mod.block.LineModuleBlock;
import com.ravecraft.mod.blockentity.LineModuleBlockEntity;
import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.world.speaker.LineColumns;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Line array columns: hanging under a bumper, standing on a festival sub, their head, their limit and their cut. */
public class LineArrayGameTest {
	private static final BlockPos SUB = new BlockPos(1, 1, 1);
	/** The highest block a column of {@link ColumnRules#MAX_MODULES} plus its bumper and ceiling reaches. */
	private static final int TOP = 19;

	@GameTest
	public void hangsUnderBumper(GameTestHelper h) {
		BlockPos bumper = new BlockPos(1, 6, 1);
		h.setBlock(bumper.above(), Blocks.STONE);
		h.setBlock(bumper, LineArrayBlocks.BUMPER.defaultBlockState().setValue(BumperBlock.FACING, Direction.EAST));
		ServerPlayer player = Clicks.player(h);
		for (int i = 0; i < 3; i++) {
			hang(h, player, bumper.below(i), new ItemStack(LineArrayBlocks.MODULE));
		}
		for (int i = 1; i <= 3; i++) {
			h.assertBlockPresent(LineArrayBlocks.MODULE, bumper.below(i));
			h.assertBlockProperty(bumper.below(i), LineModuleBlock.HEAD, i == 1);
			h.assertBlockProperty(bumper.below(i), LineModuleBlock.FACING, Direction.EAST);
		}
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void standsOnFestivalSub(GameTestHelper h) {
		h.setBlock(SUB.below(), Blocks.STONE);
		h.setBlock(SUB, LineArrayBlocks.FESTIVAL_SUB, Direction.WEST);
		ServerPlayer player = Clicks.player(h);
		for (int i = 0; i < 3; i++) {
			click(h, player, SUB.above(i), new ItemStack(LineArrayBlocks.MODULE), false);
		}
		for (int i = 1; i <= 3; i++) {
			h.assertBlockPresent(LineArrayBlocks.MODULE, SUB.above(i));
			h.assertBlockProperty(SUB.above(i), LineModuleBlock.HEAD, i == 1);
			h.assertBlockProperty(SUB.above(i), LineModuleBlock.FACING, Direction.WEST);
		}
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void seventeenthIsRefused(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		h.setBlock(SUB.below(), Blocks.STONE);
		h.setBlock(SUB, LineArrayBlocks.FESTIVAL_SUB);
		for (int i = 1; i <= ColumnRules.MAX_MODULES; i++) {
			h.setBlock(SUB.above(i), LineArrayBlocks.MODULE);
		}
		ItemStack onTop = new ItemStack(LineArrayBlocks.MODULE);
		click(h, player, SUB.above(ColumnRules.MAX_MODULES), onTop, false);
		h.assertBlockPresent(Blocks.AIR, SUB.above(ColumnRules.MAX_MODULES + 1));
		h.assertValueEqual(onTop.getCount(), 1, "17th module kept on a ground column");

		BlockPos bumper = new BlockPos(3, ColumnRules.MAX_MODULES + 1, 3);
		h.setBlock(bumper.above(), Blocks.STONE);
		h.setBlock(bumper, LineArrayBlocks.BUMPER);
		for (int i = 1; i <= ColumnRules.MAX_MODULES; i++) {
			h.setBlock(bumper.below(i), LineArrayBlocks.MODULE);
		}
		ItemStack below = new ItemStack(LineArrayBlocks.MODULE);
		hang(h, player, bumper.below(ColumnRules.MAX_MODULES), below);
		h.assertBlockPresent(Blocks.AIR, bumper.below(ColumnRules.MAX_MODULES + 1));
		h.assertValueEqual(below.getCount(), 1, "17th module kept under a hanging column");
		SharedQueueGameTest.leave(h, player);
		clear(h, SUB);
		clear(h, bumper.atY(0));
		h.succeed();
	}

	@GameTest
	public void moduleNotUnderBumperIsRefused(GameTestHelper h) {
		BlockPos ceiling = new BlockPos(1, 4, 1);
		h.setBlock(ceiling, Blocks.STONE);
		h.setBlock(SUB.below(), Blocks.STONE);
		ServerPlayer player = Clicks.player(h);
		ItemStack module = new ItemStack(LineArrayBlocks.MODULE);
		hang(h, player, ceiling, module);
		h.assertBlockPresent(Blocks.AIR, ceiling.below());
		click(h, player, SUB.below(), module, false);
		h.assertBlockPresent(Blocks.AIR, SUB);
		h.assertValueEqual(module.getCount(), 1, "module kept");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void bumperLosingSupportDropsColumn(GameTestHelper h) {
		BlockPos bumper = new BlockPos(1, 5, 1);
		h.setBlock(bumper.above(), Blocks.STONE);
		h.setBlock(bumper, LineArrayBlocks.BUMPER);
		for (int i = 1; i <= 3; i++) {
			h.setBlock(bumper.below(i), LineArrayBlocks.MODULE);
		}
		h.getLevel().destroyBlock(h.absolutePos(bumper.above()), false);
		for (int i = 0; i <= 3; i++) {
			h.assertBlockPresent(Blocks.AIR, bumper.below(i));
		}
		h.assertItemEntityCountIs(LineArrayBlocks.BUMPER.asItem(), bumper, 3, 1);
		h.assertValueEqual(count(h, LineArrayBlocks.MODULE, bumper), 3, "modules dropped");
		h.succeed();
	}

	@GameTest
	public void middleBreakSplitsColumn(GameTestHelper h) {
		BlockPos bumper = new BlockPos(1, 9, 1);
		h.setBlock(bumper.above(), Blocks.STONE);
		h.setBlock(bumper, LineArrayBlocks.BUMPER);
		for (int i = 1; i <= 8; i++) {
			h.setBlock(bumper.below(i), LineArrayBlocks.MODULE);
		}
		h.getLevel().destroyBlock(h.absolutePos(bumper.below(4)), false);
		h.assertBlockProperty(bumper.below(1), LineModuleBlock.HEAD, true);
		for (int i = 5; i <= 8; i++) {
			h.assertBlockPresent(LineArrayBlocks.MODULE, bumper.below(i));
			h.assertBlockProperty(bumper.below(i), LineModuleBlock.HEAD, false);
		}
		LineColumns.Found lower = LineColumns.of(h.getLevel(), h.absolutePos(bumper.below(6)));
		h.assertTrue(lower.column().cut(), "the lower part is cut");
		h.assertValueEqual(lower.modules().size(), 4, "the lower part has four modules");
		h.assertFalse(LineColumns.of(h.getLevel(), h.absolutePos(bumper.below(2))).column().cut(),
				"the upper part still hangs");
		clear(h, bumper.atY(0));
		h.succeed();
	}

	@GameTest
	public void brokenModuleComesBackAtZero(GameTestHelper h) {
		h.setBlock(SUB.below(), Blocks.STONE);
		h.setBlock(SUB, LineArrayBlocks.FESTIVAL_SUB);
		ServerPlayer player = Clicks.player(h);
		click(h, player, SUB, new ItemStack(LineArrayBlocks.MODULE), false);
		h.getBlockEntity(SUB.above(), LineModuleBlockEntity.class).setStep(3);
		h.assertValueEqual(h.getBlockEntity(SUB.above(), LineModuleBlockEntity.class).step(), 3, "step set");
		h.getLevel().destroyBlock(h.absolutePos(SUB.above()), true);
		List<ItemEntity> drops = h.getEntities(EntityTypes.ITEM, SUB.above(), 2);
		h.assertValueEqual(drops.size(), 1, "one drop");
		ItemStack dropped = drops.getFirst().getItem().copy();
		drops.getFirst().discard();
		click(h, player, SUB, dropped, false);
		h.assertValueEqual(h.getBlockEntity(SUB.above(), LineModuleBlockEntity.class).step(), 0, "back at 0");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	/** Clicks the bottom face of the block at {@code pos} with {@code stack}. */
	private static void hang(GameTestHelper h, ServerPlayer player, BlockPos pos, ItemStack stack) {
		BlockPos at = h.absolutePos(pos);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		player.gameMode.useItemOn(player, h.getLevel(), stack, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(at).add(0, -0.5, 0), Direction.DOWN, at, false));
	}

	/** How many {@code block} items lie around {@code pos}. */
	private static int count(GameTestHelper h, Block block, BlockPos pos) {
		return h.getEntities(EntityTypes.ITEM, pos, 4).stream().map(ItemEntity::getItem)
				.filter(stack -> stack.is(block.asItem())).mapToInt(ItemStack::getCount).sum();
	}

	/** Empties the column above {@code base}, past the test's bounds, without drops or neighbour updates. */
	private static void clear(GameTestHelper h, BlockPos base) {
		for (int y = TOP; y >= base.getY(); y--) {
			h.getLevel().setBlock(h.absolutePos(base.atY(y)), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
		}
	}
}
