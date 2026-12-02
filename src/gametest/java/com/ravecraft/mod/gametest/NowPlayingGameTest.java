package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.SharedQueueGameTest.finish;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.newEntries;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.online;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.poweredSpeaker;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.sessionId;

import com.ravecraft.mod.world.audio.NowPlayingNotice;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import com.ravecraft.mod.world.audio.NowPlaying;
import com.ravecraft.mod.world.audio.SpeakerCommands;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

public class NowPlayingGameTest {
	@GameTest
	public void noticeOpenedOnPlay(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer player = online(h, 2);
		SpeakerCommands.add(player, Speakers.idAt(h, pos), newEntries(1));
		SpeakerCommands.command(player, Speakers.idAt(h, pos), Command.PLAY);
		NowPlayingNotice notice = NowPlaying.of(h.getLevel().getServer()).noticeOf(sessionId(h, pos)).orElseThrow();
		h.assertValueEqual(notice.title(), "track 0", "title");
		h.assertValueEqual(notice.ownerName(), player.getName().getString(), "owner name");
		h.assertValueEqual(notice.speakerId(), Speakers.idAt(h, pos), "speaker");
		finish(h, pos, player);
	}

	@GameTest
	public void noticeDroppedWhenSessionEnds(GameTestHelper h) {
		BlockPos pos = poweredSpeaker(h);
		ServerPlayer player = online(h, 2);
		SpeakerCommands.add(player, Speakers.idAt(h, pos), newEntries(1));
		SpeakerCommands.command(player, Speakers.idAt(h, pos), Command.PLAY);
		int id = sessionId(h, pos);
		SpeakerCommands.command(player, Speakers.idAt(h, pos), Command.CLEAR);
		h.assertTrue(NowPlaying.of(h.getLevel().getServer()).noticeOf(id).isEmpty(), "notice dropped");
		finish(h, pos, player);
	}
}
