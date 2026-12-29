package com.ravecraft.mod.gametest;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.speaker.HomeSpeakerWood;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.core.speaker.SpeakerSettings;
import com.ravecraft.mod.network.AudioRelay;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.MixerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import com.ravecraft.mod.world.audio.SpeakerCommands;
import com.ravecraft.mod.world.audio.SpeakerHandle;
import com.ravecraft.mod.world.audio.SpeakerHostNotices;
import com.ravecraft.mod.world.audio.SpeakerHosts;
import com.ravecraft.mod.world.audio.SpeakerOutput;
import com.ravecraft.mod.world.audio.StreamOutputNotices;
import com.ravecraft.mod.world.audio.StreamOutputsNotice;
import com.ravecraft.mod.world.audio.StreamSessions;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What a playing media player tells clients: the speakers its sound comes out of. */
public class StreamOutputsGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos TOP = new BlockPos(7, 2, 1);
	private static final BlockPos SUB = new BlockPos(7, 2, 4);
	private static final float MOCK_CHUNKS_PER_TICK = 64F;
	private static final BlockPos NEXT_TOP = new BlockPos(8, 2, 1);
	private static final BlockPos FAR_TOP = new BlockPos(10, 2, 1);
	/** Two touching bookshelf speakers at full volume. */
	private static final double TWO_SHELVES_RADIUS = 79.0;
	private static final double TOLERANCE = 0.5;
	private static final int QUIET = 1;
	/** Facing north, the block of lower x is the Master. */
	private static final BlockPos MIXER_MASTER = new BlockPos(3, 2, 4);
	private static final BlockPos MIXER = new BlockPos(4, 2, 4);

	static UUID poweredPlayer(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		h.getBlockEntity(PLAYER, SpeakerBlockEntity.class).togglePower();
		return h.getBlockEntity(PLAYER, SpeakerBlockEntity.class).data().id();
	}

	/** A powered player linked to a top. */
	private static UUID linkedPlayer(GameTestHelper h) {
		UUID id = poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), TOP);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		return id;
	}

	private static SpeakerHandle handle(GameTestHelper h, UUID id) {
		return SpeakerHosts.of(h.getLevel().getServer()).handle(id).orElseThrow();
	}

	static int session(GameTestHelper h, UUID id) {
		return StreamSessions.of(h.getLevel().getServer()).table().byKey(id).orElseThrow().id();
	}

	static List<BlockPos> outputs(GameTestHelper h, int session) {
		return StreamOutputNotices.of(h.getLevel().getServer()).noticeOf(session).orElseThrow().outputs().stream()
				.map(StreamOutputsNotice.Output::pos).toList();
	}

	private static ServerPlayer at(GameTestHelper h, Vec3 pos) {
		ServerPlayer player = h.makeMockServerPlayerInLevel();
		player.setPos(pos);
		// A mock client never acknowledges its chunks: without this, the server sends it one batch and no more, which
		// may miss the chunk it stands in depending on where the test runs.
		player.connection.chunkSender.onChunkBatchReceivedByClient(MOCK_CHUNKS_PER_TICK);
		return player;
	}

	@GameTest(maxTicks = 40)
	public void playerRelaysFromItsSpeakers(GameTestHelper h) {
		UUID id = linkedPlayer(h);
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		SpeakerCommands.command(owner, id, Command.VOLUME, QUIET);
		double radius = AudioRelay.relayRadius(handle(h, id), SpeakerKind.BOOKSHELF);
		h.assertTrue(radius > 0, "a quiet top is still heard");
		Vec3 top = Vec3.atCenterOf(h.absolutePos(TOP));
		ServerPlayer far = at(h, top.add(radius - 2, 0, 0));
		ServerPlayer near = at(h, top.add(-(radius + 2), 0, 0));
		h.runAfterDelay(3, () -> {
			Set<ServerPlayer> listeners = AudioRelay.listeners(handle(h, id), owner.getUUID());
			h.assertTrue(listeners.contains(far), "heard near the top, far from the player");
			h.assertFalse(listeners.contains(near), "not heard near the player, out of reach of the top");
			h.assertFalse(listeners.contains(owner), "the owner plays it itself");
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner, far, near);
		});
	}

	@GameTest(maxTicks = 40)
	public void theOutputsTellWhereTheSpeakersLook(GameTestHelper h) {
		UUID id = poweredPlayer(h);
		h.setBlock(TOP.below(), Blocks.STONE);
		h.setBlock(TOP, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK).defaultBlockState()
				.setValue(LinkedSpeakerBlock.FACING, Direction.EAST));
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.assertValueEqual(StreamOutputNotices.of(h.getLevel().getServer()).noticeOf(session(h, id)).orElseThrow()
				.outputs().getFirst().facing(), Facing4.EAST, "facing told");
		SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
	}

	@GameTest(maxTicks = 40)
	public void outputsFollowTheGraph(GameTestHelper h) {
		UUID id = poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), TOP);
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		int session = session(h, id);
		h.assertValueEqual(outputs(h, session), List.of(), "no speaker yet");
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		h.runAfterDelay(2, () -> {
			h.assertValueEqual(outputs(h, session), List.of(h.absolutePos(TOP)), "the new top");
			CableNetworkGameTest.network(h).unplug(h.absolutePos(TOP), 0);
		});
		h.runAfterDelay(4, () -> {
			h.assertValueEqual(outputs(h, session), List.of(), "unplugged");
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}

	@GameTest(maxTicks = 40)
	public void aListenerGetsTheOutputsBeforeItsFirstChunk(GameTestHelper h) {
		UUID id = linkedPlayer(h);
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		int session = session(h, id);
		ServerPlayer listener = (ServerPlayer) h.makeMockServerPlayer(GameType.SURVIVAL);
		h.assertTrue(SpeakerHostNotices.of(h.getLevel().getServer()).tellHost(listener, session), "host told");
		h.assertTrue(StreamOutputNotices.of(h.getLevel().getServer()).tellOutputs(listener, session), "outputs told");
		h.assertFalse(StreamOutputNotices.of(h.getLevel().getServer()).tellOutputs(listener, session), "not told twice");
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.HOME_SUB, HomeSpeakerWood.OAK), SUB);
		CableNetworkGameTest.link(h, TOP, 1, SUB, 0, Segment.NO_COLOR);
		h.runAfterDelay(2, () -> {
			h.assertTrue(StreamOutputNotices.of(h.getLevel().getServer()).tellOutputs(listener, session), "told again after a change");
			h.assertFalse(StreamOutputNotices.of(h.getLevel().getServer()).tellOutputs(listener, session), "once per change");
			h.assertValueEqual(outputs(h, session).size(), 2, "top and sub");
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}

	@GameTest
	public void standaloneSpeakerSendsNoOutputs(GameTestHelper h) {
		BlockPos pos = SharedQueueGameTest.poweredSpeaker(h);
		ServerPlayer owner = SharedQueueGameTest.online(h, 2);
		UUID id = Speakers.idAt(h, pos);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.assertTrue(StreamOutputNotices.of(h.getLevel().getServer()).noticeOf(session(h, id)).isEmpty(), "no outputs notice");
		List<SpeakerOutput> outputs = handle(h, id).outputs();
		h.assertValueEqual(outputs.size(), 1, "itself");
		h.assertValueEqual(outputs.getFirst().kind(), SpeakerKind.PORTABLE, "its kind");
		h.assertValueEqual(outputs.getFirst().block(), Optional.of(pos), "its block");
		SharedQueueGameTest.finish(h, pos, owner);
	}

	@GameTest(maxTicks = 40)
	public void twoTouchingTopsRelayFurther(GameTestHelper h) {
		UUID id = linkedPlayer(h);
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		SpeakerCommands.command(owner, id, Command.VOLUME, SpeakerSettings.MAX_VOLUME);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), NEXT_TOP);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), FAR_TOP);
		CableNetworkGameTest.link(h, TOP, 1, NEXT_TOP, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, NEXT_TOP, 1, FAR_TOP, 0, Segment.NO_COLOR);
		h.runAfterDelay(3, () -> {
			SpeakerHandle handle = handle(h, id);
			List<SpeakerOutput> outputs = handle.outputs();
			List<Integer> sizes = handle.groupSizes();
			h.assertValueEqual(sizes.size(), outputs.size(), "one size per output");
			for (int i = 0; i < outputs.size(); i++) {
				BlockPos block = outputs.get(i).block().orElseThrow();
				int expected = block.equals(h.absolutePos(FAR_TOP)) ? 1 : 2;
				h.assertValueEqual(sizes.get(i), expected, "group size at " + block);
			}
			double radius = AudioRelay.relayRadius(handle, SpeakerKind.BOOKSHELF, 2);
			h.assertTrue(Math.abs(radius - TWO_SHELVES_RADIUS) <= TOLERANCE, "radius of two shelves: " + radius);
			h.assertTrue(radius > AudioRelay.relayRadius(handle, SpeakerKind.BOOKSHELF), "a group is heard farther");
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}

	@GameTest(maxTicks = 40)
	public void aPathTellsTheBlocksOfItsTable(GameTestHelper h) {
		UUID id = poweredPlayer(h);
		for (BlockPos pos : List.of(MIXER, MIXER_MASTER)) {
			LinkedSpeakerGameTest.place(h, MixerBlocks.DIGITAL, pos);
		}
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), TOP);
		CableNetworkGameTest.link(h, PLAYER, 0, MIXER, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, MIXER_MASTER, MixerModel.DIGITAL.plan().socket(Port.MASTER_OUT, 0, Side.LEFT), TOP, 0, Segment.NO_COLOR);
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.runAfterDelay(2, () -> {
			List<BlockPos> table = StreamOutputNotices.of(h.getLevel().getServer()).noticeOf(session(h, id))
					.orElseThrow().outputs().getFirst().paths().getFirst().hops().getFirst().table().stream()
					.map(pos -> new BlockPos(pos.x(), pos.y(), pos.z())).toList();
			h.assertValueEqual(table, List.of(h.absolutePos(MIXER), h.absolutePos(MIXER_MASTER)),
					"the table, its Master last");
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}
}
