package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.Clicks.click;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.WideSpeakerBlock;
import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionSettings;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.SocketSpots;
import com.ravecraft.mod.core.cable.device.SpeakerCells;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.speaker.HomeSpeakerWood;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.registry.RaveBlocks;
import com.ravecraft.mod.world.SplitSpeaker;
import com.ravecraft.mod.world.acoustics.BlockAcoustics;
import com.ravecraft.mod.world.cable.CableDevice;
import java.lang.reflect.Proxy;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** The rave speakers: where the two halves of the wide ones go, what they stand on, what breaks them, their cables. */
public class RaveWallGameTest {
	/** The main half of a speaker facing north; its filler is west of it. */
	private static final BlockPos POS = new BlockPos(3, 2, 2);
	private static final BlockPos FILLER = POS.west();
	private static final BlockPos OTHER = new BlockPos(3, 2, 6);
	private static final BlockPos STAND = new BlockPos(7, 2, 4);
	private static final int SIZE = 8;
	private static final double DROP_RADIUS = 3;
	private static final int RGB = 0xFFFFFF;
	private static final int RED = 0xB02E26;
	private static final int GRILLE_BLACK = 0x57575B;
	private static final int PAINT_BLACK = 0x393735;

	/** A stone floor and a player on its edge who looks south, so places speakers facing north. */
	private static Reader ready(GameTestHelper h) {
		for (int x = 0; x < SIZE; x++) {
			for (int z = 0; z < SIZE; z++) {
				h.setBlock(x, POS.getY() - 1, z, Blocks.STONE);
			}
		}
		Reader player = Clicks.reader(h, STAND);
		player.setYRot(Direction.SOUTH.toYRot());
		return player;
	}

	/** Sets a whole wide speaker facing {@code facing}, its main half at {@code pos}. */
	private static void place(GameTestHelper h, Block block, BlockPos pos, Direction facing) {
		BlockState main = block.defaultBlockState().setValue(LinkedSpeakerBlock.FACING, facing);
		h.setBlock(pos, main);
		h.setBlock(pos.relative(facing.getCounterClockWise()), main.setValue(WideSpeakerBlock.FILLER, true));
	}

	private static void assertHalves(GameTestHelper h, Block block, BlockPos main, BlockPos filler) {
		h.assertBlockPresent(block, main);
		h.assertBlockPresent(block, filler);
		h.assertBlockProperty(main, WideSpeakerBlock.FILLER, false);
		h.assertBlockProperty(filler, WideSpeakerBlock.FILLER, true);
		h.assertTrue(h.getLevel().getBlockEntity(h.absolutePos(main)) instanceof LinkedSpeakerBlockEntity,
				"block entity in the main half");
		h.assertTrue(h.getLevel().getBlockEntity(h.absolutePos(filler)) == null, "no block entity in the filler");
	}

	private static void assertGone(GameTestHelper h, BlockPos... cells) {
		for (BlockPos cell : cells) {
			h.assertFalse(h.getBlockState(cell).getBlock() instanceof LinkedSpeakerBlock, "a speaker is left at " + cell);
		}
	}

	/** How many {@code item} lie on the floor around {@code pos}. */
	private static int dropped(GameTestHelper h, ItemLike item, BlockPos pos) {
		return h.getEntities(EntityTypes.ITEM, pos, DROP_RADIUS).stream().map(entity -> entity.getItem())
				.filter(stack -> stack.is(item.asItem())).mapToInt(ItemStack::getCount).sum();
	}

	/** Clicks the top of {@code below} with {@code block}, which must be kept, and says so once if it is a rave one. */
	private static void refused(GameTestHelper h, Reader player, BlockPos below, Block block) {
		BlockState above = h.getBlockState(below.above());
		ItemStack stack = new ItemStack(block);
		player.messages = 0;
		click(h, player, below, stack, false);
		h.assertValueEqual(h.getBlockState(below.above()), above, "block above " + below);
		h.assertValueEqual(stack.getCount(), 1, block + " kept");
		if (RaveBlocks.all().contains(block)) {
			h.assertValueEqual(player.read, Component.translatable("message.ravecraft.rave_place"), "message");
			h.assertValueEqual(player.messages, 1, "messages for one click");
		}
	}

