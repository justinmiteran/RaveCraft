package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClipFace;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * A cable started at a device whose chunk is no longer loaded. It sits in the package of {@link PendingCables} to
 * start a cable where no player could click: in a chunk far from every test.
 */
public class PendingCablesGameTest {
	private static final BlockPos FLOOR = new BlockPos(1, 1, 1);
	private static final BlockPos DEVICE = new BlockPos(3, 2, 1);
	/** How far away the start is: far from every loaded chunk. */
	private static final int FAR = 100_000;

	/** A player standing on the floor, a stack of cables in hand. */
	private static ServerPlayer player(GameTestHelper h) {
		ServerPlayer player = h.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		Vec3 feet = Vec3.atBottomCenterOf(h.absolutePos(FLOOR.above()));
		player.setPos(feet.x, feet.y, feet.z);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.AUDIO_CABLE, 8));
		return player;
	}

	/** A start far away, in a chunk that is not loaded. */
	private static BlockPos farStart(GameTestHelper h) {
		BlockPos far = h.absolutePos(FLOOR).offset(FAR, 0, 0);
		h.assertFalse(CableChanges.loaded(h.getLevel(), far), "the far start should not be loaded");
		return far;
	}

	/** A clip on top of the floor block, under the player. */
	private static Clip clipOnFloor(GameTestHelper h) {
		BlockPos floor = h.absolutePos(FLOOR);
		return Clip.on(CableDevice.pos(floor), ClipFace.UP, new Vec(floor.getX() + 0.5, floor.getY() + 1,
				floor.getZ() + 0.5));
	}

	private static void leave(GameTestHelper h, ServerPlayer player) {
		PendingCables.cancel(player);
		h.getLevel().getServer().getPlayerList().remove(player);
	}

	@GameTest
	public void aStartWhoseChunkUnloadedIsKept(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		ServerPlayer player = player(h);
		PendingCables.start(player, farStart(h), 0, Segment.NO_COLOR);
		PendingCables.addClip(player, clipOnFloor(h), true);
		PendingCables.tick(h.getLevel().getServer());
		h.assertTrue(PendingCables.of(player).isPresent(), "the cable should still be started");
		leave(h, player);
		h.succeed();
	}

	@GameTest
	public void anUnloadedStartIsStillTooFarWithoutClips(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		ServerPlayer player = player(h);
		PendingCables.start(player, farStart(h), 0, Segment.NO_COLOR);
		PendingCables.tick(h.getLevel().getServer());
		h.assertFalse(PendingCables.of(player).isPresent(), "a start that far should be let go");
		leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aCableIsNotLaidFromAnUnloadedStart(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		h.setBlock(DEVICE.below(), Blocks.STONE);
		h.setBlock(DEVICE, ModBlocks.RUBBER_TOP);
		ServerPlayer player = player(h);
		PendingCables.start(player, farStart(h), 0, Segment.NO_COLOR);
		PendingCables.addClip(player, clipOnFloor(h), true);
		BlockPos device = h.absolutePos(DEVICE);
		InteractionResult result = CableGesture.click(player, player.getMainHandItem(), device,
				Vec3.atCenterOf(device));
		h.assertValueEqual(result, InteractionResult.CONSUME, "the click");
		h.assertTrue(PendingCables.of(player).isPresent(), "the cable should still be started");
		h.assertValueEqual(PendingCables.of(player).orElseThrow().clips().size(), 1, "clips kept");
		h.assertTrue(CableNetwork.get(h.getLevel()).graph().segments(CableDevice.pos(device)).isEmpty(),
				"no cable laid");
		leave(h, player);
		h.succeed();
	}

	private static int carried(ServerPlayer player) {
		return player.getInventory().getNonEquipmentItems().stream()
				.filter(stack -> stack.is(ModItems.AUDIO_CABLE)).mapToInt(ItemStack::getCount).sum();
	}

	@GameTest
	public void stoppingGivesBackTheClipsOfAnUnloadedStart(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		ServerPlayer player = player(h);
		PendingCables.start(player, farStart(h), 0, Segment.NO_COLOR);
		PendingCables.addClip(player, clipOnFloor(h), true);
		int before = carried(player);
		PendingCables.stopping(h.getLevel().getServer());
		h.assertFalse(PendingCables.of(player).isPresent(), "the lay is gone");
		h.assertValueEqual(carried(player), before + 1, "the clip is refunded");
		leave(h, player);
		h.succeed();
	}

	@GameTest
	public void stoppingLeavesALooseEndAtALoadedStart(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		h.setBlock(DEVICE.below(), Blocks.STONE);
		h.setBlock(DEVICE, ModBlocks.RUBBER_TOP);
		ServerPlayer player = player(h);
		BlockPos device = h.absolutePos(DEVICE);
		PendingCables.start(player, device, 0, Segment.NO_COLOR);
		PendingCables.addClip(player, clipOnFloor(h), true);
		PendingCables.stopping(h.getLevel().getServer());
		h.assertFalse(PendingCables.of(player).isPresent(), "the lay is gone");
		h.assertTrue(CableNetwork.get(h.getLevel()).graph().allLoose().stream()
				.anyMatch(cable -> cable.socket().pos().equals(CableDevice.pos(device))), "a loose cable");
		leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aClipInAnUnloadedChunkIsKeptWithoutLoadingIt(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		ServerPlayer player = player(h);
		BlockPos far = farStart(h);
		PendingCables.start(player, h.absolutePos(FLOOR), 0, Segment.NO_COLOR);
		Clip farClip = Clip.on(CableDevice.pos(far), ClipFace.UP, new Vec(far.getX() + 0.5, far.getY() + 1, far.getZ() + 0.5));
		PendingCables.addClip(player, farClip, true);
		var kept = CableGesture.keepHeld(player, PendingCables.of(player).orElseThrow());
		h.assertValueEqual(kept.size(), 1, "clips kept");
		h.assertFalse(CableChanges.loaded(h.getLevel(), far), "the chunk was not loaded for it");
		leave(h, player);
		h.succeed();
	}
}
