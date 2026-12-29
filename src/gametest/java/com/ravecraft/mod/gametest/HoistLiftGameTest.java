package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.CableNetworkGameTest.core;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.link;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.network;

import com.ravecraft.mod.block.BumperBlock;
import com.ravecraft.mod.block.HoistLift;
import com.ravecraft.mod.block.LineArrayBlock;
import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.core.speaker.HoistRules;
import com.ravecraft.mod.core.speaker.HoistRules.Move;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.cable.PendingCables;
import java.util.List;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The chain hoist raising and lowering its column: what moves with it, and what makes it refuse. */
public class HoistLiftGameTest {
	private static final BlockPos HOIST = new BlockPos(3, 6, 4);
	/** The motor of a full column that ends one block above its lowest place. */
	private static final BlockPos HIGH = new BlockPos(3, 11, 4);
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos STONE = new BlockPos(5, 2, 3);
	private static final BlockPos AMP = new BlockPos(5, 2, 1);
	private static final int SPEAKERS = 2;
	private static final int RED = 0xB02E26;
	private static final int REACH = 12;
	private static final int SETTLE = 2;
	private static final Component NAME = Component.literal("FOH");

	/** One speaker of a column, without its place in the world. */
	private record Hung(BlockState state, int color, Component name) {
	}

	private static void step(GameTestHelper h, BlockPos hoist, boolean down, Move expected) {
		Move move = HoistLift.step(h.getLevel(), List.of(h.absolutePos(hoist)), down);
		h.assertValueEqual(move, expected, down ? "lowered" : "raised");
	}

	/** The column hangs under {@code chain} blocks of chain, and nothing is left above or below it. */
	static void shape(GameTestHelper h, BlockPos hoist, int chain, int speakers) {
		h.assertBlockPresent(LineArrayBlocks.HOIST, hoist);
		for (int i = 1; i <= chain; i++) {
			h.assertBlockPresent(LineArrayBlocks.HOIST_CHAIN, hoist.below(i));
		}
		BlockPos bumper = hoist.below(chain + 1);
		h.assertBlockPresent(LineArrayBlocks.BUMPER, bumper);
		for (int place = 1; place <= speakers; place++) {
			h.assertBlockPresent(LineArrayBlocks.SPEAKER, bumper.below(place));
			h.assertBlockProperty(bumper.below(place), LineArrayBlock.PLACE, place);
		}
	}

