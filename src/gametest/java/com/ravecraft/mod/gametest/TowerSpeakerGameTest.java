package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.Clicks.click;

import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionSettings;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.SocketSpots;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.speaker.HomeSpeakerWood;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.SplitSpeaker;
import com.ravecraft.mod.world.acoustics.BlockAcoustics;
import com.ravecraft.mod.world.audio.SpeakerHosts;
import com.ravecraft.mod.world.audio.SpeakerOutput;
import com.ravecraft.mod.world.cable.CableDevice;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** The tower speaker, a block and a half tall: its two halves, what breaks it, its cables and its sound. */
public class TowerSpeakerGameTest {
	private static final BlockPos POS = new BlockPos(1, 2, 1);
	private static final BlockPos OTHER = new BlockPos(5, 2, 1);
	private static final BlockPos BOOKSHELF = new BlockPos(3, 2, 1);
	private static final BlockPos SUB = new BlockPos(7, 2, 1);
	private static final double DROP_RADIUS = 2;
	private static final double SOUND_LIFT = 0.25;

	private static Block tower() {
		return HomeSpeakerBlocks.of(SpeakerKind.TOWER, HomeSpeakerWood.OAK);
	}

	/** A tower standing on stone at {@code pos}, both halves set. */
	static void place(GameTestHelper h, BlockPos pos) {
		h.setBlock(pos.below(), Blocks.STONE);
		h.setBlock(pos, tower().defaultBlockState());
		h.setBlock(pos.above(), tower().defaultBlockState()
				.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
	}

	private static void assertGone(GameTestHelper h, BlockPos pos) {
		h.assertBlockNotPresent(tower(), pos);
		h.assertBlockNotPresent(tower(), pos.above());
	}

	private static List<ItemEntity> drops(GameTestHelper h, BlockPos pos) {
		return h.getEntities(EntityTypes.ITEM, pos, DROP_RADIUS).stream()
				.filter(item -> item.getItem().is(tower().asItem())).toList();
	}

	@GameTest
	public void placesBothHalves(GameTestHelper h) {
		h.setBlock(POS.below(), Blocks.STONE);
		ServerPlayer player = Clicks.player(h);
		click(h, player, POS.below(), new ItemStack(tower()), false);
		h.assertBlockProperty(POS, BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER);
		h.assertBlockProperty(POS.above(), BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
		h.assertTrue(h.getLevel().getBlockEntity(h.absolutePos(POS)) instanceof LinkedSpeakerBlockEntity,
				"block entity below");
		h.assertTrue(h.getLevel().getBlockEntity(h.absolutePos(POS.above())) == null, "no block entity above");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void refusedUnderABlock(GameTestHelper h) {
		h.setBlock(POS.below(), Blocks.STONE);
		h.setBlock(POS.above(), Blocks.STONE);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = new ItemStack(tower());
		click(h, player, POS.below(), stack, false);
		h.assertBlockPresent(Blocks.AIR, POS);
		h.assertValueEqual(stack.getCount(), 1, "stack kept");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void breakingEitherHalfDropsOneItem(GameTestHelper h) {
		place(h, POS);
		place(h, OTHER);
		ServerPlayer player = Clicks.player(h);
		player.gameMode.destroyBlock(h.absolutePos(POS.above()));
		player.gameMode.destroyBlock(h.absolutePos(OTHER));
		for (BlockPos pos : List.of(POS, OTHER)) {
			assertGone(h, pos);
			List<ItemEntity> drops = drops(h, pos);
			h.assertValueEqual(drops.size(), 1, "one item at " + pos);
			h.assertValueEqual(drops.getFirst().getItem().getCount(), 1, "one tower at " + pos);
			h.assertValueEqual(drops.getFirst().getItem().get(ModDataComponents.GRILLE), true, "grille kept");
		}
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void creativeBreaksDropNothing(GameTestHelper h) {
		place(h, POS);
		place(h, OTHER);
		ServerPlayer player = Clicks.player(h);
		player.setGameMode(GameType.CREATIVE);
		player.gameMode.destroyBlock(h.absolutePos(POS.above()));
		player.gameMode.destroyBlock(h.absolutePos(OTHER));
		for (BlockPos pos : List.of(POS, OTHER)) {
			assertGone(h, pos);
			h.assertValueEqual(drops(h, pos).size(), 0, "drops at " + pos);
		}
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aPistonBreaksIt(GameTestHelper h) {
		place(h, POS);
		place(h, OTHER);
		push(h, POS);
		push(h, OTHER.above());
		h.succeedWhen(() -> {
			for (BlockPos pos : List.of(POS, OTHER)) {
				assertGone(h, pos);
				h.assertValueEqual(drops(h, pos).size(), 1, "drops at " + pos);
			}
		});
	}

	/** A powered piston, west of {@code pos}, pushing it east. */
	private static void push(GameTestHelper h, BlockPos pos) {
		BlockPos piston = pos.west();
		h.setBlock(piston.below(), Blocks.STONE);
		h.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
		h.setBlock(piston.north(), Blocks.REDSTONE_BLOCK);
	}

	@GameTest
	public void anOrphanUpperHalfIsItsOwnBase(GameTestHelper h) {
		h.setBlock(POS.below(), Blocks.STONE);
		h.setBlock(POS, tower().defaultBlockState()
				.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
		BlockPos at = h.absolutePos(POS);
		h.assertValueEqual(SplitSpeaker.base(h.getLevel(), at), at, "base of an orphan upper half");
		place(h, OTHER);
		BlockPos upper = h.absolutePos(OTHER.above());
		h.assertValueEqual(SplitSpeaker.base(h.getLevel(), upper), upper.below(), "base of an upper half");
		h.succeed();
	}

	@GameTest
	public void anUpperHalfOfAnotherWoodIsNotItsOwn(GameTestHelper h) {
		place(h, POS);
		h.setBlock(POS.above(), HomeSpeakerBlocks.of(SpeakerKind.TOWER, HomeSpeakerWood.BIRCH).defaultBlockState()
				.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
		h.assertBlockNotPresent(tower(), POS);
		h.succeed();
	}

	@GameTest
	public void theUpperHalfDoesNotMuffleTheTower(GameTestHelper h) {
		BlockAcoustics acoustics = new BlockAcoustics(OcclusionSettings.DEFAULT);
		BlockState upper = tower().defaultBlockState()
				.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
		h.assertTrue(acoustics.material(upper) == null, "no material in the upper half");
		h.assertTrue(acoustics.material(tower().defaultBlockState()) != null, "the lower half is wood");
		h.succeed();
	}

	@GameTest
	public void theFloorGoes(GameTestHelper h) {
		place(h, POS);
		h.setBlock(POS.below(), Blocks.AIR);
		assertGone(h, POS);
		h.succeed();
	}

	@GameTest
	public void refusedOnTheTripod(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.SPEAKER_TRIPOD, POS);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = new ItemStack(tower());
		click(h, player, POS, stack, false);
		h.assertBlockPresent(Blocks.AIR, POS.above());
		h.assertValueEqual(stack.getCount(), 1, "stack kept");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void cableOnTheUpperHalf(GameTestHelper h) {
		cableOnTheUpperHalf(h, false);
	}

	@GameTest
	public void sneakingCableOnTheUpperHalf(GameTestHelper h) {
		cableOnTheUpperHalf(h, true);
	}

	/** A cable from a media player, ended by a click on the tower's upper half, plugs into its lower half. */
	private static void cableOnTheUpperHalf(GameTestHelper h, boolean sneaking) {
		place(h, POS);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, OTHER);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = CableGestureGameTest.cables(1);
		click(h, player, OTHER, stack, false);
		BlockPos lower = h.absolutePos(POS);
		CableDevice device = (CableDevice) h.getLevel().getBlockEntity(lower);
		Vec spot = SocketSpots.of(device.device().orElseThrow(), CableDevice.pos(lower), 0);
		Clicks.clickAt(h, player, lower.above(), new Vec3(spot.x(), spot.y(), spot.z()), stack, sneaking);
		h.assertTrue(CableGestureGameTest.at(h, POS, 0).isPresent(), "plugged into the lower half");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void refusedUnderAClip(GameTestHelper h) {
		h.setBlock(POS.below(), Blocks.STONE);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, OTHER);
		BlockPos host = h.absolutePos(POS.above(2));
		h.getLevel().setBlock(host, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
		Clip clip = new Clip(CableDevice.pos(host), ClipFace.DOWN,
				new Vec(host.getX() + 0.5, host.getY() - Pixels.ONE, host.getZ() + 0.5));
		ConnectResult left = CableNetworkGameTest.network(h).leave(h.absolutePos(OTHER), 0, Segment.NO_COLOR,
				List.of(clip));
		h.assertValueEqual(left, ConnectResult.CONNECTED, "cable left hanging");
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = new ItemStack(tower());
		click(h, player, POS.below(), stack, false);
		h.assertBlockPresent(Blocks.AIR, POS);
		h.assertValueEqual(stack.getCount(), 1, "stack kept");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void chainPlaysAll(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, POS);
		h.getBlockEntity(POS, SpeakerBlockEntity.class).togglePower();
		UUID id = h.getBlockEntity(POS, SpeakerBlockEntity.class).data().id();
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), BOOKSHELF);
		place(h, OTHER);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.HOME_SUB, HomeSpeakerWood.OAK), SUB);
		CableNetworkGameTest.link(h, POS, 0, BOOKSHELF, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, BOOKSHELF, 1, OTHER, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, OTHER, 1, SUB, 0, Segment.NO_COLOR);
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.runAfterDelay(3, () -> {
			List<SpeakerOutput> outputs = SpeakerHosts.of(h.getLevel().getServer()).handle(id).orElseThrow().outputs();
			h.assertValueEqual(outputs.size(), 3, "bookshelf, tower and sub");
			Vec3 tower = outputs.stream().filter(output -> output.kind() == SpeakerKind.TOWER).findFirst()
					.orElseThrow().position();
			h.assertValueEqual(tower, Vec3.atCenterOf(h.absolutePos(OTHER)).add(0, SOUND_LIFT, 0), "tower sound centre");
			SharedQueueGameTest.finish(h, h.absolutePos(POS), owner);
		});
	}
}
