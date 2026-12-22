package com.ravecraft.mod.gametest;

import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.audio.stream.SessionTable.Session;
import com.ravecraft.mod.core.queue.QueueEntry;
import com.ravecraft.mod.core.queue.RepeatMode;
import com.ravecraft.mod.core.queue.SpeakerQueue;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import com.ravecraft.mod.world.audio.SpeakerCommands.NewEntry;
import com.ravecraft.mod.world.audio.SpeakerCommands;
import com.ravecraft.mod.world.audio.SpeakerPlayback;
import com.ravecraft.mod.world.audio.StreamSessions;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

public class SharedQueueGameTest {
	static final BlockPos SPEAKER = new BlockPos(1, 1, 1);

	static BlockPos poweredSpeaker(GameTestHelper h) {
		h.setBlock(SPEAKER, ModBlocks.PORTABLE_SPEAKER);
		be(h).togglePower();
		return h.absolutePos(SPEAKER);
	}

	static SpeakerBlockEntity be(GameTestHelper h) {
		return h.getBlockEntity(SPEAKER, SpeakerBlockEntity.class);
	}

	static SpeakerQueue queue(GameTestHelper h) {
		return be(h).data().queue();
	}

	/** A player in the server's player list (so its entries are playable), {@code distance} blocks east. */
	static ServerPlayer online(GameTestHelper h, double distance) {
		ServerPlayer player = h.makeMockServerPlayerInLevel();
		moveTo(h, player, distance);
		return player;
	}

	private static void moveTo(GameTestHelper h, ServerPlayer player, double distance) {
		Vec3 centre = Vec3.atBottomCenterOf(h.absolutePos(SPEAKER));
		player.setPos(centre.x + distance, centre.y, centre.z);
	}

	static void leave(GameTestHelper h, ServerPlayer player) {
		h.getLevel().getServer().getPlayerList().remove(player);
		SpeakerPlayback.of(h.getLevel().getServer()).onDisconnect(player.getUUID());
	}