	private static void done(GameTestHelper h, ServerPlayer player) {
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void placesOnTheRight(GameTestHelper h) {
		Reader player = ready(h);
		for (Direction looking : Direction.Plane.HORIZONTAL) {
			player.setYRot(looking.toYRot());
			ItemStack stack = new ItemStack(RaveBlocks.SUB);
			click(h, player, POS.below(), stack, false);
			assertHalves(h, RaveBlocks.SUB, POS, POS.relative(looking.getClockWise()));
			h.assertBlockProperty(POS, LinkedSpeakerBlock.FACING, looking.getOpposite());
			BlockPos main = h.absolutePos(POS);
			h.assertValueEqual(CableDevice.pos(h.absolutePos(POS.relative(looking.getClockWise()))), SpeakerCells.of(
					SpeakerKind.RAVE_SUB, CableDevice.pos(main), CableDevice.facing(looking.getOpposite())).get(1), "core cell");
			h.assertTrue(stack.isEmpty(), "item used");
			h.setBlock(POS, Blocks.AIR);
			assertGone(h, POS.relative(looking.getClockWise()));
		}
		h.assertValueEqual(player.messages, 0, "messages");
		done(h, player);
	}

	@GameTest
	public void placesToTheLeftWhenTheRightIsTaken(GameTestHelper h) {
		Reader player = ready(h);
		h.setBlock(FILLER, Blocks.STONE);
		BlockPos left = POS.east();
		ItemStack red = LinkedSpeakerGameTest.dyed(new ItemStack(RaveBlocks.SUB));
		red.set(DataComponents.CUSTOM_NAME, Component.literal("Boom"));
		click(h, player, POS.below(), red, false);
		assertHalves(h, RaveBlocks.SUB, left, POS);
		h.assertValueEqual(speaker(h, left).fabricColor() & RGB, RED, "colour kept");
		h.setBlock(left, Blocks.AIR);
		ItemStack bare = new ItemStack(RaveBlocks.SUB);
		bare.set(DataComponents.CUSTOM_NAME, Component.literal("Boom"));
		bare.set(ModDataComponents.GRILLE, false);
		click(h, player, POS.below(), bare, false);
		assertHalves(h, RaveBlocks.SUB, left, POS);
		DataComponentMap kept = speaker(h, left).collectComponents();
		h.assertValueEqual(kept.get(DataComponents.CUSTOM_NAME), Component.literal("Boom"), "name kept");
		h.assertValueEqual(kept.get(ModDataComponents.GRILLE), false, "no grille");
		done(h, player);
	}

	private static LinkedSpeakerBlockEntity speaker(GameTestHelper h, BlockPos pos) {
		return h.getBlockEntity(pos, LinkedSpeakerBlockEntity.class);
	}

	@GameTest
	public void refusedWithoutRoom(GameTestHelper h) {
		Reader player = ready(h);
		h.setBlock(POS.east(), Blocks.STONE);
		h.setBlock(FILLER, Blocks.STONE);
		refused(h, player, POS.below(), RaveBlocks.SUB);
		h.setBlock(FILLER, Blocks.AIR);
		h.setBlock(FILLER.below(), Blocks.AIR);
		refused(h, player, POS.below(), RaveBlocks.HIGH);
		assertGone(h, FILLER);
		done(h, player);
	}

	@GameTest
	public void refusedOnSomeone(GameTestHelper h) {
		Reader player = ready(h);
		h.spawnWithNoFreeWill(EntityTypes.PIG, FILLER);
		refused(h, player, POS.below(), RaveBlocks.SUB);
		assertGone(h, FILLER);
		done(h, player);
	}

	@GameTest
	public void offsetLikeBricks(GameTestHelper h) {
		Reader player = ready(h);
		place(h, RaveBlocks.SUB, POS, Direction.NORTH);
		place(h, RaveBlocks.SUB, POS.east(2), Direction.NORTH);
		click(h, player, POS.east(), new ItemStack(RaveBlocks.SUB), false);
		assertHalves(h, RaveBlocks.SUB, POS.east().above(), POS.above());
		done(h, player);
	}

	@GameTest
	public void standsOnlyWhereItMay(GameTestHelper h) {
		Reader player = ready(h);
		h.setBlock(POS, RaveBlocks.MID);
		h.setBlock(FILLER, RaveBlocks.MID);
		refused(h, player, POS, RaveBlocks.SUB);
		for (Block stand : List.of(ModBlocks.SPEAKER_TRIPOD, ModBlocks.SPEAKER_TRUSS)) {
			h.setBlock(POS, stand);
			h.setBlock(FILLER, stand);
			refused(h, player, POS, RaveBlocks.MID);
			refused(h, player, POS, RaveBlocks.HIGH);
		}
		h.setBlock(POS, Blocks.AIR);
		h.setBlock(FILLER, Blocks.AIR);
		place(h, RaveBlocks.HIGH, POS, Direction.NORTH);
		refused(h, player, POS, RaveBlocks.MID);
		refused(h, player, FILLER, RaveBlocks.MID);
		h.setBlock(POS, Blocks.AIR);
		place(h, RaveBlocks.SUB, POS, Direction.NORTH);
		refused(h, player, POS, LineArrayBlocks.SPEAKER);
		click(h, player, FILLER, new ItemStack(RaveBlocks.MID), false);
		h.assertBlockPresent(RaveBlocks.MID, FILLER.above());
		done(h, player);
	}

	@GameTest
	public void breakingEitherHalfDropsOneItem(GameTestHelper h) {
		breakBoth(h, GameType.SURVIVAL, 1);
	}

	@GameTest
	public void creativeBreaksDropNothing(GameTestHelper h) {
		breakBoth(h, GameType.CREATIVE, 0);
	}

	/** Breaks the main half, then the filler, of the sub and of the high: {@code drops} items lie on the floor each time. */
	private static void breakBoth(GameTestHelper h, GameType mode, int drops) {
		Reader player = ready(h);
		player.setGameMode(mode);
		for (Block block : List.of(RaveBlocks.SUB, RaveBlocks.HIGH)) {
			for (BlockPos half : List.of(POS, FILLER)) {
				place(h, block, POS, Direction.NORTH);
				player.gameMode.destroyBlock(h.absolutePos(half));
				assertGone(h, POS, FILLER);
				h.assertValueEqual(dropped(h, block, POS), drops, block + " dropped, broken at " + half);
				h.killAllEntitiesOfClass(ItemEntity.class);
			}
		}
		done(h, player);
	}

	@GameTest
	public void aPistonBreaksItOnce(GameTestHelper h) {
		Reader player = ready(h);
		SharedQueueGameTest.leave(h, player);
		place(h, RaveBlocks.SUB, POS, Direction.NORTH);
		push(h, FILLER);
		place(h, RaveBlocks.SUB, OTHER, Direction.SOUTH);
		push(h, OTHER);
		h.succeedWhen(() -> {
			assertGone(h, POS, FILLER, OTHER, OTHER.east());
			h.assertValueEqual(dropped(h, RaveBlocks.SUB, new BlockPos(3, 2, 4)), 2, "one item for each sub");
		});
	}

	/** A powered piston, west of {@code pos}, pushing it east. */
	private static void push(GameTestHelper h, BlockPos pos) {
		h.setBlock(pos.west(), Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
		h.setBlock(pos.west().north(), Blocks.REDSTONE_BLOCK);
	}

	@GameTest
	public void losingOneSupportDropsItOnce(GameTestHelper h) {
		Reader player = ready(h);
		place(h, RaveBlocks.SUB, POS, Direction.NORTH);
		h.setBlock(POS.above(), RaveBlocks.MID);
		h.setBlock(FILLER.above(), RaveBlocks.MID);
		place(h, RaveBlocks.HIGH, POS.above(2), Direction.NORTH);
		h.setBlock(FILLER.below(), Blocks.AIR);
		assertGone(h, POS, FILLER, POS.above(), FILLER.above(), POS.above(2), FILLER.above(2));
		h.assertValueEqual(RaveBlocks.all().stream().map(block -> dropped(h, block, POS)).toList(), List.of(1, 2, 1),
				"subs, mids and highs dropped");
		done(h, player);
	}

	@GameTest
	public void aFillerWaitsForItsUnloadedHalf(GameTestHelper h) {
		LevelReader unloaded = (LevelReader) Proxy.newProxyInstance(LevelReader.class.getClassLoader(),
				new Class<?>[] {LevelReader.class}, (_, method, args) -> method.getName().equals("hasChunkAt") ? false
						: method.invoke(h.getLevel(), args));
		BlockState filler = RaveBlocks.SUB.defaultBlockState().setValue(WideSpeakerBlock.FILLER, true);
		h.assertTrue(filler.canSurvive(unloaded, h.absolutePos(FILLER)), "stays while its main half is not loaded");
		h.assertFalse(filler.canSurvive(h.getLevel(), h.absolutePos(FILLER)), "goes without a main half");
		h.succeed();
	}

	@GameTest
	public void cableOnTheFiller(GameTestHelper h) {
		Reader player = ready(h);
		place(h, RaveBlocks.SUB, POS, Direction.NORTH);
		place(h, RaveBlocks.SUB, OTHER, Direction.NORTH);
		ItemStack cable = CableGestureGameTest.cables(1);
		clickSocket(h, player, POS, POS, cable, 1);
		clickSocket(h, player, OTHER, OTHER.west(), cable, 0);
		h.assertTrue(CableGestureGameTest.at(h, POS, 1).isPresent(), "plugged from the main half");
		h.assertTrue(CableGestureGameTest.at(h, OTHER, 0).isPresent(), "plugged from the filler");
		done(h, player);
	}

	/** Clicks {@code half} of the speaker at {@code main}, on its {@code socket}. */
	private static void clickSocket(GameTestHelper h, ServerPlayer player, BlockPos main, BlockPos half, ItemStack stack,
			int socket) {
		Vec spot = SocketSpots.of(speaker(h, main).device().orElseThrow(), CableDevice.pos(h.absolutePos(main)), socket);
		h.assertValueEqual(BlockPos.containing(spot.x(), spot.y(), spot.z() - Pixels.ONE), h.absolutePos(half),
				"the half holding socket " + socket);
		Clicks.clickAt(h, player, h.absolutePos(half), new Vec3(spot.x(), spot.y(), spot.z()), stack, false);
	}

	@GameTest
	public void grilleOnTheFiller(GameTestHelper h) {
		Reader player = ready(h);
		place(h, RaveBlocks.SUB, POS, Direction.NORTH);
		h.assertValueEqual(speaker(h, POS).fabricColor() & RGB, GRILLE_BLACK, "undyed grille");
		click(h, player, FILLER, ItemStack.EMPTY, true);
		h.assertBlockProperty(POS, LinkedSpeakerBlock.GRILLE, false);
		h.assertTrue(player.getInventory().contains(new ItemStack(ModItems.SPEAKER_GRILLE)), "grille taken");
		h.assertValueEqual(speaker(h, POS).fabricColor() & RGB, PAINT_BLACK, "undyed inside");
		ItemStack picked = h.getBlockState(FILLER).getCloneItemStack(h.getLevel(), h.absolutePos(FILLER), false);
		h.assertValueEqual(picked.get(ModDataComponents.GRILLE), false, "picked from the filler without its grille");
		done(h, player);
	}

	@GameTest
	public void refusedOverAClip(GameTestHelper h) {
		Reader player = ready(h);
		h.setBlock(OTHER, ModBlocks.MEDIA_PLAYER);
		h.setBlock(FILLER.above(), Blocks.STONE);
		BlockPos host = h.absolutePos(FILLER.above());
		Clip clip = new Clip(CableDevice.pos(host), ClipFace.DOWN,
				new Vec(host.getX() + 0.5, host.getY() - Pixels.ONE, host.getZ() + 0.5));
		ConnectResult left = CableNetworkGameTest.network(h).leave(h.absolutePos(OTHER), 0, Segment.NO_COLOR, List.of(clip));
		h.assertValueEqual(left, ConnectResult.CONNECTED, "cable left hanging");
		ItemStack stack = new ItemStack(RaveBlocks.SUB);
		click(h, player, POS.below(), stack, false);
		assertGone(h, POS, FILLER, POS.east());
		h.assertValueEqual(stack.getCount(), 1, "stack kept");
		h.assertValueEqual(player.read, Component.translatable("message.ravecraft.cable.clip_in_the_way"), "message");
		h.assertValueEqual(player.messages, 1, "messages for one click");
		done(h, player);
	}

	@GameTest
	public void theFillerDoesNotMuffle(GameTestHelper h) {
		BlockAcoustics acoustics = new BlockAcoustics(OcclusionSettings.DEFAULT);
		BlockState main = RaveBlocks.SUB.defaultBlockState();
		h.assertTrue(acoustics.material(main.setValue(WideSpeakerBlock.FILLER, true)) == null, "no material in the filler");
		h.assertTrue(acoustics.material(main) != null, "the main half is wood");
		h.succeed();
	}

	@GameTest
	public void aHalfOfAnotherSpeakerIsItsOwnBase(GameTestHelper h) {
		Reader player = ready(h);
		place(h, RaveBlocks.SUB, POS, Direction.NORTH);
		h.setBlock(POS.above(), HomeSpeakerBlocks.of(SpeakerKind.TOWER, HomeSpeakerWood.OAK).defaultBlockState()
				.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
		BlockPos upper = h.absolutePos(POS.above());
		h.assertValueEqual(SplitSpeaker.base(h.getLevel(), upper), upper, "a tower's upper half on a sub");
		h.assertValueEqual(SplitSpeaker.base(h.getLevel(), h.absolutePos(FILLER)), h.absolutePos(POS), "the sub's filler");
		done(h, player);
	}

	@GameTest
	public void craftsTheThree(GameTestHelper h) {
		ItemLike dye = Items.DYE.pick(DyeColor.BLACK);
		for (ItemLike planks : List.<ItemLike>of(Items.OAK_PLANKS, Items.CRIMSON_PLANKS)) {
			ComponentsGameTest.crafted(h, "rave_sub", 1, planks, dye, planks, ModItems.NEODYMIUM_MAGNET,
					ModItems.LARGE_WOOFER, ModItems.NEODYMIUM_MAGNET, ModItems.SPEAKER_GRILLE, ModItems.PASSIVE_CROSSOVER,
					ModItems.FEMALE_CONNECTOR);
			ComponentsGameTest.crafted(h, "rave_mid", 1, planks, dye, planks, ModItems.WOOFER, planks, ModItems.WOOFER,
					ModItems.SPEAKER_GRILLE, ModItems.PASSIVE_CROSSOVER, ModItems.FEMALE_CONNECTOR);
			ComponentsGameTest.crafted(h, "rave_high", 1, planks, dye, planks, ModItems.HORN_DRIVER,
					ModItems.LARGE_HORN_DRIVER, ModItems.HORN_DRIVER, ModItems.SPEAKER_GRILLE, ModItems.PASSIVE_CROSSOVER,
					ModItems.FEMALE_CONNECTOR);
		}
		h.succeed();
	}
}
