package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.CableNetworkGameTest.cablesAround;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.core;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.network;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.MixerTables;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.cable.network.NetworkSnapshot;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.MixerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.ServerParts;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.CableGraphCodec;
import com.ravecraft.mod.world.cable.SocketSpeaker;
import com.ravecraft.mod.world.cable.TableReader;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Mixer blocks face north unless said otherwise: right seen from the front is towards lower x. */
public class MixerBlockGameTest {
	private static final BlockPos LEFT = new BlockPos(3, 2, 1);
	private static final BlockPos MIDDLE = new BlockPos(2, 2, 1);
	private static final BlockPos RIGHT = new BlockPos(1, 2, 1);

	private static void mixer(GameTestHelper h, Block mixer, BlockPos pos, Direction facing) {
		h.setBlock(pos.below(), Blocks.STONE);
		h.setBlock(pos, mixer.defaultBlockState().setValue(MixerBlock.FACING, facing));
	}

	private static void mixer(GameTestHelper h, BlockPos pos, Direction facing) {
		mixer(h, MixerBlocks.ANALOG, pos, facing);
	}

	private static void digital(GameTestHelper h, BlockPos pos) {
		mixer(h, MixerBlocks.DIGITAL, pos, Direction.NORTH);
	}

	static void mixer(GameTestHelper h, BlockPos pos) {
		mixer(h, pos, Direction.NORTH);
	}

	private static boolean master(GameTestHelper h, BlockPos pos) {
		return h.getBlockState(pos).getValue(MixerBlock.MASTER);
	}

	private static void masters(GameTestHelper h, List<BlockPos> blocks, List<Boolean> expected) {
		h.assertValueEqual(blocks.stream().map(pos -> master(h, pos)).toList(), expected, "Master of " + blocks);
	}

