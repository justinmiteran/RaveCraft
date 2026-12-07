package com.ravecraft.mod.gametest;

import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.audio.SpeakerCommands;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import com.ravecraft.mod.world.audio.SpeakerHandle;
import com.ravecraft.mod.world.audio.SpeakerHosts;
import com.ravecraft.mod.world.audio.SpeakerPlayback;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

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
}