	/** Empties a column past the test's bounds, without drops or neighbour updates. */
	private static void clear(GameTestHelper h, BlockPos top) {
		for (BlockPos pos = top; pos.getY() >= 0; pos = pos.below()) {
			h.getLevel().setBlock(h.absolutePos(pos), Blocks.AIR.defaultBlockState(),
					Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}

	private static List<Hung> hung(GameTestHelper h, BlockPos bumper) {
		return IntStream.rangeClosed(1, ColumnRules.MAX_BLOCKS).mapToObj(bumper::below)
				.map(pos -> hungAt(h, pos))
				.toList();
	}

	private static Hung hungAt(GameTestHelper h, BlockPos pos) {
		LinkedSpeakerBlockEntity speaker = h.getBlockEntity(pos, LinkedSpeakerBlockEntity.class);
		return new Hung(h.getBlockState(pos), speaker.fabricColor(),
				speaker.collectComponents().getOrDefault(DataComponents.CUSTOM_NAME, Component.empty()));
	}

	static Segment cable(GameTestHelper h, BlockPos pos, int socket) {
		return network(h).graph().at(new SocketRef(core(h, pos), socket)).orElseThrow();
	}

	/** The amplifier feeds place 1, and each speaker the next, by a cable of its own colour. */
	private static void wired(GameTestHelper h, BlockPos bumper) {
		Segment feed = cable(h, bumper.below(), 0);
		h.assertValueEqual(feed.other(new SocketRef(core(h, bumper.below()), 0)).pos(), core(h, AMP), "fed by the amp");
		for (int place = 1; place < ColumnRules.MAX_BLOCKS; place++) {
			Segment next = cable(h, bumper.below(place), 1);
			h.assertValueEqual(next.color(), place, "colour of the cable under place " + place);
			h.assertValueEqual(next, cable(h, bumper.below(place + 1), 0), "cable to place " + (place + 1));
		}
		for (int place = 1; place <= ColumnRules.MAX_BLOCKS; place++) {
			h.assertTrue(LineArrayCableGameTest.fed(h, bumper.below(place)), "place " + place + " fed");
		}
		h.assertTrue(h.getEntities(EntityTypes.ITEM, bumper.below(4), REACH).isEmpty(), "no item on the ground");
	}

	/** A full column facing east, place 2 dyed red and named FOH and place 3 bare, wired from top to bottom. */
	private static void fullColumn(GameTestHelper h) {
		StreamOutputsGameTest.poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, AmpBlocks.FESTIVAL, AMP);
		h.setBlock(HIGH.below(ColumnRules.MAX_BLOCKS + 2), Blocks.AIR);
		ChainHoistGameTest.hoisted(h, HIGH, 0, ColumnRules.MAX_BLOCKS);
		BlockPos bumper = HIGH.below();
		for (int place = 0; place <= ColumnRules.MAX_BLOCKS; place++) {
			BlockPos pos = bumper.below(place);
			h.setBlock(pos, h.getBlockState(pos).setValue(BumperBlock.FACING, Direction.EAST));
		}
		ItemStack named = LinkedSpeakerGameTest.dyed(new ItemStack(LineArrayBlocks.SPEAKER));
		named.set(DataComponents.CUSTOM_NAME, NAME);
		h.getBlockEntity(bumper.below(2), LinkedSpeakerBlockEntity.class).applyComponentsFromItemStack(named);
		h.setBlock(bumper.below(3), h.getBlockState(bumper.below(3)).setValue(LineArrayBlock.GRILLE, false));
		link(h, PLAYER, 0, AMP, 0, Segment.NO_COLOR);
		link(h, AMP, LineArrayCableGameTest.FIRST_AMP_OUTPUT, bumper.below(), 0, Segment.NO_COLOR);
		for (int place = 1; place < ColumnRules.MAX_BLOCKS; place++) {
			link(h, bumper.below(place), 1, bumper.below(place + 1), 0, place);
		}
	}

	@GameTest(maxTicks = 40)
	public void lowersAndRaisesAFullColumn(GameTestHelper h) {
		fullColumn(h);
		BlockPos bumper = HIGH.below();
		h.runAfterDelay(SETTLE, () -> {
			List<Hung> before = hung(h, bumper);
			h.assertValueEqual(before.get(1).name(), NAME, "name of place 2");
			h.assertValueEqual(before.get(1).color(), RED, "grille of place 2");
			h.assertTrue(before.stream().allMatch(speaker -> speaker.state().getValue(LineArrayBlock.FACING) == Direction.EAST),
					"the column faces east");
			wired(h, bumper);
			step(h, HIGH, true, Move.OK);
			h.runAfterDelay(SETTLE, () -> {
				shape(h, HIGH, 1, ColumnRules.MAX_BLOCKS);
				h.assertValueEqual(hung(h, bumper.below()), before, "speakers one block lower");
				h.assertBlockProperty(bumper.below(), BumperBlock.FACING, Direction.EAST);
				wired(h, bumper.below());
				step(h, HIGH, false, Move.OK);
				h.runAfterDelay(SETTLE, () -> {
					shape(h, HIGH, 0, ColumnRules.MAX_BLOCKS);
					h.assertBlockPresent(Blocks.AIR, bumper.below(ColumnRules.MAX_BLOCKS + 1));
					h.assertValueEqual(hung(h, bumper), before, "speakers back up");
					h.assertBlockProperty(bumper, BumperBlock.FACING, Direction.EAST);
					wired(h, bumper);
					clear(h, HIGH.above());
					h.succeed();
				});
			});
		});
	}

	@GameTest
	public void stopsAtBothEnds(GameTestHelper h) {
		ChainHoistGameTest.hoisted(h, HOIST, 0, 0);
		step(h, HOIST, false, Move.AT_TOP);
		shape(h, HOIST, 0, 0);
		h.setBlock(HOIST.below(), Blocks.AIR);
		step(h, HOIST, false, Move.EMPTY);
		step(h, HOIST, true, Move.EMPTY);
		step(h, HOIST.above(), true, Move.EMPTY);

		BlockPos far = new BlockPos(5, HoistRules.MAX_CHAIN + 3, 5);
		ChainHoistGameTest.hoisted(h, far, HoistRules.MAX_CHAIN - 1, 0);
		h.setBlock(far.below(HoistRules.MAX_CHAIN + 1), Blocks.AIR);
		h.setBlock(far.below(HoistRules.MAX_CHAIN + 2), Blocks.AIR);
		step(h, far, true, Move.OK);
		shape(h, far, HoistRules.MAX_CHAIN, 0);
		step(h, far, true, Move.CHAIN_OUT);
		shape(h, far, HoistRules.MAX_CHAIN, 0);
		h.assertBlockPresent(Blocks.AIR, far.below(HoistRules.MAX_CHAIN + 2));
		clear(h, far.above());
		h.succeed();
	}

	@GameTest
	public void somethingInTheWayRefuses(GameTestHelper h) {
		ChainHoistGameTest.hoisted(h, HOIST, 1, SPEAKERS);
		BlockPos below = HOIST.below(SPEAKERS + 3);
		h.setBlock(below, Blocks.STONE);
		step(h, HOIST, true, Move.BLOCKED);
		shape(h, HOIST, 1, SPEAKERS);
		h.assertBlockPresent(Blocks.STONE, below);

		h.setBlock(below, Blocks.AIR);
		Mob pig = h.spawnWithNoFreeWill(EntityTypes.PIG, Vec3.atBottomCenterOf(below));
		step(h, HOIST, true, Move.BLOCKED);
		shape(h, HOIST, 1, SPEAKERS);
		h.assertBlockPresent(Blocks.AIR, below);
		pig.discard();

		h.setBlock(below, Blocks.WATER);
		step(h, HOIST, true, Move.OK);
		shape(h, HOIST, 2, SPEAKERS);
		h.assertBlockProperty(below, LineArrayBlock.WATERLOGGED, true);
		h.assertBlockProperty(below.above(), LineArrayBlock.WATERLOGGED, false);
		step(h, HOIST, false, Move.OK);
		shape(h, HOIST, 1, SPEAKERS);
		h.assertBlockPresent(Blocks.WATER, below);
		h.setBlock(below, Blocks.AIR);
		h.succeed();
	}

	/** Lays a cable from the last speaker to the player, held by a clip on {@code face} of {@code host}. */
	private static Segment clipped(GameTestHelper h, BlockPos speaker, BlockPos host, ClipFace face) {
		Vec3 middle = Vec3.atCenterOf(h.absolutePos(host));
		Clip clip = Clip.on(core(h, host), face, new Vec(middle.x(), middle.y(), middle.z()));
		h.assertValueEqual(network(h).connect(h.absolutePos(speaker), 1, h.absolutePos(PLAYER), 0, RED, List.of(clip)),
				ConnectResult.CONNECTED, "clipped cable");
		return cable(h, PLAYER, 0);
	}

	@GameTest
	public void clipsRefuse(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		ChainHoistGameTest.hoisted(h, HOIST, 1, SPEAKERS);
		BlockPos last = HOIST.below(SPEAKERS + 2);
		BlockPos wall = last.below().relative(Direction.EAST);
		h.setBlock(last.below(), Blocks.AIR);
		h.setBlock(wall, Blocks.STONE);
		Segment below = clipped(h, last, wall, ClipFace.WEST);
		step(h, HOIST, true, Move.BLOCKED);
		h.assertValueEqual(cable(h, PLAYER, 0), below, "cable clipped below the column");
		network(h).unplug(h.absolutePos(PLAYER), 0);

		Segment held = clipped(h, last, HOIST.below(2), ClipFace.EAST);
		step(h, HOIST, true, Move.CLIPPED);
		step(h, HOIST, false, Move.CLIPPED);
		h.runAfterDelay(SETTLE, () -> {
			h.assertValueEqual(cable(h, PLAYER, 0), held, "cable clipped on the bumper");
			shape(h, HOIST, 1, SPEAKERS);
			h.succeed();
		});
	}

	/**
	 * The bumper is thin: a clip fits on the wall beside it, where the first speaker would come.
	 *
	 * @param h the test
	 */
	@GameTest
	public void clipBesideTheBumperRefuses(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		ChainHoistGameTest.hoisted(h, HOIST, 1, SPEAKERS);
		BlockPos wall = HOIST.below(2).relative(Direction.EAST);
		h.setBlock(wall, Blocks.STONE);
		Segment beside = clipped(h, HOIST.below(SPEAKERS + 2), wall, ClipFace.WEST);
		step(h, HOIST, false, Move.BLOCKED);
		shape(h, HOIST, 1, SPEAKERS);
		h.assertValueEqual(cable(h, PLAYER, 0), beside, "cable clipped beside the bumper");
		h.succeed();
	}

	@GameTest
	public void neighboursLookOnceItMoved(GameTestHelper h) {
		ChainHoistGameTest.hoisted(h, HOIST, 1, 0);
		BlockPos lantern = HOIST.below(3);
		h.setBlock(lantern, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		h.assertTrue(h.getBlockState(lantern).canSurvive(h.getLevel(), h.absolutePos(lantern)), "it hangs from the bumper");
		step(h, HOIST, false, Move.OK);
		h.assertBlockPresent(Blocks.AIR, lantern);
		h.succeed();
	}

	/** Where the cable of {@code player} starts. */
	private static void started(GameTestHelper h, ServerPlayer player, BlockPos expected) {
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().pos(),
				h.absolutePos(expected), "start of the cable");
	}

	@GameTest
	public void aCableBeingLaidFollowsItsSpeaker(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		ChainHoistGameTest.hoisted(h, HOIST, 1, SPEAKERS);
		h.setBlock(HOIST.below(SPEAKERS + 3), Blocks.AIR);
		h.setBlock(STONE, Blocks.STONE);
		ServerPlayer player = Clicks.player(h);
		ItemStack cables = CableGestureGameTest.cables(3);
		BlockPos first = HOIST.below(3);
		CableGestureGameTest.clickSocket(h, player, first, 1, cables);
		started(h, player, first);
		player.setItemInHand(InteractionHand.OFF_HAND, cables);
		Clicks.click(h, player, HOIST, ItemStack.EMPTY, false);
		shape(h, HOIST, 0, SPEAKERS);
		started(h, player, first.above());
		Clicks.clickWith(h, player, PLAYER, InteractionHand.OFF_HAND);
		h.assertValueEqual(cable(h, first.above(), 1), cable(h, PLAYER, 0), "cable of place 1");
		h.assertTrue(network(h).graph().segments(core(h, first)).isEmpty(), "no cable at place 2");
		network(h).unplug(h.absolutePos(PLAYER), 0);

		// Sneaking with a cable in the off hand uses the cable: another player lowers the column.
		player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		CableGestureGameTest.clickSocket(h, player, first, 1, cables);
		Clicks.click(h, player, STONE, cables, false);
		ServerPlayer other = Clicks.player(h);
		Clicks.rested(h, HOIST);
		Clicks.click(h, other, HOIST, ItemStack.EMPTY, true);
		shape(h, HOIST, 1, SPEAKERS);
		started(h, player, first.below());
		Clicks.click(h, player, PLAYER, cables, false);
		Segment laid = cable(h, first.below(), 1);
		h.assertValueEqual(laid, cable(h, PLAYER, 0), "cable of place 2");
		h.assertValueEqual(laid.clips().size(), 1, "clips kept");
		h.assertTrue(network(h).graph().segments(core(h, first)).isEmpty(), "no cable at place 1");
		h.assertTrue(cables.isEmpty(), "three cables used");
		SharedQueueGameTest.leave(h, player);
		SharedQueueGameTest.leave(h, other);
		h.succeed();
	}

	@GameTest
	public void cableTooShortRefuses(GameTestHelper h) {
		ChainHoistGameTest.hoisted(h, HOIST, 1, SPEAKERS);
		BlockPos last = HOIST.below(SPEAKERS + 2);
		h.setBlock(last.below(), Blocks.AIR);
		// A little under 12 blocks apart, the longest cable.
		BlockPos far = last.west().above(12);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, far);
		link(h, far, 0, last, 0, RED);
		Segment before = cable(h, far, 0);
		step(h, HOIST, true, Move.CABLE_TOO_SHORT);
		shape(h, HOIST, 1, SPEAKERS);
		h.assertValueEqual(cable(h, far, 0), before, "cable of a refused step");
		step(h, HOIST, false, Move.OK);
		shape(h, HOIST, 0, SPEAKERS);
		h.assertValueEqual(cable(h, far, 0), cable(h, last.above(), 0), "cable of the raised speaker");
		clear(h, far);
		h.succeed();
	}

