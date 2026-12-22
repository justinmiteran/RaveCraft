package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.Clicks.click;

import com.ravecraft.mod.blockentity.ProcessorBlockEntity;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.dsp.Limiter;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorPreset;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.processor.ProcessorSource;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.network.ProcessorNetwork;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.audio.StreamOutputNotices;
import com.ravecraft.mod.world.audio.StreamOutputsNotice;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** The system processor block: its chain, its settings kept by its item, and the packet that changes them. */
public class ProcessorGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos PROCESSOR = new BlockPos(3, 2, 4);
	private static final BlockPos AMP = new BlockPos(5, 2, 1);
	private static final BlockPos TOP = new BlockPos(7, 2, 1);
	private static final int OUTPUT_1 = 0;
	private static final int OUTPUT_2 = 1;
	/** Socket of output 1: inputs A and B take sockets 0 and 1. */
	private static final int OUTPUT_1_SOCKET = 2;
	private static final int SETTLE = 2;
	private static final int FAR = 20;
	private static final int TOPS_LOW_CUT = 100;
	/** Every field away from its default, to cover the codecs. */
	private static final ProcessorOutput CHANGED = new ProcessorOutput(ProcessorSource.BOTH, 120, 8000, -6, true,
			new Limiter(true, -12, 300));

	/** A powered player feeding input A ({@code both}: and B) of the processor, its output 1 on an amp, a top behind. */
	private static UUID chain(GameTestHelper h, boolean both) {
		UUID id = StreamOutputsGameTest.poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, AmpBlocks.SYSTEM_PROCESSOR, PROCESSOR);
		LinkedSpeakerGameTest.place(h, AmpBlocks.COMPACT, AMP);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, TOP);
		CableNetworkGameTest.link(h, PLAYER, 0, PROCESSOR, 0, Segment.NO_COLOR);
		if (both) {
			CableNetworkGameTest.link(h, PLAYER, 1, PROCESSOR, 1, Segment.NO_COLOR);
		}
		CableNetworkGameTest.link(h, PROCESSOR, OUTPUT_1_SOCKET, AMP, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, AMP, 2, TOP, 0, Segment.NO_COLOR);
		return id;
	}

	private static List<StreamOutputsNotice.Output> outputs(GameTestHelper h, UUID id) {
		return StreamOutputNotices.of(h.getLevel().getServer())
				.noticeOf(StreamOutputsGameTest.session(h, id)).orElseThrow().outputs();
	}

	private static ProcessorBlockEntity processor(GameTestHelper h) {
		return h.getBlockEntity(PROCESSOR, ProcessorBlockEntity.class);
	}

	private static void set(GameTestHelper h, int output, ProcessorOutput value) {
		processor(h).apply(processor(h).settings().with(output, value));
	}

	@GameTest(maxTicks = 40)
	public void chainPlaysThroughProcessor(GameTestHelper h) {
		UUID id = chain(h, false);
		set(h, OUTPUT_1, ProcessorSettings.DEFAULT.output(OUTPUT_1).with(ProcessorPreset.TOPS));
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.runAfterDelay(SETTLE, () -> {
			List<StreamOutputsNotice.Output> outputs = outputs(h, id);
			h.assertValueEqual(outputs.stream().map(StreamOutputsNotice.Output::pos).toList(),
					List.of(h.absolutePos(TOP)), "the top sounds");
			h.assertValueEqual(outputs.getFirst().band().lowCutHz(), TOPS_LOW_CUT, "cut below 100 Hz");
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}

	@GameTest(maxTicks = 40)
	public void anOutputOfBothInputsPlaysBothChannels(GameTestHelper h) {
		UUID id = chain(h, true);
		set(h, OUTPUT_1, ProcessorSettings.DEFAULT.output(OUTPUT_1).withSource(ProcessorSource.BOTH));
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.runAfterDelay(SETTLE, () -> {
			List<StreamOutputsNotice.Output> outputs = outputs(h, id);
			h.assertValueEqual(outputs.size(), 1, "the top sounds");
			h.assertValueEqual(outputs.getFirst().channel(), OutputChannel.BOTH, "both channels");
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}

	@GameTest
	public void settingsSurviveTheItem(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, AmpBlocks.SYSTEM_PROCESSOR, PROCESSOR);
		set(h, OUTPUT_2, CHANGED);
		ProcessorSettings expected = ProcessorSettings.DEFAULT.with(OUTPUT_2, CHANGED);
		h.getLevel().destroyBlock(h.absolutePos(PROCESSOR), true);
		List<ItemEntity> drops = h.getEntities(EntityTypes.ITEM, PROCESSOR, 2);
		h.assertValueEqual(drops.size(), 1, "one drop");
		ItemStack dropped = drops.getFirst().getItem().copy();
		drops.getFirst().discard();
		h.assertValueEqual(dropped.get(ModDataComponents.PROCESSOR_SETTINGS), expected, "the drop keeps the settings");
		ServerPlayer player = Clicks.player(h);
		click(h, player, PROCESSOR.below(), dropped, false);
		h.assertValueEqual(processor(h).settings(), expected, "placed back with its settings");
		h.assertTrue(processor(h).settings().output(OUTPUT_2).muted(), "output 2 still muted");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void blockWithoutSettingsLoadsDefaults(GameTestHelper h) {
		h.setBlock(PROCESSOR.below(), Blocks.STONE);
		ServerPlayer player = Clicks.player(h);
		click(h, player, PROCESSOR.below(), new ItemStack(AmpBlocks.SYSTEM_PROCESSOR), false);
		h.assertValueEqual(processor(h).settings(), ProcessorSettings.DEFAULT, "a bare item places a fresh processor");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void outOfReachPacketIsRefused(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, AmpBlocks.SYSTEM_PROCESSOR, PROCESSOR);
		ServerPlayer player = Clicks.player(h);
		BlockPos at = h.absolutePos(PROCESSOR);
		player.setPos(at.getX() + FAR, at.getY(), at.getZ());
		ProcessorNetwork.receive(player, at, OUTPUT_2, CHANGED);
		h.assertValueEqual(processor(h).settings(), ProcessorSettings.DEFAULT, "too far: unchanged");
		player.setPos(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
		ProcessorNetwork.receive(player, at, OUTPUT_2, CHANGED);
		h.assertValueEqual(processor(h).settings().output(OUTPUT_2), CHANGED, "within reach: applied");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void badOutputIndexIsRefused(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, AmpBlocks.SYSTEM_PROCESSOR, PROCESSOR);
		ServerPlayer player = Clicks.player(h);
		BlockPos at = h.absolutePos(PROCESSOR);
		player.setPos(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
		ProcessorNetwork.receive(player, at, 7, CHANGED);
		ProcessorNetwork.receive(player, at, -1, CHANGED);
		h.assertValueEqual(processor(h).settings(), ProcessorSettings.DEFAULT, "no such output: unchanged");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}
}
