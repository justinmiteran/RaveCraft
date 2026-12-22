package com.ravecraft.mod.gametest;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.world.cable.PendingCables;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** What the first tries in game asked for: aiming a loose end widely, taking back clips of a lay, rewinding by hand. */
public class LayFeedbackGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos TOP = new BlockPos(3, 2, 1);
	private static final BlockPos WEST = new BlockPos(4, 1, 4);
	private static final BlockPos MIDDLE = new BlockPos(5, 1, 4);
	private static final BlockPos EAST = new BlockPos(6, 1, 4);
	private static final int STACK = 10;
	/** A held right-click repeats every 4 ticks. */
	private static final int REPEAT = 4;
	/** How long a clip just fixed or reached stays out of reach of a take-back. */
	private static final int SETTLED = 10;
	/** How long a click is held down, in ticks. */
	private static final int HELD = 40;

	/** Three stone blocks in a row, west to east, and the devices. */
	private static void blocks(GameTestHelper h) {
		CableGestureGameTest.devices(h);
		for (BlockPos block : List.of(WEST, MIDDLE, EAST)) {
			h.setBlock(block, Blocks.STONE);
		}
	}

	/** The point {@code dx}, {@code dz} off the middle of the top of {@code block}. */
	private static Vec3 onTop(GameTestHelper h, BlockPos block, double dx, double dz) {
		BlockPos at = h.absolutePos(block);
		return new Vec3(at.getX() + 0.5 + dx, at.getY() + 1, at.getZ() + 0.5 + dz);
	}

	/** Clicks the top of {@code block} at {@code hit} through the item itself, as a player's click reaches it. */
	private static InteractionResult useOn(GameTestHelper h, ServerPlayer player, BlockPos block, Vec3 hit,
			ItemStack stack) {
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockHitResult target = new BlockHitResult(hit, Direction.UP, h.absolutePos(block), false);
		return stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, target));
	}

	private static void click(GameTestHelper h, ServerPlayer player, BlockPos block, Vec3 hit, ItemStack stack) {
		Clicks.clickAt(h, player, h.absolutePos(block), hit, stack, false);
	}

	/** Starts at the top, clips the east then the middle block, and pauses: the loose end is on the middle block. */
	private static ItemStack looseEndOnTheMiddle(GameTestHelper h, ServerPlayer player) {
		blocks(h);
		ItemStack stack = CableGestureGameTest.cables(STACK);
		Clicks.click(h, player, TOP, stack, false);
		click(h, player, EAST, onTop(h, EAST, 0, 0), stack);
		click(h, player, MIDDLE, onTop(h, MIDDLE, 0, 0), stack);
		LooseCableGameTest.sneakInTheAir(h, player);
		h.assertValueEqual(LooseCableGameTest.loose(h).map(cable -> cable.clips().size()).orElse(0), 2, "loose clips");
		return stack;
	}

	@GameTest
	public void aClickHalfABlockFromALooseEndResumesIt(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = looseEndOnTheMiddle(h, player);
		int before = LooseCableGameTest.everything(h, player);
		click(h, player, MIDDLE, onTop(h, MIDDLE, 0, 0.35), stack);
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).map(start -> start.clips().size()).orElse(-1), 2, "lay clips");
		h.assertTrue(LooseCableGameTest.loose(h).isEmpty(), "no loose cable left");
		h.assertValueEqual(LooseCableGameTest.everything(h, player), before, "units");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aClickOnTheNextBlockNearTheTrailingTailResumesIt(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = looseEndOnTheMiddle(h, player);
		click(h, player, WEST, onTop(h, WEST, 0.4, 0), stack);
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).map(start -> start.clips().size()).orElse(-1), 2, "lay clips");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aClickFarFromALooseEndLeavesIt(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = looseEndOnTheMiddle(h, player);
		click(h, player, WEST, onTop(h, WEST, -0.3, 0), stack);
		h.assertFalse(PendingCables.of(h.getLevel().getServer()).held(player).isPresent(), "no lay is pending");
		h.assertTrue(LooseCableGameTest.loose(h).isPresent(), "the loose cable stays");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aClipAimedExactlyComesBeforeANearLooseEnd(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		blocks(h);
		BlockPos at = h.absolutePos(MIDDLE);
		MiddleClips clips = new MiddleClips(at);
		h.assertValueEqual(CableNetworkGameTest.network(h).leave(h.absolutePos(TOP), 0, Segment.NO_COLOR,
				List.of(clips.east(), clips.at(0.25), clips.at(-0.2))), ConnectResult.CONNECTED, "loose cable");
		ItemStack stack = LooseCableGameTest.hand(player, 2);
		click(h, player, MIDDLE, onTop(h, MIDDLE, 0.25, 0), stack);
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips(), List.of(clips.east()), "rewound to one clip");
		h.assertValueEqual(LooseCableGameTest.carried(player), 4, "two refunded");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	/** Clips on the top of the middle block, and one on the east block. */
	private record MiddleClips(BlockPos middle) {
		Clip at(double dx) {
			return new Clip(CableDevice.pos(middle), ClipFace.UP,
					new Vec(middle.getX() + 0.5 + dx, middle.getY() + 1 + Pixels.ONE, middle.getZ() + 0.5));
		}

		Clip east() {
			BlockPos east = middle.east();
			return new Clip(CableDevice.pos(east), ClipFace.UP,
					new Vec(east.getX() + 0.5, east.getY() + 1 + Pixels.ONE, east.getZ() + 0.5));
		}
	}

	/** Starts at the top and clips the west, middle and east blocks. */
	private static ItemStack layThroughThree(GameTestHelper h, ServerPlayer player) {
		blocks(h);
		ItemStack stack = CableGestureGameTest.cables(STACK);
		Clicks.click(h, player, TOP, stack, false);
		for (BlockPos block : List.of(WEST, MIDDLE, EAST)) {
			click(h, player, block, onTop(h, block, 0, 0), stack);
		}
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().size(), 3, "lay clips");
		return stack;
	}

	@GameTest(maxTicks = 60)
	public void aClickOnAClipOfTheLayTakesItAndTheLaterOnesBack(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = layThroughThree(h, player);
		h.runAfterDelay(SETTLED, () -> {
			int before = LooseCableGameTest.everything(h, player);
			click(h, player, MIDDLE, onTop(h, MIDDLE, Pixels.ONE, 0), stack);
			PendingCables.Start start = PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow();
			h.assertValueEqual(start.clips().size(), 1, "lay clips");
			h.assertValueEqual(CableDevice.blockPos(start.clips().get(0).host()), h.absolutePos(WEST),
					"the west clip stays");
			h.assertValueEqual(stack.getCount(), STACK - 1, "two refunded");
			h.assertValueEqual(LooseCableGameTest.everything(h, player), before, "units");
		});
		h.runAfterDelay(2 * SETTLED, () -> {
			click(h, player, WEST, onTop(h, WEST, 0, 0), stack);
			h.assertTrue(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().isEmpty(), "the lay goes on from its socket");
			h.assertValueEqual(stack.getCount(), STACK, "every clip refunded");
			SharedQueueGameTest.leave(h, player);
			h.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void aHeldClickDoesNotTakeBackTheClipJustFixed(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		blocks(h);
		ItemStack stack = CableGestureGameTest.cables(STACK);
		Clicks.click(h, player, TOP, stack, false);
		click(h, player, WEST, onTop(h, WEST, 0, 0), stack);
		int fixed = stack.getCount();
		h.runAfterDelay(REPEAT, () -> {
			click(h, player, WEST, onTop(h, WEST, 0, 0), stack);
			h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().size(), 1, "the clip stays");
			h.assertValueEqual(stack.getCount(), fixed, "nothing refunded, nothing spent");
		});
		h.runAfterDelay(REPEAT + SETTLED, () -> {
			click(h, player, WEST, onTop(h, WEST, 0, 0), stack);
			h.assertTrue(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().isEmpty(), "taken back once settled");
			h.assertValueEqual(stack.getCount(), fixed + 1, "refunded");
			SharedQueueGameTest.leave(h, player);
			h.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void aClickHeldLongTakesNothingBack(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		blocks(h);
		ItemStack stack = CableGestureGameTest.cables(STACK);
		Clicks.click(h, player, TOP, stack, false);
		click(h, player, WEST, onTop(h, WEST, 0, 0), stack);
		for (int tick = REPEAT; tick <= HELD; tick += REPEAT) {
			h.runAfterDelay(tick, () -> {
				click(h, player, WEST, onTop(h, WEST, 0, 0), stack);
				h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().size(), 1, "the clip stays");
				h.assertValueEqual(stack.getCount(), STACK - 1, "one cable charged");
			});
		}
		h.runAfterDelay(HELD + SETTLED + 2, () -> {
			click(h, player, WEST, onTop(h, WEST, 0, 0), stack);
			h.assertTrue(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().isEmpty(), "taken back by a new click");
			h.assertValueEqual(stack.getCount(), STACK, "refunded");
			SharedQueueGameTest.leave(h, player);
			h.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void aHeldClickDoesNotTakeBackTheEndJustReached(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = looseEndOnTheMiddle(h, player);
		click(h, player, MIDDLE, onTop(h, MIDDLE, 0, 0), stack);
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).map(start -> start.clips().size()).orElse(-1), 2, "resumed");
		h.runAfterDelay(REPEAT, () -> {
			click(h, player, MIDDLE, onTop(h, MIDDLE, 0, 0), stack);
			h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().size(), 2, "the end stays");
		});
		h.runAfterDelay(REPEAT + SETTLED, () -> {
			click(h, player, MIDDLE, onTop(h, MIDDLE, 0, 0), stack);
			h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().size(), 1, "taken back once settled");
			SharedQueueGameTest.leave(h, player);
			h.succeed();
		});
	}

	/** Starts at the top, clips the west, middle and east blocks off their middles, and pauses. */
	private static LooseCable pausedThroughThree(GameTestHelper h, ServerPlayer player) {
		blocks(h);
		ItemStack stack = CableGestureGameTest.cables(STACK);
		Clicks.click(h, player, TOP, stack, false);
		click(h, player, WEST, onTop(h, WEST, 0.3, -0.1), stack);
		click(h, player, MIDDLE, onTop(h, MIDDLE, 0.1, 0.2), stack);
		click(h, player, EAST, onTop(h, EAST, -0.2, 0), stack);
		LooseCableGameTest.sneakInTheAir(h, player);
		return LooseCableGameTest.loose(h).orElseThrow();
	}

	@GameTest
	public void rewindingThroughTheItemInHand(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		LooseCable cable = pausedThroughThree(h, player);
		ItemStack stack = player.getMainHandItem();
		int count = stack.getCount();
		int before = LooseCableGameTest.everything(h, player);
		Vec spot = cable.clips().get(1).spot();
		InteractionResult result = useOn(h, player, MIDDLE,
				new Vec3(spot.x() + Pixels.of(2), spot.y() - Pixels.ONE, spot.z()), stack);
		h.assertTrue(result.consumesAction(), "the click is taken: " + result);
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips(), cable.clips().subList(0, 1), "lay clips");
		h.assertTrue(LooseCableGameTest.loose(h).isEmpty(), "no loose cable left");
		h.assertValueEqual(stack.getCount(), count + 2, "two refunded");
		h.assertValueEqual(LooseCableGameTest.everything(h, player), before, "units");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void rewindingThroughTheGameMode(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		LooseCable cable = pausedThroughThree(h, player);
		ItemStack stack = player.getMainHandItem();
		int before = LooseCableGameTest.everything(h, player);
		Vec spot = cable.clips().get(1).spot();
		click(h, player, MIDDLE, new Vec3(spot.x(), spot.y() - Pixels.ONE, spot.z() + Pixels.of(2)), stack);
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips(), cable.clips().subList(0, 1), "lay clips");
		h.assertValueEqual(LooseCableGameTest.everything(h, player), before, "units");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void rewindingWhileHoldingTheOtherSideOfACut(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		List<Clip> clips = LooseCableGameTest.threeClips(h);
		h.assertValueEqual(CableNetworkGameTest.network(h).connect(h.absolutePos(PLAYER), 0, h.absolutePos(TOP), 0,
				Segment.NO_COLOR, clips), ConnectResult.CONNECTED, "laid");
		ItemStack stack = LooseCableGameTest.hand(player, 2);
		LooseCableGameTest.clickClip(h, player, clips.get(2), stack);
		h.assertTrue(PendingCables.of(h.getLevel().getServer()).held(player).isPresent(), "the short side of the cut is in hand");
		int before = LooseCableGameTest.everything(h, player);
		Vec spot = clips.get(0).spot();
		h.assertValueEqual(CableDevice.blockPos(clips.get(0).host()), h.absolutePos(WEST), "the first clip's block");
		InteractionResult result = useOn(h, player, WEST, new Vec3(spot.x() + Pixels.ONE, spot.y() - Pixels.ONE, spot.z()),
				stack);
		h.assertTrue(result.consumesAction(), "the click is taken: " + result);
		PendingCables.Start start = PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow();
		h.assertValueEqual(start.pos(), h.absolutePos(PLAYER), "the lay starts at the loose cable's device");
		h.assertTrue(start.clips().isEmpty(), "rewound to the socket");
		h.assertTrue(LooseCableGameTest.looseAt(h, PLAYER).isEmpty(), "the loose cable left the world");
		h.assertValueEqual(LooseCableGameTest.everything(h, player), before, "units");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}
}
