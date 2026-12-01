package com.ravecraft.mod.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Right clicks of a mock player, through the same path as a real one. */
final class Clicks {
	private Clicks() {
	}

	/** An online player in survival, standing near the test. */
	static ServerPlayer player(GameTestHelper h) {
		ServerPlayer player = SharedQueueGameTest.online(h, 2);
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	/** Clicks the top of the block at {@code pos} with {@code stack} in the main hand. */
	static InteractionResult click(GameTestHelper h, ServerPlayer player, BlockPos pos, ItemStack stack,
			boolean sneaking) {
		BlockPos at = h.absolutePos(pos);
		return clickAt(h, player, at, Vec3.atCenterOf(at).add(0, 0.5, 0), stack, sneaking);
	}

	/** Clicks the top of the block at {@code pos} with what {@code hand} holds. */
	static InteractionResult clickWith(GameTestHelper h, ServerPlayer player, BlockPos pos, InteractionHand hand) {
		BlockPos at = h.absolutePos(pos);
		return player.gameMode.useItemOn(player, h.getLevel(), player.getItemInHand(hand), hand,
				new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false));
	}

	/** Clicks the exact point {@code hit} of the block at the absolute position {@code at}. */
	static InteractionResult clickAt(GameTestHelper h, ServerPlayer player, BlockPos at, Vec3 hit, ItemStack stack,
			boolean sneaking) {
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		player.setShiftKeyDown(sneaking);
		InteractionResult result = player.gameMode.useItemOn(player, h.getLevel(), stack, InteractionHand.MAIN_HAND,
				new BlockHitResult(hit, Direction.UP, at, false));
		player.setShiftKeyDown(false);
		return result;
	}
}
