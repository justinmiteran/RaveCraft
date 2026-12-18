package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.CableNetworkGameTest.PLAYER;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.RED;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.TOP;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.cablesAround;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.core;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.network;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.sent;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.unplugged;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Lay;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.cable.CableNetwork;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What a laid cable does when the block holding one of its clips changes. */
public class CableClipBlockGameTest {
	/** A cable hung from {@code top} down to a speaker on a column, held by a clip on a stone at {@code hostY}. */
	private static BlockPos hangClipped(GameTestHelper h, int topY, int hostY) {
		BlockPos low = new BlockPos(1, 2, 1);
		BlockPos high = new BlockPos(1, topY, 1);
		BlockPos host = new BlockPos(1, hostY, 1);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, low);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, high);
		h.getLevel().setBlock(h.absolutePos(host), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
		BlockPos at = h.absolutePos(host);
		Clip clip = new Clip(CableDevice.pos(at), ClipFace.UP, new Vec(at.getX() + 0.5, at.getY() + 1 + Pixels.ONE,
				at.getZ() + 0.5));
		ConnectResult result = network(h).connect(h.absolutePos(low), 0, h.absolutePos(high), 0, RED, List.of(clip));
		h.assertValueEqual(result, ConnectResult.CONNECTED, "cable held by a clip");
		return host;
	}

	private static void tightened(GameTestHelper h, BlockPos host, BlockPos low) {
		Optional<Segment> segment = network(h).graph().at(new SocketRef(core(h, low), 0));
		h.assertValueEqual(segment.map(s -> s.clips().size()), Optional.of(0), "clips left on the cable");
		h.assertValueEqual(cablesAround(h, host), 1, "cables dropped at the block");
	}

	@GameTest(maxTicks = 40)
	public void breakingAClipBlockTightensAShortCable(GameTestHelper h) {
		BlockPos host = hangClipped(h, 12, 7);
		h.getLevel().setBlock(h.absolutePos(host), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		h.runAfterDelay(2, () -> {
			tightened(h, host, new BlockPos(1, 2, 1));
			h.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void breakingAClipBlockUnplugsALongCable(GameTestHelper h) {
		BlockPos host = hangClipped(h, 22, 12);
		h.getLevel().setBlock(h.absolutePos(host), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		h.runAfterDelay(2, () -> {
			unplugged(h, host, new BlockPos(1, 2, 1), new BlockPos(1, 22, 1));
			h.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void clipSurvivesWhenItsBlockIsReplacedBySolid(GameTestHelper h) {
		BlockPos host = hangClipped(h, 22, 12);
		h.getLevel().setBlock(h.absolutePos(host), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
		h.runAfterDelay(2, () -> {
			Optional<Segment> segment = network(h).graph().at(new SocketRef(core(h, new BlockPos(1, 2, 1)), 0));
			h.assertValueEqual(segment.map(s -> s.clips().size()), Optional.of(1), "clips on the cable");
			h.assertValueEqual(cablesAround(h, host), 0, "cables dropped");
			h.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void anExplodedClipBlockCounts(GameTestHelper h) {
		BlockPos host = hangClipped(h, 12, 7);
		BlockPos at = h.absolutePos(host);
		h.getLevel().explode(null, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 3.0F,
				Level.ExplosionInteraction.BLOCK);
		h.runAfterDelay(2, () -> {
			tightened(h, host, new BlockPos(1, 2, 1));
			h.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void aBlockChangeOffTheServerThreadIsIgnored(GameTestHelper h) throws InterruptedException {
		BlockPos host = hangClipped(h, 12, 7);
		BlockPos at = h.absolutePos(host);
		Thread worker = new Thread(() -> CableNetwork.blockChanged(h.getLevel(), at));
		worker.start();
		worker.join();
		// The block goes without the hook, so only the worker's call could have marked it.
		h.getLevel().getChunkAt(at).setBlockState(at, Blocks.AIR.defaultBlockState(), 0);
		h.runAfterDelay(2, () -> {
			Optional<Segment> segment = network(h).graph().at(new SocketRef(core(h, new BlockPos(1, 2, 1)), 0));
			h.assertValueEqual(segment.map(s -> s.clips().size()), Optional.of(1), "clips on the cable");
			h.succeed();
		});
	}

	/** A clip on the top face of a stone placed at {@code host}. */
	private static Clip stoneClip(GameTestHelper h, BlockPos host) {
		h.getLevel().setBlock(h.absolutePos(host), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
		BlockPos at = h.absolutePos(host);
		return new Clip(CableDevice.pos(at), ClipFace.UP, new Vec(at.getX() + 0.5, at.getY() + 1 + Pixels.ONE,
				at.getZ() + 0.5));
	}

	@GameTest
	public void clientsSeeALooseCable(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		Clip clip = stoneClip(h, new BlockPos(1, 4, 1));
		ConnectResult result = network(h).leave(h.absolutePos(PLAYER), 0, RED, List.of(clip));
		h.assertValueEqual(result, ConnectResult.CONNECTED, "cable left hanging");
		CableView view = sent(h, h.getBlockEntity(PLAYER, SpeakerBlockEntity.class),
				new SpeakerBlockEntity(h.absolutePos(PLAYER), h.getBlockState(PLAYER)));
		h.assertTrue(view.loose(), "the view is loose");
		h.assertTrue(view.draws(), "the device draws its loose cable");
		h.assertValueEqual(view.otherEnd(), core(h, PLAYER), "other end");
		h.assertValueEqual(view.to(), clip.spot(), "the free end");
		h.assertValueEqual(view.clips(), List.of(clip), "clips");
		h.succeed();
	}

	@GameTest
	public void theNetworkResumesAndRejoinsALooseEnd(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, TOP);
		Clip clip = stoneClip(h, new BlockPos(2, 4, 1));
		network(h).leave(h.absolutePos(PLAYER), 0, RED, List.of(clip));
		SocketRef player = new SocketRef(core(h, PLAYER), 0);
		h.assertTrue(network(h).aimedClips().at(h.absolutePos(new BlockPos(2, 4, 1)), Direction.UP, new Vec3(
				clip.spot().x() + 0.05, clip.spot().y(), clip.spot().z())).isPresent(), "the clip is aimed at");
		h.assertTrue(network(h).aimedClips().at(h.absolutePos(new BlockPos(2, 4, 1)), Direction.UP, new Vec3(
				clip.spot().x() + 0.5, clip.spot().y(), clip.spot().z())).isEmpty(), "too far from the clip");
		Lay lay = new Lay(new SocketRef(core(h, TOP), 0), RED, List.of());
		ConnectResult result = network(h).join(h.absolutePos(TOP), 0, lay, player);
		h.assertValueEqual(result, ConnectResult.CONNECTED, "rejoined");
		h.assertTrue(network(h).graph().loose().at(player).isEmpty(), "no loose end left");
		h.assertTrue(network(h).graph().at(player).isPresent(), "a complete cable");
		h.succeed();
	}

	@GameTest
	public void theNetworkResumesALooseEnd(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		Clip clip = stoneClip(h, new BlockPos(2, 4, 1));
		network(h).leave(h.absolutePos(PLAYER), 0, RED, List.of(clip));
		SocketRef player = new SocketRef(core(h, PLAYER), 0);
		h.assertValueEqual(network(h).resume(player).map(cable -> cable.clips()), Optional.of(List.of(clip)),
				"cable resumed");
		h.assertTrue(network(h).graph().loose().at(player).isEmpty(), "no loose end left");
		h.assertTrue(network(h).resume(player).isEmpty(), "nothing to resume twice");
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void breakingAClipBlockOfALongCableLeavesTwoLooseEnds(GameTestHelper h) {
		BlockPos low = new BlockPos(1, 2, 1);
		BlockPos high = new BlockPos(1, 22, 1);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, low);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, high);
		Clip first = stoneClip(h, new BlockPos(1, 5, 1));
		Clip middle = stoneClip(h, new BlockPos(1, 11, 1));
		Clip last = stoneClip(h, new BlockPos(1, 20, 1));
		ConnectResult result = network(h).connect(h.absolutePos(low), 0, h.absolutePos(high), 0, RED,
				List.of(first, middle, last));
		h.assertValueEqual(result, ConnectResult.CONNECTED, "cable held by three clips");
		h.getLevel().setBlock(h.absolutePos(new BlockPos(1, 11, 1)), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		h.runAfterDelay(2, () -> {
			h.assertValueEqual(network(h).graph().loose().at(new SocketRef(core(h, low), 0)).map(c -> c.clips()),
					Optional.of(List.of(first)), "loose end at the low device");
			h.assertValueEqual(network(h).graph().loose().at(new SocketRef(core(h, high), 0)).map(c -> c.clips()),
					Optional.of(List.of(last)), "loose end at the high device");
			h.assertValueEqual(cablesAround(h, new BlockPos(1, 11, 1)), 0, "cables dropped at the block");
			h.succeed();
		});
	}
}
