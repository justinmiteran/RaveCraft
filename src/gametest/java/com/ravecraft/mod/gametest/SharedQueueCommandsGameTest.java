package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.SharedQueueGameTest.SPEAKER;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.entryId;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.finish;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.leave;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.newEntries;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.online;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.poweredSpeaker;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.queue;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.session;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.sessionId;

import com.ravecraft.mod.core.queue.QueueEntry;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import com.ravecraft.mod.network.SpeakerNetwork;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.audio.SpeakerCommands;
import com.ravecraft.mod.world.audio.SpeakerPlayback;
import com.ravecraft.mod.world.audio.StreamSessions;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** The queue commands: remove, next, clear and move, their reach and their rate limit. */
public class SharedQueueCommandsGameTest {
	@GameTest
	public void removeCurrentStopsOwnerAndAdvances(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(2));
		UUID first = entryId(h, 0);
		UUID second = entryId(h, 1);
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		int id = sessionId(h, pos);
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.REMOVE, first);
		h.assertTrue(StreamSessions.of(h.getLevel().getServer()).table().byId(id).isEmpty(), "old session ended");
		h.assertValueEqual(queue(h).current(), Optional.of(second), "next");
		h.assertTrue(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "playing");
		finish(h, pos, owner);
	}

	@GameTest
	public void nextSkipsCurrent(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(3));
		UUID second = entryId(h, 1);
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.NEXT);
		h.assertValueEqual(queue(h).entries().size(), 3, "skipped entry kept");
		h.assertValueEqual(queue(h).current(), Optional.of(second), "next");
		h.assertTrue(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "playing");
		finish(h, pos, owner);
	}

	@GameTest
	public void clearEmptiesAndStops(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(2));
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.CLEAR);
		h.assertTrue(queue(h).entries().isEmpty(), "empty");
		h.assertTrue(session(h, pos).isEmpty(), "no session");
		h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "stopped");
		finish(h, pos, owner);
	}

	@GameTest
	public void commandOutOfReachIgnored(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer owner = online(h, 2);
		ServerPlayer far = online(h, 20);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(1));
		SpeakerCommands.command(far, Speakers.idAt(h, pos), Command.PLAY);
		h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "ignored");
		SpeakerCommands.command(far, Speakers.idAt(h, pos), Command.CLEAR);
		h.assertValueEqual(queue(h).entries().size(), 1, "ignored");
		finish(h, pos, owner, far);
	}

	@GameTest
	public void commandOnUnpoweredSpeakerDoesNotPlay(GameTestHelper h) {
		h.setBlock(SPEAKER, ModBlocks.PORTABLE_SPEAKER);
		BlockPos pos = h.absolutePos(SPEAKER);
		ServerPlayer owner = online(h, 2);
		SpeakerCommands.add(owner, Speakers.idAt(h, pos), newEntries(1));
		SpeakerCommands.command(owner, Speakers.idAt(h, pos), Command.PLAY);
		h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, pos)), "unpowered");
		h.assertValueEqual(queue(h).entries().size(), 1, "queued anyway");
		finish(h, pos, owner);
	}

	@GameTest
	public void commandsAreRateLimited(GameTestHelper h) {
		ServerPlayer player = online(h, 2);
		for (int i = 0; i < SpeakerNetwork.COMMANDS_PER_SECOND; i++) {
			h.assertTrue(SpeakerNetwork.allowCommand(player), "command " + i + " allowed");
		}
		h.assertFalse(SpeakerNetwork.allowCommand(player), "burst over the limit dropped");
		leave(h, player);
		h.succeed();
	}

	private static List<String> order(GameTestHelper h) {
		return queue(h).displayOrder().stream().map(QueueEntry::title).toList();
	}

	@GameTest
	public void moveReordersQueue(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer player = online(h, 2);
		SpeakerCommands.add(player, Speakers.idAt(h, pos), newEntries(3));
		SpeakerCommands.command(player, Speakers.idAt(h, pos), Command.PLAY);
		SpeakerCommands.command(player, Speakers.idAt(h, pos), Command.MOVE, entryId(h, 2), 0);
		h.assertValueEqual(order(h), List.of("track 0", "track 2", "track 1"), "moved to the head of what is next");
		finish(h, pos, player);
	}

	@GameTest
	public void moveUnknownOrHugeIndexIsHarmless(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer player = online(h, 2);
		SpeakerCommands.add(player, Speakers.idAt(h, pos), newEntries(4));
		SpeakerCommands.command(player, Speakers.idAt(h, pos), Command.PLAY);
		SpeakerCommands.command(player, Speakers.idAt(h, pos), Command.MOVE, UUID.randomUUID(), 0);
		h.assertValueEqual(order(h), List.of("track 0", "track 1", "track 2", "track 3"), "unknown id ignored");
		UUID second = entryId(h, 1);
		SpeakerCommands.command(player, Speakers.idAt(h, pos), Command.MOVE, second, Long.MAX_VALUE);
		h.assertValueEqual(order(h), List.of("track 0", "track 2", "track 3", "track 1"), "huge index puts it last");
		SpeakerCommands.command(player, Speakers.idAt(h, pos), Command.MOVE, second, -3);
		h.assertValueEqual(order(h), List.of("track 0", "track 1", "track 2", "track 3"), "negative index puts it first");
		finish(h, pos, player);
	}

	@GameTest
	public void moveOutOfReachIgnored(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer near = online(h, 2);
		ServerPlayer far = online(h, 20);
		SpeakerCommands.add(near, Speakers.idAt(h, pos), newEntries(3));
		SpeakerCommands.command(far, Speakers.idAt(h, pos), Command.MOVE, entryId(h, 2), 0);
		h.assertValueEqual(order(h), List.of("track 0", "track 1", "track 2"), "ignored out of reach");
		finish(h, pos, near, far);
	}
}
