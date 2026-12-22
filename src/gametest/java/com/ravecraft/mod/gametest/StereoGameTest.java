package com.ravecraft.mod.gametest;

import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.core.speaker.HomeSpeakerWood;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import com.ravecraft.mod.world.audio.SpeakerCommands;
import com.ravecraft.mod.world.audio.SpeakerHandle;
import com.ravecraft.mod.world.audio.SpeakerHosts;
import com.ravecraft.mod.world.audio.SpeakerPlayback;
import com.ravecraft.mod.world.audio.SpeakerWatchers;
import com.ravecraft.mod.world.audio.StreamOutputNotices;
import com.ravecraft.mod.world.audio.StreamOutputsNotice;
import com.ravecraft.mod.world.audio.StreamSessions;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;

/** The channel layout saved with the media player. */
public class StereoGameTest {
	private static final BlockPos POS = new BlockPos(1, 2, 1);

	private static SpeakerBlockEntity speaker(GameTestHelper h) {
		return h.getBlockEntity(POS, SpeakerBlockEntity.class);
	}

	@GameTest(maxTicks = 80)
	public void layoutSurvivesBreaking(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, POS);
		UUID id = speaker(h).data().id();
		ServerPlayer owner = Clicks.player(h);
		SpeakerCommands.command(owner, id, Command.LAYOUT, ChannelLayout.STEREO.ordinal());
		h.assertValueEqual(speaker(h).data().settings().layout(), ChannelLayout.STEREO, "set");
		h.getLevel().destroyBlock(h.absolutePos(POS), true);
		ItemEntity drop = h.getEntities(EntityTypes.ITEM, POS, 2).getFirst();
		h.assertValueEqual(drop.getItem().get(ModDataComponents.SPEAKER).settings().layout(), ChannelLayout.STEREO,
				"kept in the item");
		ItemStack stack = drop.getItem().copy();
		drop.discard();
		owner.setItemInHand(InteractionHand.MAIN_HAND, stack);
		h.runAfterDelay(5, () -> {
			Clicks.click(h, owner, POS.below(), stack, false);
			h.assertValueEqual(speaker(h).data().settings().layout(), ChannelLayout.STEREO, "kept once placed");
			CarriedSpeakerGameTest.cleanUp(h, List.of(id), owner);
			h.succeed();
		});
	}

	@GameTest
	public void oldDataLoadsMono(GameTestHelper h) {
		Tag encoded = SpeakerData.CODEC.encodeStart(NbtOps.INSTANCE, SpeakerData.create()).getOrThrow();
		CompoundTag old = (CompoundTag) encoded;
		old.remove("layout");
		old.remove("queue");
		SpeakerData data = SpeakerData.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
		h.assertValueEqual(data.settings().layout(), ChannelLayout.MONO, "mono by default");
		h.succeed();
	}

	// The network tester reads the layout from the client's copy of the block: a change must reach it.
	@GameTest
	public void layoutChangeIsSentToClients(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, POS);
		UUID id = speaker(h).data().id();
		ServerPlayer owner = Clicks.player(h);
		BlockPos pos = h.absolutePos(POS);
		ChunkHolder holder = h.getLevel().getChunkSource().chunkMap.getUpdatingChunkIfPresent(ChunkPos.pack(pos));
		h.assertTrue(holder != null, "chunk holder");
		holder.broadcastChanges(h.getLevel().getChunkAt(pos));
		h.assertFalse(holder.hasChangesToBroadcast(), "nothing pending before the command");
		SpeakerCommands.command(owner, id, Command.LAYOUT, ChannelLayout.STEREO.ordinal());
		h.assertTrue(holder.hasChangesToBroadcast(), "the block entity update is queued for the clients");
		CarriedSpeakerGameTest.cleanUp(h, List.of(id), owner);
		h.succeed();
	}

	// The screen's mono/stereo button shows the layout of the latest state: a change must reach the open screens.
	@GameTest
	public void layoutChangeRefreshesWatchers(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, POS);
		UUID id = speaker(h).data().id();
		ServerPlayer owner = Clicks.player(h);
		SpeakerWatchers watchers = SpeakerWatchers.of(h.getLevel().getServer());
		watchers.watch(owner, id, true);
		watchers.flush();
		h.assertFalse(watchers.isDirty(id), "clean after the flush");
		SpeakerCommands.command(owner, id, Command.LAYOUT, ChannelLayout.STEREO.ordinal());
		h.assertTrue(watchers.isDirty(id), "a layout change while paused marks the screen stale");
		watchers.flush();
		watchers.watch(owner, id, false);
		CarriedSpeakerGameTest.cleanUp(h, List.of(id), owner);
		h.succeed();
	}

	@GameTest
	public void layoutWhilePausedStartsNothing(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, POS);
		speaker(h).togglePower();
		UUID id = speaker(h).data().id();
		ServerPlayer owner = Clicks.player(h);
		SpeakerCommands.add(owner, id, SharedQueueGameTest.newEntries(1));
		SpeakerCommands.command(owner, id, Command.LAYOUT, ChannelLayout.STEREO.ordinal());
		h.assertValueEqual(speaker(h).data().settings().layout(), ChannelLayout.STEREO, "set");
		h.assertTrue(StreamSessions.of(h.getLevel().getServer()).table().byKey(id).isEmpty(), "no session opened");
		CarriedSpeakerGameTest.cleanUp(h, List.of(id), owner);
		h.succeed();
	}

	@GameTest
	public void playAfterLayoutOrdersStereo(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, POS);
		speaker(h).togglePower();
		UUID id = speaker(h).data().id();
		ServerPlayer owner = SharedQueueGameTest.online(h, 2);
		SpeakerCommands.add(owner, id, SharedQueueGameTest.newEntries(1));
		SpeakerCommands.command(owner, id, Command.LAYOUT, ChannelLayout.STEREO.ordinal());
		SpeakerCommands.command(owner, id, Command.PLAY);
		h.assertValueEqual(SpeakerPlayback.of(h.getLevel().getServer()).orderLayout(id), Optional.of(ChannelLayout.STEREO),
				"ordered in stereo");
		CarriedSpeakerGameTest.cleanUp(h, List.of(id), owner);
		h.succeed();
	}

	@GameTest
	public void layoutWhilePlayingRestartsInPlace(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, POS);
		speaker(h).togglePower();
		UUID id = speaker(h).data().id();
		ServerPlayer owner = SharedQueueGameTest.online(h, 2);
		SpeakerCommands.add(owner, id, SharedQueueGameTest.newEntries(1));
		SpeakerHandle handle = SpeakerHosts.of(h.getLevel().getServer()).handle(id).orElseThrow();
		SpeakerCommands.command(owner, id, Command.PLAY);
		SpeakerPlayback playback = SpeakerPlayback.of(h.getLevel().getServer());
		playback.onStreamStarted(owner, StreamSessions.of(h.getLevel().getServer()).table().byKey(id).orElseThrow().id(), 100_000);
		SpeakerCommands.command(owner, id, Command.SEEK, 30_000);
		h.assertValueEqual(playback.orderLayout(id), Optional.of(ChannelLayout.MONO), "ordered in mono");
		SpeakerCommands.command(owner, id, Command.LAYOUT, ChannelLayout.STEREO.ordinal());
		h.assertTrue(playback.isPlaying(id), "still playing");
		h.assertValueEqual(playback.orderLayout(id), Optional.of(ChannelLayout.STEREO), "reordered in stereo");
		h.assertTrue(playback.liveQueue(id, handle.queue()).positionMs() >= 30_000, "position kept");
		CarriedSpeakerGameTest.cleanUp(h, List.of(id), owner);
		h.succeed();
	}

	@GameTest
	public void standaloneSpeakerIgnoresLayout(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.PORTABLE_SPEAKER, POS);
		SpeakerCommands.command(Clicks.player(h), speaker(h).data().id(), Command.LAYOUT, ChannelLayout.STEREO.ordinal());
		h.assertValueEqual(speaker(h).data().settings().layout(), ChannelLayout.MONO, "still mono");
		h.succeed();
	}

	private static final BlockPos TOP_LEFT = new BlockPos(7, 2, 1);
	private static final BlockPos TOP_RIGHT = new BlockPos(7, 2, 3);
	private static final BlockPos SUB = new BlockPos(7, 2, 5);

	/** A powered player in {@code layout}, playing. Returns its id. */
	private static UUID playing(GameTestHelper h, ChannelLayout layout, ServerPlayer owner) {
		speaker(h).togglePower();
		UUID id = speaker(h).data().id();
		SpeakerCommands.command(owner, id, Command.LAYOUT, layout.ordinal());
		CarriedSpeakerGameTest.play(h, owner, id);
		return id;
	}

	private static List<OutputChannel> channels(GameTestHelper h, UUID id) {
		int session = StreamSessions.of(h.getLevel().getServer()).table().byKey(id).orElseThrow().id();
		return StreamOutputNotices.of(h.getLevel().getServer()).noticeOf(session).orElseThrow().outputs().stream()
				.map(StreamOutputsNotice.Output::channel).toList();
	}

	private static void wireTopsAndSub(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, POS);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), TOP_LEFT);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), TOP_RIGHT);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.HOME_SUB, HomeSpeakerWood.OAK), SUB);
		CableNetworkGameTest.link(h, POS, 0, TOP_LEFT, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, POS, 1, TOP_RIGHT, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, TOP_RIGHT, 1, SUB, 0, Segment.NO_COLOR);
	}

	@GameTest(maxTicks = 40)
	public void stereoOutputsFollowSockets(GameTestHelper h) {
		ServerPlayer owner = Clicks.player(h);
		wireTopsAndSub(h);
		UUID id = playing(h, ChannelLayout.STEREO, owner);
		h.assertValueEqual(channels(h, id), List.of(OutputChannel.LEFT, OutputChannel.RIGHT, OutputChannel.BOTH), "channels");
		SharedQueueGameTest.finish(h, h.absolutePos(POS), owner);
	}

	@GameTest(maxTicks = 40)
	public void oneSocketStaysItsChannel(GameTestHelper h) {
		ServerPlayer owner = Clicks.player(h);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, POS);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), TOP_RIGHT);
		CableNetworkGameTest.link(h, POS, 1, TOP_RIGHT, 0, Segment.NO_COLOR);
		UUID id = playing(h, ChannelLayout.STEREO, owner);
		h.assertValueEqual(channels(h, id), List.of(OutputChannel.RIGHT), "right");
		SharedQueueGameTest.finish(h, h.absolutePos(POS), owner);
	}

	@GameTest(maxTicks = 40)
	public void monoOutputsAreBoth(GameTestHelper h) {
		ServerPlayer owner = Clicks.player(h);
		wireTopsAndSub(h);
		UUID id = playing(h, ChannelLayout.MONO, owner);
		h.assertValueEqual(channels(h, id), List.of(OutputChannel.BOTH, OutputChannel.BOTH, OutputChannel.BOTH), "all");
		SharedQueueGameTest.finish(h, h.absolutePos(POS), owner);
	}

	@GameTest(maxTicks = 40)
	public void layoutResendsOutputs(GameTestHelper h) {
		ServerPlayer owner = Clicks.player(h);
		wireTopsAndSub(h);
		UUID id = playing(h, ChannelLayout.MONO, owner);
		SpeakerCommands.command(owner, id, Command.LAYOUT, ChannelLayout.STEREO.ordinal());
		h.assertValueEqual(channels(h, id), List.of(OutputChannel.LEFT, OutputChannel.RIGHT, OutputChannel.BOTH), "new notice");
		SharedQueueGameTest.finish(h, h.absolutePos(POS), owner);
	}
}