	private static void speakerOn(GameTestHelper h, BlockPos mixer, int socket, BlockPos speaker) {
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, speaker);
		CableNetworkGameTest.link(h, mixer, socket, speaker, 0, Segment.NO_COLOR);
	}

	private static boolean plugged(GameTestHelper h, BlockPos pos, int socket) {
		return network(h).graph().at(new SocketRef(core(h, pos), socket)).isPresent();
	}

	@GameTest
	public void aloneIsMaster(GameTestHelper h) {
		mixer(h, MIDDLE);
		h.assertTrue(master(h, MIDDLE), "a lone block is its own Master");
		h.succeed();
	}

	@GameTest
	public void threeFuseWithOneMaster(GameTestHelper h) {
		mixer(h, LEFT);
		mixer(h, MIDDLE);
		mixer(h, RIGHT);
		masters(h, List.of(LEFT, MIDDLE, RIGHT), List.of(false, false, true));
		List<BlockPos> east = List.of(new BlockPos(5, 2, 5), new BlockPos(5, 2, 4), new BlockPos(5, 2, 3));
		east.forEach(pos -> mixer(h, pos, Direction.EAST));
		masters(h, east, List.of(false, false, true));
		h.succeed();
	}

	@GameTest
	public void breakingAMiddleBlockSplitsTheTable(GameTestHelper h) {
		mixer(h, LEFT);
		mixer(h, MIDDLE);
		mixer(h, RIGHT);
		h.setBlock(MIDDLE, Blocks.AIR);
		masters(h, List.of(LEFT, RIGHT), List.of(true, true));
		h.succeed();
	}

	@GameTest
	public void aBlockLeftOfAFullTableLeavesItWhole(GameTestHelper h) {
		List<BlockPos> full = IntStream.rangeClosed(0, 7).mapToObj(i -> new BlockPos(7 - i, 2, 1)).toList();
		full.forEach(pos -> mixer(h, pos));
		BlockPos master = full.getLast();
		speakerOn(h, master, 5, new BlockPos(1, 2, 6));
		BlockPos ninth = new BlockPos(8, 2, 1);
		mixer(h, ninth);
		h.assertTrue(master(h, ninth), "the ninth block is a table of its own");
		masters(h, full, List.of(false, false, false, false, false, false, false, true));
		h.assertTrue(plugged(h, master, 5), "the full table keeps its Master cable");
		List<DevicePos> expected = full.stream().map(pos -> core(h, pos)).toList();
		h.assertValueEqual(TableReader.tableBlocks(h.getLevel(), h.absolutePos(master)).stream().map(CableDevice::pos).toList(),
				expected, "table read from the blocks");
		Tag saved = CableGraphCodec.GRAPH.encodeStart(NbtOps.INSTANCE, network(h).graph()).getOrThrow();
		CableGraph read = CableGraphCodec.GRAPH.parse(NbtOps.INSTANCE, saved).getOrThrow();
		h.assertValueEqual(read.systems().table(core(h, master)).map(MixerTables.Table::blocks), Optional.of(expected),
				"table read from the saved cables");
		h.succeed();
	}

	@GameTest
	public void turnedBlockCutsTheTable(GameTestHelper h) {
		mixer(h, LEFT);
		mixer(h, MIDDLE);
		mixer(h, RIGHT);
		mixer(h, MIDDLE, Direction.EAST);
		masters(h, List.of(LEFT, MIDDLE, RIGHT), List.of(true, true, true));
		h.succeed();
	}

	@GameTest
	public void masterMovesWithItsCables(GameTestHelper h) {
		mixer(h, MIDDLE);
		speakerOn(h, MIDDLE, 5, new BlockPos(2, 2, 6));
		BlockPos host = new BlockPos(4, 2, 4);
		BlockPos hanging = new BlockPos(4, 2, 7);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, hanging);
		h.getLevel().setBlock(h.absolutePos(host), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
		BlockPos at = h.absolutePos(host);
		Clip clip = new Clip(CableDevice.pos(at), ClipFace.UP,
				new Vec(at.getX() + 0.5, at.getY() + 1 + Pixels.ONE, at.getZ() + 0.5));
		ConnectResult result = network(h).connect(h.absolutePos(MIDDLE), 6, h.absolutePos(hanging), 0, Segment.NO_COLOR,
				List.of(clip));
		h.assertValueEqual(result, ConnectResult.CONNECTED, "clipped cable on Master R");
		mixer(h, RIGHT);
		h.assertFalse(plugged(h, MIDDLE, 5) || plugged(h, MIDDLE, 6), "nothing left on the old Master");
		h.assertTrue(plugged(h, RIGHT, 5) && plugged(h, RIGHT, 6), "both cables follow the Master");
		h.assertValueEqual(network(h).graph().at(new SocketRef(core(h, RIGHT), 6)).map(Segment::clips),
				Optional.of(List.of(clip)), "the clipped cable keeps its clip");
		h.runAfterDelay(2, () -> {
			h.assertValueEqual(cablesAround(h, MIDDLE), 0, "no cable falls");
			h.succeed();
		});
	}

	@GameTest
	public void newMasterUnplugsItsRightVoie(GameTestHelper h) {
		mixer(h, MIDDLE);
		mixer(h, RIGHT);
		speakerOn(h, MIDDLE, 2, new BlockPos(2, 2, 6));
		h.setBlock(RIGHT, Blocks.AIR);
		h.assertTrue(master(h, MIDDLE), "the block left becomes the Master");
		h.assertFalse(plugged(h, MIDDLE, 2), "its right voie unplugged");
		h.runAfterDelay(2, () -> {
			h.assertTrue(cablesAround(h, MIDDLE) > 0, "the cable falls");
			h.succeed();
		});
	}

	private static final BlockPos PLAYER_A = new BlockPos(4, 2, 3);
	private static final BlockPos PLAYER_B = new BlockPos(6, 2, 3);
	private static final BlockPos AMP = new BlockPos(1, 2, 4);
	private static final BlockPos TOP = new BlockPos(1, 2, 7);

	/** Two players on the two voies of a two-block table, whose Master L drives a compact amp and a rubber top. */
	private static void twoPlayerTable(GameTestHelper h) {
		mixer(h, MIDDLE);
		mixer(h, RIGHT);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER_A);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER_B);
		LinkedSpeakerGameTest.place(h, AmpBlocks.COMPACT, AMP);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, TOP);
		CableNetworkGameTest.link(h, PLAYER_A, 0, MIDDLE, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, PLAYER_B, 0, RIGHT, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, RIGHT, 5, AMP, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, AMP, 2, TOP, 0, Segment.NO_COLOR);
	}

	private static SpeakerBlockEntity player(GameTestHelper h, BlockPos pos) {
		return h.getBlockEntity(pos, SpeakerBlockEntity.class);
	}

	/** Switches the player at {@code pos} on and makes it play. */
	private static void playing(GameTestHelper h, BlockPos pos) {
		player(h, pos).togglePower();
		CarriedSpeakerGameTest.play(h, Clicks.player(h), player(h, pos).data().id());
	}

	private static List<BlockPos> loaded(GameTestHelper h, BlockPos player) {
		return network(h).loadedSpeakers(h.absolutePos(player)).stream().map(SocketSpeaker::pos).toList();
	}

	private static double topWatts(GameTestHelper h) {
		return ServerParts.of(h.getLevel().getServer()).acoustics().get().profile(SpeakerKind.RUBBER_TOP).powerWatts();
	}

	@GameTest
	public void twoPlayersThroughATableBothFeedTheSpeakers(GameTestHelper h) {
		twoPlayerTable(h);
		playing(h, PLAYER_A);
		playing(h, PLAYER_B);
		h.runAfterDelay(2, () -> {
			h.assertValueEqual(loaded(h, PLAYER_A), List.of(h.absolutePos(TOP)), "speakers of A");
			h.assertValueEqual(loaded(h, PLAYER_B), List.of(h.absolutePos(TOP)), "speakers of B");
			h.assertValueEqual(h.getBlockEntity(AMP, AmplifierBlockEntity.class).load(0).demandWatts(), topWatts(h),
					"the amp drives the top once");
			h.succeed();
		});
	}

	/** Only {@code on} plays; the other player stays off: the top must still light and load the amp. */
	private static void aloneLoadsTheAmpAndLightsTheTop(GameTestHelper h, BlockPos on) {
		twoPlayerTable(h);
		playing(h, on);
		h.runAfterDelay(2, () -> {
			h.assertTrue(h.getBlockState(TOP).getValue(LinkedSpeakerBlock.LIT), "the top lights with " + on + " alone");
			h.assertValueEqual(h.getBlockEntity(AMP, AmplifierBlockEntity.class).load(0).demandWatts(), topWatts(h),
					on + " alone loads the amp");
			h.succeed();
		});
	}

	@GameTest
	public void playerAAloneLoadsTheAmpAndLightsTheTop(GameTestHelper h) {
		aloneLoadsTheAmpAndLightsTheTop(h, PLAYER_A);
	}

	@GameTest
	public void playerBAloneLoadsTheAmpAndLightsTheTop(GameTestHelper h) {
		aloneLoadsTheAmpAndLightsTheTop(h, PLAYER_B);
	}

	@GameTest
	public void aCableInsideOneTableIsRefused(GameTestHelper h) {
		mixer(h, MIDDLE);
		mixer(h, RIGHT);
		ConnectResult result = network(h).connect(h.absolutePos(RIGHT), 5, h.absolutePos(MIDDLE), 0, Segment.NO_COLOR);
		h.assertValueEqual(result, ConnectResult.SAME_DEVICE, "Master into a voie of its own table");
		h.succeed();
	}

	@GameTest
	public void testerShowsEveryBlockOfATable(GameTestHelper h) {
		mixer(h, LEFT);
		mixer(h, MIDDLE);
		mixer(h, RIGHT);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER_A);
		CableNetworkGameTest.link(h, PLAYER_A, 0, RIGHT, 0, Segment.NO_COLOR);
		NetworkSnapshot snapshot = NetworkSnapshot.of(network(h).graph(), core(h, PLAYER_A)).orElseThrow();
		h.assertTrue(snapshot.devices().stream().anyMatch(node -> node.pos().equals(core(h, LEFT))),
				"a table block with no cable is shown");
		h.succeed();
	}

	@GameTest
	public void mixerSurvivesSaveAndLoad(GameTestHelper h) {
		mixer(h, MIDDLE);
		mixer(h, RIGHT);
		Tag saved = CableGraphCodec.GRAPH.encodeStart(NbtOps.INSTANCE, network(h).graph()).getOrThrow();
		CableGraph read = CableGraphCodec.GRAPH.parse(NbtOps.INSTANCE, saved).getOrThrow();
		h.assertValueEqual(read.systems().table(core(h, MIDDLE)).map(table -> table.blocks()),
				Optional.of(List.of(core(h, MIDDLE), core(h, RIGHT))), "table read back");
		h.succeed();
	}

	@GameTest
	public void threeDigitalBlocksFuseWithOneMaster(GameTestHelper h) {
		digital(h, LEFT);
		digital(h, MIDDLE);
		digital(h, RIGHT);
		masters(h, List.of(LEFT, MIDDLE, RIGHT), List.of(false, false, true));
		h.succeed();
	}

	@GameTest
	public void digitalAndAnalogBlocksDoNotFuse(GameTestHelper h) {
		mixer(h, MIDDLE);
		speakerOn(h, MIDDLE, 5, new BlockPos(2, 2, 6));
		digital(h, RIGHT);
		masters(h, List.of(MIDDLE, RIGHT), List.of(true, true));
		h.assertTrue(plugged(h, MIDDLE, 5), "the analog Master keeps its cable");
		h.succeed();
	}

	@GameTest
	public void matrixCableStaysWhenTheMasterMoves(GameTestHelper h) {
		digital(h, MIDDLE);
		speakerOn(h, MIDDLE, 5, new BlockPos(2, 2, 6));
		speakerOn(h, MIDDLE, 7, new BlockPos(4, 2, 6));
		digital(h, RIGHT);
		h.assertFalse(plugged(h, MIDDLE, 5), "Master output of the old Master unplugged");
		h.assertTrue(plugged(h, MIDDLE, 7), "every block keeps its Matrix");
		h.succeed();
	}

	@GameTest
	public void digitalMixerSurvivesSaveAndLoad(GameTestHelper h) {
		digital(h, MIDDLE);
		digital(h, RIGHT);
		speakerOn(h, MIDDLE, 8, new BlockPos(2, 2, 6));
		Tag saved = CableGraphCodec.GRAPH.encodeStart(NbtOps.INSTANCE, network(h).graph()).getOrThrow();
		CableGraph read = CableGraphCodec.GRAPH.parse(NbtOps.INSTANCE, saved).getOrThrow();
		h.assertValueEqual(read.systems().table(core(h, MIDDLE)).map(table -> table.blocks()),
				Optional.of(List.of(core(h, MIDDLE), core(h, RIGHT))), "table read back");
		h.assertTrue(read.at(new SocketRef(core(h, MIDDLE), 8)).isPresent(), "Matrix cable read back");
		h.succeed();
	}

	@GameTest
	public void digitalBlockIsTallerThanTheAnalogOne(GameTestHelper h) {
		digital(h, MIDDLE);
		mixer(h, LEFT);
		h.assertValueEqual(top(h, MIDDLE), Pixels.of(12), "height of the digital block");
		h.assertValueEqual(top(h, LEFT), Pixels.of(9), "height of the analog block");
		h.succeed();
	}

	private static double top(GameTestHelper h, BlockPos pos) {
		return h.getBlockState(pos).getShape(h.getLevel(), h.absolutePos(pos)).max(Direction.Axis.Y);
	}

	@GameTest
	public void aMatrixFeedsItsSpeaker(GameTestHelper h) {
		digital(h, MIDDLE);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER_A);
		LinkedSpeakerGameTest.place(h, AmpBlocks.COMPACT, AMP);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, TOP);
		CableNetworkGameTest.link(h, PLAYER_A, 0, MIDDLE, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, MIDDLE, 7, AMP, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, AMP, 2, TOP, 0, Segment.NO_COLOR);
		playing(h, PLAYER_A);
		h.runAfterDelay(2, () -> {
			h.assertValueEqual(loaded(h, PLAYER_A), List.of(h.absolutePos(TOP)), "speakers behind the Matrix");
			h.succeed();
		});
	}
}
