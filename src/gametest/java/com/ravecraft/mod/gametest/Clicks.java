package com.ravecraft.mod.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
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

	/** An online player in survival, standing at {@code pos}, who remembers the messages. */
	static Reader reader(GameTestHelper h, BlockPos pos) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "remote-player"), false);
		Reader player = new Reader(h, cookie);
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		h.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		player.setPos(Vec3.atBottomCenterOf(h.absolutePos(pos)));
		return player;
	}

	/** Ends the wait of the tripod or the hoist at {@code pos} after its last step. */
	static void rested(GameTestHelper h, BlockPos pos) {
		h.getLevel().getBlockTicks().clearArea(new BoundingBox(h.absolutePos(pos)));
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
