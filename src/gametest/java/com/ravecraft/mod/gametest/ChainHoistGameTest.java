package com.ravecraft.mod.gametest;

import com.ravecraft.mod.block.LineArrayBlock;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import java.util.Map;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The chain hoist: where it hangs, what hangs from it, and what is left when a part of it goes. */
public class ChainHoistGameTest {
	private static final BlockPos HOIST = new BlockPos(3, 6, 3);
	private static final int CHAIN = 3;
	private static final int SPEAKERS = 2;
	/** Reaches the items of a whole column from its middle. */
	private static final double REACH = 5;

	/**
	 * Hangs a motor at {@code hoist} under stone, {@code chain} blocks of chain, a bumper and its speakers. Goes from the
	 * bottom up, since a block checks what it hangs from only when that changes: each one must hold under the next.
	 */
	static void hoisted(GameTestHelper h, BlockPos hoist, int chain, int speakers) {
		BlockPos bumper = hoist.below(chain + 1);
		for (int place = speakers; place >= 1; place--) {
			h.setBlock(bumper.below(place), LineArrayBlocks.SPEAKER.defaultBlockState().setValue(LineArrayBlock.PLACE, place));
		}
		h.setBlock(bumper, LineArrayBlocks.BUMPER);
		for (int i = chain; i >= 1; i--) {
			h.setBlock(hoist.below(i), LineArrayBlocks.HOIST_CHAIN);
		}
		h.setBlock(hoist, LineArrayBlocks.HOIST);
		h.setBlock(hoist.above(), Blocks.STONE);

		h.assertBlockPresent(LineArrayBlocks.HOIST, hoist);
		for (int i = 1; i <= chain; i++) {
			h.assertBlockPresent(LineArrayBlocks.HOIST_CHAIN, hoist.below(i));
		}
		h.assertBlockPresent(LineArrayBlocks.BUMPER, bumper);
		for (int place = 1; place <= speakers; place++) {
			h.assertBlockPresent(LineArrayBlocks.SPEAKER, bumper.below(place));
		}
	}

	@GameTest
	public void hangsFromCeilingAndTruss(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		BlockPos ceiling = new BlockPos(1, 4, 1);
		for (Block support : new Block[] {Blocks.STONE, ModBlocks.SPEAKER_TRUSS}) {
			for (Block hung : new Block[] {LineArrayBlocks.HOIST, LineArrayBlocks.BUMPER}) {
				h.setBlock(ceiling.below(), Blocks.AIR);
				h.setBlock(ceiling, support);
				LineArrayGameTest.hang(h, player, ceiling, new ItemStack(hung));
				h.assertBlockPresent(hung, ceiling.below());
			}
		}
		h.setBlock(ceiling.below(), LineArrayBlocks.HOIST);
		LineArrayGameTest.hang(h, player, ceiling.below(), new ItemStack(LineArrayBlocks.BUMPER));
		h.assertBlockPresent(LineArrayBlocks.BUMPER, ceiling.below(2));

		BlockPos pane = new BlockPos(5, 4, 5);
		h.setBlock(pane, Blocks.GLASS_PANE);
		ItemStack kept = new ItemStack(LineArrayBlocks.HOIST);
		LineArrayGameTest.hang(h, player, pane, kept);
		h.assertBlockPresent(Blocks.AIR, pane.below());
		h.setBlock(pane, Blocks.STONE);
		Clicks.click(h, player, pane, kept, false);
		h.assertBlockPresent(Blocks.AIR, pane.above());
		h.assertValueEqual(kept.getCount(), 1, "refused hoist kept");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void brokenChainDropsTheColumn(GameTestHelper h) {
		hoisted(h, HOIST, CHAIN, SPEAKERS);
		h.getLevel().destroyBlock(h.absolutePos(HOIST.below(2)), true);
		h.assertBlockPresent(LineArrayBlocks.HOIST, HOIST);
		h.assertBlockPresent(LineArrayBlocks.HOIST_CHAIN, HOIST.below());
		assertEmpty(h, HOIST.below(2));
		h.assertValueEqual(takeItems(h), Map.of(LineArrayBlocks.BUMPER.asItem(), 1,
				LineArrayBlocks.SPEAKER.asItem(), SPEAKERS), "items of a broken chain");
		h.succeed();
	}

	@GameTest
	public void brokenHoistLeavesNoChain(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		hoisted(h, HOIST, CHAIN, SPEAKERS);
		player.gameMode.destroyBlock(h.absolutePos(HOIST));
		assertEmpty(h, HOIST);
		h.assertValueEqual(takeItems(h), Map.of(LineArrayBlocks.HOIST.asItem(), 1, LineArrayBlocks.BUMPER.asItem(), 1,
				LineArrayBlocks.SPEAKER.asItem(), SPEAKERS), "items of a hoist broken in survival");

		hoisted(h, HOIST, CHAIN, SPEAKERS);
		player.setGameMode(GameType.CREATIVE);
		player.gameMode.destroyBlock(h.absolutePos(HOIST));
		assertEmpty(h, HOIST);
		h.assertValueEqual(takeItems(h), Map.of(LineArrayBlocks.BUMPER.asItem(), 1,
				LineArrayBlocks.SPEAKER.asItem(), SPEAKERS), "items of a hoist broken in creative");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void pickedChainGivesTheHoist(GameTestHelper h) {
		hoisted(h, HOIST, 1, 0);
		BlockPos chain = HOIST.below();
		ItemStack picked = h.getBlockState(chain).getCloneItemStack(h.getLevel(), h.absolutePos(chain), false);
		h.assertTrue(picked.is(LineArrayBlocks.HOIST.asItem()), "a chain is picked as its hoist, got " + picked);
		h.succeed();
	}

	/** Nothing is left of the test column from {@code top} down. */
	private static void assertEmpty(GameTestHelper h, BlockPos top) {
		for (BlockPos pos = top; pos.getY() >= HOIST.getY() - CHAIN - 1 - SPEAKERS; pos = pos.below()) {
			h.assertBlockPresent(Blocks.AIR, pos);
		}
	}

	/** Counts the items lying around the test column, then removes them. */
	private static Map<Item, Integer> takeItems(GameTestHelper h) {
		var items = h.getEntities(EntityTypes.ITEM, HOIST.below(CHAIN), REACH);
		Map<Item, Integer> counts = items.stream().map(ItemEntity::getItem)
				.collect(Collectors.toMap(ItemStack::getItem, ItemStack::getCount, Integer::sum));
		items.forEach(ItemEntity::discard);
		return counts;
	}
}