	@GameTest
	public void allOrNone(GameTestHelper h) {
		BlockPos second = HOIST.west(2);
		ChainHoistGameTest.hoisted(h, HOIST, 1, SPEAKERS);
		ChainHoistGameTest.hoisted(h, second, 0, SPEAKERS);
		List<BlockPos> both = List.of(h.absolutePos(HOIST), h.absolutePos(second), h.absolutePos(HOIST));
		h.setBlock(HOIST.below(SPEAKERS + 3), Blocks.AIR);
		h.setBlock(second.below(SPEAKERS + 2), Blocks.STONE);
		h.assertValueEqual(HoistLift.step(h.getLevel(), both, true), Move.BLOCKED, "stone under the second");
		shape(h, HOIST, 1, SPEAKERS);
		shape(h, second, 0, SPEAKERS);

		h.setBlock(second.below(SPEAKERS + 2), Blocks.AIR);
		h.assertValueEqual(HoistLift.step(h.getLevel(), both, true), Move.OK, "both free");
		shape(h, HOIST, 2, SPEAKERS);
		shape(h, second, 1, SPEAKERS);
		h.succeed();
	}

	@GameTest
	public void clicksMoveTheColumn(GameTestHelper h) {
		ChainHoistGameTest.hoisted(h, HOIST, 1, SPEAKERS);
		h.setBlock(HOIST.below(SPEAKERS + 3), Blocks.AIR);
		ServerPlayer player = Clicks.player(h);
		Clicks.click(h, player, HOIST, ItemStack.EMPTY, true);
		shape(h, HOIST, 2, SPEAKERS);
		Clicks.rested(h, HOIST);
		Clicks.click(h, player, HOIST, ItemStack.EMPTY, false);
		shape(h, HOIST, 1, SPEAKERS);
		Clicks.rested(h, HOIST);
		Clicks.click(h, player, HOIST, new ItemStack(Items.STICK), false);
		shape(h, HOIST, 1, SPEAKERS);
		player.setGameMode(GameType.ADVENTURE);
		Clicks.click(h, player, HOIST, ItemStack.EMPTY, false);
		shape(h, HOIST, 1, SPEAKERS);
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}
}
