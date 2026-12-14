package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.CableNetworkGameTest.cablesAround;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.core;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.network;

import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableGraph;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClipFace;
import com.ravecraft.mod.core.cable.ConnectResult;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.cable.SocketRef;
import com.ravecraft.mod.registry.MixerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.cable.CableGraphCodec;
import java.util.List;
import java.util.Optional;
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

	private static void mixer(GameTestHelper h, BlockPos pos, Direction facing) {
		h.setBlock(pos.below(), Blocks.STONE);
		h.setBlock(pos, MixerBlocks.ANALOG.defaultBlockState().setValue(MixerBlock.FACING, facing));
	}

	private static void mixer(GameTestHelper h, BlockPos pos) {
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
	public void turnedBlockCutsTheTable(GameTestHelper h) {
		mixer(h, LEFT);
		mixer(h, MIDDLE);
		mixer(h, RIGHT);
		mixer(h, MIDDLE, Direction.EAST);
		masters(h, List.of(LEFT, MIDDLE, RIGHT), List.of(true, true, true));
		h.succeed();
	}

	@GameTest
	public void masterMovesAndItsCablesUnplug(GameTestHelper h) {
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
		h.assertFalse(plugged(h, MIDDLE, 5) || plugged(h, MIDDLE, 6), "Master outputs of the old Master unplugged");
		h.assertTrue(network(h).graph().loose().at(new SocketRef(core(h, hanging), 0)).isPresent(),
				"the clipped cable hangs from the speaker");
		h.runAfterDelay(2, () -> {
			h.assertTrue(cablesAround(h, MIDDLE) > 0, "the unclipped cable falls");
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
}