	static List<NewEntry> newEntries(int count) {
		List<NewEntry> list = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			list.add(new NewEntry(UUID.randomUUID(), "track " + i));
		}
		return list;
	}

	static Optional<Session<UUID>> session(GameTestHelper h, BlockPos pos) {
		return StreamSessions.of(h.getLevel().getServer()).table().byKey(Speakers.idAt(h, pos));
	}

	static int sessionId(GameTestHelper h, BlockPos pos) {
		return session(h, pos).orElseThrow().id();
	}

	static UUID entryId(GameTestHelper h, int index) {
		return queue(h).entries().get(index).entryId();
	}

	static void finish(GameTestHelper h, BlockPos pos, ServerPlayer... players) {
		SpeakerCommands.command(players[0], Speakers.idAt(h, pos), Command.CLEAR);
		for (ServerPlayer player : players) {
			leave(h, player);
		}
		h.succeed();
	}

	@GameTest
	public void addInReachAppends(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer player = online(h, 2);
		SpeakerCommands.add(player, Speakers.idAt(h, pos), newEntries(2));
		h.assertValueEqual(queue(h).entries().size(), 2, "entries");
		QueueEntry first = queue(h).entries().getFirst();
		h.assertValueEqual(first.owner(), player.getUUID(), "owner");
		h.assertValueEqual(first.title(), "track 0", "title");
		h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "adding does not play");
		finish(h, pos, player);
	}

	@GameTest
	public void addOutOfReachIgnored(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer player = online(h, 20);
		SpeakerCommands.add(player, Speakers.idAt(h, pos), newEntries(2));
		h.assertTrue(queue(h).entries().isEmpty(), "ignored");
		leave(h, player);
		h.succeed();
	}

	@GameTest
	public void playStartsSessionForEntryOwner(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		ServerPlayer presser = online(h, -2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(1));
		SpeakerCommands.command(presser, Speakers.idAt(h, pos), Command.PLAY);
		h.assertTrue(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "playing");
		h.assertValueEqual(session(h, pos).orElseThrow().owner(), owner.getUUID(), "streamed by the entry owner");
		h.assertValueEqual(queue(h).current(), Optional.of(entryId(h, 0)), "current");
		finish(h, pos, owner, presser);
	}

	@GameTest
	public void absentOwnerSkippedAndKept(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		QueueEntry absent = new QueueEntry(UUID.randomUUID(), UUID.randomUUID(), "Gone", "absent");
		be(h).setData(be(h).data().withQueue(SpeakerQueue.EMPTY.add(List.of(absent))));
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(1));
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		h.assertValueEqual(queue(h).current(), Optional.of(entryId(h, 1)), "skipped the absent entry");
		h.assertValueEqual(queue(h).entries().size(), 2, "absent entry kept");
		finish(h, pos, owner);
	}

	@GameTest
	public void onlyAbsentEntriesPause(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer player = online(h, 2);
		QueueEntry absent = new QueueEntry(UUID.randomUUID(), UUID.randomUUID(), "Gone", "absent");
		be(h).setData(be(h).data().withQueue(SpeakerQueue.EMPTY.add(List.of(absent))));
		SpeakerCommands.command(player, Speakers.idAt(h, pos), Command.PLAY);
		h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "nothing playable");
		h.assertTrue(session(h, pos).isEmpty(), "no session");
		h.assertValueEqual(queue(h).entries().size(), 1, "kept");
		finish(h, pos, player);
	}

	@GameTest
	public void streamResultKeepsEntryAndAdvances(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(2));
		UUID second = entryId(h, 1);
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		int first = sessionId(h, pos);
		SpeakerPlayback.of(h.getLevel().getServer()).onStreamResult(owner, first);
		h.assertValueEqual(queue(h).entries().size(), 2, "unreadable entry kept");
		h.assertValueEqual(queue(h).current(), Optional.of(second), "next");
		h.assertTrue(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "still playing");
		h.assertTrue(sessionId(h, pos) != first, "new session");
		finish(h, pos, owner);
	}

	@GameTest
	public void unreadableTracksAreEachTriedOnceThenPause(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerPlayback playback = SpeakerPlayback.of(h.getLevel().getServer());
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(3));
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		for (int i = 0; i < 3; i++) {
			h.assertTrue(playback.isPlaying(Speakers.idAt(h, pos)), "tries track " + i);
			playback.onStreamResult(owner, sessionId(h, pos));
		}
		h.assertFalse(playback.isPlaying(Speakers.idAt(h, pos)), "stops after one round");
		h.assertValueEqual(queue(h).entries().size(), 3, "queue kept");
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		h.assertTrue(playback.isPlaying(Speakers.idAt(h, pos)), "play tries again");
		finish(h, pos, owner);
	}

	@GameTest
	public void finishedCloseKeepsEntryAndAdvances(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(2));
		UUID second = entryId(h, 1);
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		int first = sessionId(h, pos);
		SpeakerPlayback.of(h.getLevel().getServer()).onStreamClose(owner, first, true);
		h.assertValueEqual(queue(h).entries().size(), 2, "played entry kept in the playlist");
		h.assertValueEqual(queue(h).current(), Optional.of(second), "next");
		h.assertTrue(sessionId(h, pos) != first, "new session");
		finish(h, pos, owner);
	}

	@GameTest
	public void lastTrackFinishedPauses(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(1));
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.REPEAT, RepeatMode.OFF.ordinal());
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		SpeakerPlayback.of(h.getLevel().getServer()).onStreamClose(owner, sessionId(h, pos), true);
		h.assertValueEqual(queue(h).entries().size(), 1, "kept");
		h.assertValueEqual(queue(h).positionMs(), 0L, "back to its start");
		h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "paused");
		finish(h, pos, owner);
	}

	@GameTest
	public void staleCloseIgnored(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(2));
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		int stale = sessionId(h, pos);
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PAUSE);
		SpeakerPlayback.of(h.getLevel().getServer()).onStreamClose(owner, stale, true);
		SpeakerPlayback.of(h.getLevel().getServer()).onStreamResult(owner, stale);
		h.assertValueEqual(queue(h).entries().size(), 2, "queue unchanged");
		h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "still paused");
		finish(h, pos, owner);
	}

	@GameTest
	public void nonOwnerResultIgnored(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		ServerPlayer other = online(h, -2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(2));
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		int id = sessionId(h, pos);
		SpeakerPlayback.of(h.getLevel().getServer()).onStreamResult(other, id);
		SpeakerPlayback.of(h.getLevel().getServer()).onStreamClose(other, id, true);
		h.assertValueEqual(queue(h).entries().size(), 2, "unchanged");
		h.assertValueEqual(sessionId(h, pos), id, "same session");
		finish(h, pos, owner, other);
	}

	@GameTest
	public void powerOffPausesAndStoresPosition(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(1));
		UUID entry = entryId(h, 0);
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		h.runAfterDelay(10, () -> {
			be(h).togglePower();
			h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "paused");
			h.assertTrue(session(h, pos).isEmpty(), "session ended");
			h.assertValueEqual(queue(h).current(), Optional.of(entry), "current kept");
			h.assertTrue(queue(h).positionMs() > 0, "position stored");
			finish(h, pos, owner);
		});
	}

	@GameTest
	public void breakWhilePlayingKeepsQueueInItem(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(2));
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		h.runAfterDelay(10, () -> {
			h.getLevel().destroyBlock(pos, true);
			List<ItemEntity> drops = h.getEntities(EntityTypes.ITEM, SPEAKER, 2);
			h.assertValueEqual(drops.size(), 1, "one drop");
			SpeakerData data = drops.getFirst().getItem().get(ModDataComponents.SPEAKER);
			h.assertTrue(data != null, "data copied");
			h.assertValueEqual(data.queue().entries().size(), 2, "queue in item");
			h.assertTrue(data.queue().positionMs() > 0, "position in item");
			leave(h, owner);
			h.succeed();
		});
	}

	@GameTest
	public void ownerOutOfReachKeepsStreaming(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(1));
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		int id = sessionId(h, pos);
		moveTo(h, owner, 100);
		h.runAfterDelay(5, () -> {
			h.assertTrue(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "still playing");
			h.assertValueEqual(sessionId(h, pos), id, "same session");
			moveTo(h, owner, 2);
			finish(h, pos, owner);
		});
	}

	@GameTest
	public void ownerLeavingSkipsToNextPlayable(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer leaver = online(h, 2);
		ServerPlayer stayer = online(h, -2);
		SpeakerCommands.add(leaver, Speakers.idAt(h, pos), newEntries(1));
		SpeakerCommands.add(stayer, Speakers.idAt(h, pos), newEntries(1));
		UUID stayerEntry = entryId(h, 1);
		SpeakerCommands.command(stayer, Speakers.idAt(h, pos), Command.PLAY);
		leave(h, leaver);
		h.assertValueEqual(queue(h).current(), Optional.of(stayerEntry), "moved on");
		h.assertValueEqual(session(h, pos).orElseThrow().owner(), stayer.getUUID(), "streamed by the stayer");
		h.assertValueEqual(queue(h).entries().size(), 2, "leaver's entry kept");
		finish(h, pos, stayer);
	}

	@GameTest
	public void rejoinDoesNotResume(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		ServerPlayer other = online(h, -2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(1));
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		leave(h, owner);
		h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "paused: only an absent entry left");
		SpeakerPlayback.of(h.getLevel().getServer()).onJoin(other);
		h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "a join never resumes");
		h.assertValueEqual(queue(h).entries().size(), 1, "kept");
		finish(h, pos, other);
	}

	@GameTest(maxTicks = 300)
	public void silentOwnerTimesOutAndEntryKept(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(1));
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		h.runAfterDelay(220, () -> {
			h.assertValueEqual(queue(h).entries().size(), 1, "silent entry kept");
			h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "paused");
			finish(h, pos, owner);
		});
	}

	@GameTest
	public void savingWhilePlayingStoresLivePosition(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(1));
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		h.runAfterDelay(10, () -> {
			// A chunk is saved before its block entities are removed: the save itself must carry the position.
			CompoundTag tag = be(h).saveWithoutMetadata(h.getLevel().registryAccess());
			SpeakerData saved = SpeakerData.CODEC.parse(NbtOps.INSTANCE, tag.get(SpeakerBlockEntity.KEY)).getOrThrow();
			h.assertTrue(saved.queue().positionMs() > 0, "live position saved");
			finish(h, pos, owner);
		});
	}

	@GameTest(maxTicks = 300)
	public void lateResumeGetsLongerStartTimeout(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(1));
		SpeakerQueue queued = queue(h);
		// One hour into a mix: the owner's client decodes and drops that hour before sending anything.
		be(h).setData(be(h).data().withQueue(queued.withCurrent(queued.entries().getFirst().entryId(), 3_600_000)));
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		h.runAfterDelay(220, () -> {
			h.assertValueEqual(queue(h).entries().size(), 1, "entry kept while the owner skips");
			h.assertTrue(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "still playing");
			finish(h, pos, owner);
		});
	}
}
