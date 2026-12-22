package com.ravecraft.mod.gametest;

import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.world.cable.CableDevice;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Clips taken off by an empty hand, and blocks that may not cover a clip. */
public class HandClipGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos TOP = new BlockPos(3, 2, 1);
	private static final BlockPos FREE = new BlockPos(6, 1, 6);
	private static final int STONES = 4;

	/** A cable from the media player to the top, through three clips on the floor blocks. */
	private static List<Clip> laid(GameTestHelper h) {
		CableGestureGameTest.devices(h);
		List<Clip> clips = LooseCableGameTest.threeClips(h);
		h.assertValueEqual(CableNetworkGameTest.network(h).connect(h.absolutePos(PLAYER), 0, h.absolutePos(TOP), 0,
				Segment.NO_COLOR, clips), ConnectResult.CONNECTED, "laid");
		return clips;
	}

	/** A loose cable at the top, through the first {@code count} clips on the floor blocks. */
	private static List<Clip> loose(GameTestHelper h, int count) {
		CableGestureGameTest.devices(h);
		List<Clip> clips = LooseCableGameTest.threeClips(h).subList(0, count);
		h.assertValueEqual(CableNetworkGameTest.network(h).leave(h.absolutePos(TOP), 0, Segment.NO_COLOR, clips),
				ConnectResult.CONNECTED, "loose cable");
		return clips;
	}

	private static Optional<Segment> segment(GameTestHelper h) {
		return CableNetworkGameTest.network(h).graph().at(new SocketRef(CableDevice.pos(h.absolutePos(TOP)), 0));
	}

	private static int units(GameTestHelper h, ServerPlayer player) {
		return LooseCableGameTest.world(h) + LooseCableGameTest.carried(player);
	}

	private static void clickClip(GameTestHelper h, ServerPlayer player, Clip clip, ItemStack stack,
			boolean sneaking) {
		BlockPos at = CableDevice.blockPos(clip.host());
		Clicks.clickAt(h, player, at, new Vec3(clip.spot().x(), at.getY() + 1, clip.spot().z()), stack, sneaking);
	}

	@GameTest
	public void anEmptyHandTakesOneClipOffACable(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		List<Clip> clips = laid(h);
		int before = units(h, player);
		clickClip(h, player, clips.get(1), ItemStack.EMPTY, false);
		var from = new SocketRef(CableDevice.pos(h.absolutePos(PLAYER)), 0);
		h.assertValueEqual(segment(h).orElseThrow().clipsFrom(from), List.of(clips.get(0), clips.get(2)),
				"the cable tightens");
		h.assertValueEqual(LooseCableGameTest.carried(player), 1, "the clip comes back");
		h.assertValueEqual(units(h, player), before, "units");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void anEmptyHandOnTheOnlyClipOfALooseCableTakesTheCable(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		List<Clip> clips = loose(h, 1);
		clickClip(h, player, clips.get(0), ItemStack.EMPTY, false);
		h.assertTrue(LooseCableGameTest.loose(h).isEmpty(), "no loose cable left");
		h.assertValueEqual(LooseCableGameTest.carried(player), 2, "the clip and the piece come back");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void anEmptyHandOffAnyClipTakesNothing(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		List<Clip> clips = laid(h);
		BlockPos at = CableDevice.blockPos(clips.get(1).host());
		Clicks.clickAt(h, player, at, new Vec3(at.getX() + 0.1, at.getY() + 1, at.getZ() + 0.1), ItemStack.EMPTY,
				false);
		h.assertValueEqual(segment(h).orElseThrow().clips().size(), 3, "clips of the cable");
		h.assertValueEqual(LooseCableGameTest.carried(player), 0, "nothing comes back");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void sneakingWithAnEmptyHandTakesTheWholeCable(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		List<Clip> clips = laid(h);
		int before = units(h, player);
		clickClip(h, player, clips.get(1), ItemStack.EMPTY, true);
		h.assertTrue(segment(h).isEmpty(), "the cable is gone");
		var graph = CableNetworkGameTest.network(h).graph();
		h.assertTrue(graph.segments(CableDevice.pos(h.absolutePos(PLAYER))).isEmpty()
				&& graph.segments(CableDevice.pos(h.absolutePos(TOP))).isEmpty(), "both devices are free");
		h.assertValueEqual(LooseCableGameTest.carried(player), 4, "three clips and the piece come back");
		h.assertValueEqual(units(h, player), before, "units");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void sneakingWithAnEmptyHandTakesAWholeLooseCable(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		List<Clip> clips = loose(h, 3);
		clickClip(h, player, clips.get(0), ItemStack.EMPTY, true);
		h.assertTrue(LooseCableGameTest.loose(h).isEmpty(), "no loose cable left");
		h.assertValueEqual(LooseCableGameTest.carried(player), 4, "three clips and the piece come back");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aBlockMayNotCoverAClip(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		List<Clip> clips = laid(h);
		h.setBlock(FREE, Blocks.STONE);
		ItemStack stones = new ItemStack(Items.STONE, STONES);
		BlockPos host = CableDevice.blockPos(clips.get(1).host());
		Clicks.clickAt(h, player, host, Vec3.atCenterOf(host).add(0, 0.5, 0), stones, false);
		h.assertTrue(h.getLevel().getBlockState(host.above()).isAir(), "no block over the clip");
		h.assertValueEqual(stones.getCount(), STONES, "no stone used");
		h.assertValueEqual(segment(h).orElseThrow().clips().size(), 3, "clips of the cable");
		Clicks.click(h, player, FREE, stones, false);
		h.assertBlockPresent(Blocks.STONE, FREE.above());
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}
}
