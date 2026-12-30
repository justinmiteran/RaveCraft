package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.CableGestureGameTest.FLOOR;
import static com.ravecraft.mod.gametest.CableGestureGameTest.PLAYER;
import static com.ravecraft.mod.gametest.CableGestureGameTest.RED;
import static com.ravecraft.mod.gametest.CableGestureGameTest.SUB;
import static com.ravecraft.mod.gametest.CableGestureGameTest.TOO_FAR;
import static com.ravecraft.mod.gametest.CableGestureGameTest.TOP;
import static com.ravecraft.mod.gametest.CableGestureGameTest.at;
import static com.ravecraft.mod.gametest.CableGestureGameTest.cables;
import static com.ravecraft.mod.gametest.CableGestureGameTest.carried;
import static com.ravecraft.mod.gametest.CableGestureGameTest.clickSocket;
import static com.ravecraft.mod.gametest.CableGestureGameTest.devices;
import static com.ravecraft.mod.gametest.CableGestureGameTest.pending;
import static com.ravecraft.mod.gametest.CableGestureGameTest.socket;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.LocalCables;
import com.ravecraft.mod.world.cable.PendingCables;
import java.util.Collections;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Fixing a cable to blocks with clips while laying it, and getting the clips back. */
public class CableClipGestureGameTest {
	private static Clip clipOn(GameTestHelper h, BlockPos block) {
		BlockPos at = h.absolutePos(block);
		return new Clip(CableDevice.pos(at), ClipFace.UP, new Vec(at.getX() + 0.5, at.getY() + 1 + Pixels.ONE, at.getZ() + 0.5));
	}

	private static void layClips(GameTestHelper h, int color, int count) {
		List<Clip> clips = Collections.nCopies(count, clipOn(h, FLOOR));
		ConnectResult result = CableNetworkGameTest.network(h).connect(h.absolutePos(PLAYER), 0, h.absolutePos(TOP), 0,
				color, clips);
		h.assertValueEqual(result, ConnectResult.CONNECTED, "cable with clips");
	}

	@GameTest
	public void aClipIsFixedToAWallAndUsesOneCable(GameTestHelper h) {
		devices(h);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(3);
		Clicks.click(h, player, PLAYER, stack, false);
		Clicks.click(h, player, FLOOR, stack, false);
		h.assertValueEqual(stack.getCount(), 2, "cables after a clip");
		Clicks.click(h, player, TOP, stack, false);
		h.assertValueEqual(stack.getCount(), 1, "cables after laying");
		List<Clip> clips = at(h, TOP, 0).orElseThrow().clips();
		h.assertValueEqual(clips.size(), 1, "clips");
		h.assertValueEqual(clips.get(0).host(), CableDevice.pos(h.absolutePos(FLOOR)), "host of the clip");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void cancellingGivesBackTheClips(GameTestHelper h) {
		devices(h);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(3);
		Clicks.click(h, player, PLAYER, stack, false);
		h.setBlock(FLOOR.east(), Blocks.STONE);
		Clicks.click(h, player, FLOOR, stack, false);
		Clicks.click(h, player, FLOOR.east(), stack, false);
		h.assertValueEqual(stack.getCount(), 1, "cables after two clips");
		PendingCables.of(h.getLevel().getServer()).cancel(player);
		pending(h, player, false, "after cancelling");
		h.assertValueEqual(carried(player, Segment.NO_COLOR), 3, "cables back");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aClipOnGlassPaneIsRefused(GameTestHelper h) {
		devices(h);
		h.setBlock(FLOOR.east(), Blocks.GLASS_PANE);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(3);
		Clicks.click(h, player, PLAYER, stack, false);
		Clicks.click(h, player, FLOOR.east(), stack, false);
		h.assertValueEqual(stack.getCount(), 3, "cables after a refused clip");
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().size(), 0, "clips");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aClipTooFarFromTheLastPointIsRefused(GameTestHelper h) {
		devices(h);
		BlockPos far = SUB.above(TOO_FAR);
		h.setBlock(far, Blocks.STONE);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(3);
		Clicks.click(h, player, PLAYER, stack, false);
		Clicks.click(h, player, far, stack, false);
		h.assertValueEqual(stack.getCount(), 3, "cables after a refused clip");
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().size(), 0, "clips");
		h.setBlock(far, Blocks.AIR);
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aClipWithNoWayAroundTheBlocksIsRefused(GameTestHelper h) {
		devices(h);
		BlockPos host = FLOOR.above(4);
		BlockPos.betweenClosed(host.offset(-1, 0, -1), host.offset(1, 2, 1)).forEach(pos -> h.setBlock(pos, Blocks.STONE));
		h.setBlock(host.above(), Blocks.AIR);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(4);
		Clicks.click(h, player, PLAYER, stack, false);
		Clicks.click(h, player, host.above(2), stack, false);
		h.assertValueEqual(stack.getCount(), 3, "cables after a clip on the roof");
		Clicks.click(h, player, host, stack, false);
		h.assertValueEqual(stack.getCount(), 3, "cables after a clip in the closed room");
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().size(), 1, "clips");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void unplugGivesBackOneItemPerClipAndOne(GameTestHelper h) {
		devices(h);
		layClips(h, RED, 2);
		ServerPlayer player = Clicks.player(h);
		clickSocket(h, player, PLAYER, 0, ItemStack.EMPTY);
		h.assertValueEqual(carried(player, RED), 3, "red cables carried");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void breakingADeviceLeavesItsClipsHanging(GameTestHelper h) {
		devices(h);
		layClips(h, RED, 2);
		h.getLevel().destroyBlock(h.absolutePos(TOP), false);
		h.runAfterDelay(3, () -> {
			h.assertValueEqual(CableNetworkGameTest.dropped(h, RED), 0, "red cables dropped");
			var hanging = CableNetworkGameTest.network(h).graph().loose().at(socket(h, PLAYER, 0));
			h.assertValueEqual(hanging.map(cable -> cable.clips().size()).orElse(0), 2, "clips left hanging");
			h.succeed();
		});
	}

	@GameTest
	public void aVanishedStartGivesBackTheClips(GameTestHelper h) {
		devices(h);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(3);
		Clicks.click(h, player, PLAYER, stack, false);
		Clicks.click(h, player, FLOOR, stack, false);
		h.destroyBlock(PLAYER);
		PendingCables.of(h.getLevel().getServer()).tick();
		pending(h, player, false, "after the start device broke");
		h.assertValueEqual(carried(player, Segment.NO_COLOR), 3, "cables back");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	/**
	 * On the client, a click on a block while a cable is started is the cable's: the other hand must not run too.
	 *
	 * @param h the test
	 */
	@GameTest
	public void aClientClipClickLeavesTheOtherHandAlone(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		Player player = h.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, cables(3));
		BlockPos at = h.absolutePos(FLOOR);
		UseOnContext click = new UseOnContext(player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false));
		h.assertValueEqual(AudioCableItem.clientClick(player, click, LocalCables.NONE), InteractionResult.PASS,
				"with no cable started");
		LocalCables started = new LocalCables() {
			@Override
			public boolean started(Player clicking, int color) {
				return clicking == player && color == Segment.NO_COLOR;
			}
		};
		h.assertValueEqual(AudioCableItem.clientClick(player, click, started), InteractionResult.SUCCESS,
				"with a cable started");
		h.succeed();
	}
}
