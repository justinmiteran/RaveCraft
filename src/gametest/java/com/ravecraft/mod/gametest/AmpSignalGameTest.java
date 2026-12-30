package com.ravecraft.mod.gametest;

import com.ravecraft.mod.block.AmpLed;
import com.ravecraft.mod.block.AmplifierBlock;
import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.speaker.HomeSpeakerWood;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.audio.SpeakerCommands;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import com.ravecraft.mod.world.cable.PlayerBlock;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;

/** What lights up along a player, an amp and a speaker: only the speakers that sound, and the amp channels that carry a playing signal. */
public class AmpSignalGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos AMP = new BlockPos(4, 2, 1);
	private static final BlockPos SPEAKER = new BlockPos(7, 2, 1);
	private static final int SETTLE = 2;

	/** A powered player, the amp's input A on its output 0, and {@code speaker} on the amp's output A. */
	private static UUID chain(GameTestHelper h, Block speaker) {
		UUID id = StreamOutputsGameTest.poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, AmpBlocks.COMPACT, AMP);
		CableNetworkGameTest.link(h, PLAYER, 0, AMP, 0, Segment.NO_COLOR);
		if (speaker != null) {
			LinkedSpeakerGameTest.place(h, speaker, SPEAKER);
			CableNetworkGameTest.link(h, AMP, 2, SPEAKER, 0, Segment.NO_COLOR);
		}
		return id;
	}

	private static boolean lit(GameTestHelper h) {
		return h.getBlockState(SPEAKER).getValue(LinkedSpeakerBlock.LIT);
	}

	private static boolean signalA(GameTestHelper h) {
		return h.getBlockState(AMP).getValue(AmplifierBlock.LED_A) == AmpLed.SIGNAL;
	}

	private static Block bookshelf() {
		return HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK);
	}

	@GameTest(maxTicks = 40)
	public void aTopOnThePlayerStaysDark(GameTestHelper h) {
		UUID id = StreamOutputsGameTest.poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, SPEAKER);
		CableNetworkGameTest.link(h, PLAYER, 0, SPEAKER, 0, Segment.NO_COLOR);
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.runAfterDelay(SETTLE, () -> {
			h.assertFalse(lit(h), "a passive top needs an amp");
			h.assertValueEqual(StreamOutputsGameTest.outputs(h, StreamOutputsGameTest.session(h, id)), List.of(),
					"no output for it");
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}

	@GameTest(maxTicks = 40)
	public void aTopBehindAnAmpSounds(GameTestHelper h) {
		UUID id = chain(h, ModBlocks.RUBBER_TOP);
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.runAfterDelay(SETTLE, () -> {
			h.assertTrue(lit(h), "lit behind the amp");
			h.assertValueEqual(StreamOutputsGameTest.outputs(h, StreamOutputsGameTest.session(h, id)),
					List.of(h.absolutePos(SPEAKER)), "its output");
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}

	@GameTest(maxTicks = 20)
	public void aHomeSpeakerOnAnAmpStaysDark(GameTestHelper h) {
		chain(h, bookshelf());
		h.runAfterDelay(SETTLE, () -> {
			h.assertFalse(lit(h), "an active speaker on an amp output stays silent");
			h.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void switchingTheAmpOffSilencesIt(GameTestHelper h) {
		UUID id = chain(h, ModBlocks.RUBBER_TOP);
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.runAfterDelay(SETTLE, () -> h.getBlockEntity(AMP, AmplifierBlockEntity.class)
				.apply(AmpSettings.DEFAULT.withOn(false)));
		h.runAfterDelay(2 * SETTLE, () -> {
			h.assertFalse(lit(h), "dark once the amp is off");
			h.assertValueEqual(StreamOutputsGameTest.outputs(h, StreamOutputsGameTest.session(h, id)), List.of(),
					"outputs sent again without it");
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}

	@GameTest(maxTicks = 40)
	public void theSignalLightFollowsThePlayback(GameTestHelper h) {
		UUID id = chain(h, null);
		ServerPlayer owner = Clicks.player(h);
		h.runAfterDelay(SETTLE, () -> {
			h.assertFalse(signalA(h), "no signal while stopped");
			h.assertBlockProperty(PLAYER, PlayerBlock.PLAYING, false);
			CarriedSpeakerGameTest.play(h, owner, id);
		});
		h.runAfterDelay(2 * SETTLE, () -> {
			h.assertTrue(signalA(h), "a signal while it plays");
			h.assertBlockProperty(PLAYER, PlayerBlock.PLAYING, true);
			SpeakerCommands.command(owner, id, Command.PAUSE);
		});
		h.runAfterDelay(3 * SETTLE, () -> {
			h.assertFalse(signalA(h), "no signal once paused");
			h.assertBlockProperty(PLAYER, PlayerBlock.PLAYING, false);
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}

	/**
	 * The lights show what leaves each channel: in parallel, input A lights both, and a gain turned all the way down
	 * darkens its own channel only.
	 *
	 * @param h the test
	 */
	@GameTest(maxTicks = 40)
	public void aChannelTurnedOffGoesDark(GameTestHelper h) {
		UUID id = chain(h, null);
		AmpSettings parallel = AmpSettings.DEFAULT.withMode(AmpMode.PARALLEL);
		h.getBlockEntity(AMP, AmplifierBlockEntity.class).apply(parallel);
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.runAfterDelay(SETTLE, () -> {
			h.assertBlockProperty(AMP, AmplifierBlock.LED_A, AmpLed.SIGNAL);
			h.assertBlockProperty(AMP, AmplifierBlock.LED_B, AmpLed.SIGNAL);
			h.getBlockEntity(AMP, AmplifierBlockEntity.class).apply(parallel.withGainA(AmpSettings.GAIN_OFF));
		});
		h.runAfterDelay(2 * SETTLE, () -> {
			h.assertBlockProperty(AMP, AmplifierBlock.LED_A, AmpLed.OFF);
			h.assertBlockProperty(AMP, AmplifierBlock.LED_B, AmpLed.SIGNAL);
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}
}
