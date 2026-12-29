package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.CableNetworkGameTest.link;

import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.blockentity.ProcessorBlockEntity;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.processor.ProcessorSource;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.RaveBlocks;
import com.ravecraft.mod.world.audio.SpeakerHandle;
import com.ravecraft.mod.world.audio.SpeakerHosts;
import com.ravecraft.mod.world.audio.SpeakerOutput;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** The sound of a whole rave wall, two blocks wide, behind a processor and one festival amplifier. */
public class RaveSoundGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos PROCESSOR = new BlockPos(3, 2, 1);
	private static final BlockPos AMP = new BlockPos(5, 2, 1);
	/** The main half of the low sub, facing north; every filler is west of its main half. */
	private static final BlockPos SUB = new BlockPos(4, 2, 5);
	private static final BlockPos HIGH_SUB = SUB.above();
	private static final BlockPos MID = SUB.above(2);
	private static final BlockPos NEXT_MID = MID.west();
	private static final BlockPos HIGH = SUB.above(3);
	private static final int FIRST_PROCESSOR_OUTPUT = 2;
	/** What outputs A to D are asked for: a sub, a sub, two mids and a high. */
	private static final double[] WATTS = {2500, 2500, 1200, 300};
	private static final int SETTLE = 2;

	/** Subs on A-B in parallel, mids chained on C, high on D, each band on a processor output of both inputs. */
	private static UUID cabledWall(GameTestHelper h) {
		RaveWallGameTest.floor(h);
		final UUID id = StreamOutputsGameTest.poweredPlayer(h);
		h.setBlock(PROCESSOR, AmpBlocks.SYSTEM_PROCESSOR);
		h.setBlock(AMP, AmpBlocks.FESTIVAL);
		RaveWallGameTest.place(h, RaveBlocks.SUB, SUB, Direction.NORTH);
		RaveWallGameTest.place(h, RaveBlocks.SUB, HIGH_SUB, Direction.NORTH);
		h.setBlock(MID, RaveBlocks.MID);
		h.setBlock(NEXT_MID, RaveBlocks.MID);
		RaveWallGameTest.place(h, RaveBlocks.HIGH, HIGH, Direction.NORTH);
		h.getBlockEntity(AMP, AmplifierBlockEntity.class).apply(AmpSettings.DEFAULT.withMode(0, AmpMode.PARALLEL));
		link(h, PLAYER, 0, PROCESSOR, 0, Segment.NO_COLOR);
		link(h, PLAYER, 1, PROCESSOR, 1, Segment.NO_COLOR);
		ProcessorBlockEntity processor = h.getBlockEntity(PROCESSOR, ProcessorBlockEntity.class);
		int[] ampInputs = {0, 2, 3};
		for (int band = 0; band < ampInputs.length; band++) {
			processor.apply(processor.settings().with(band,
					ProcessorSettings.DEFAULT.output(band).withSource(ProcessorSource.BOTH)));
			link(h, PROCESSOR, FIRST_PROCESSOR_OUTPUT + band, AMP, ampInputs[band], Segment.NO_COLOR);
		}
		List<BlockPos> first = List.of(SUB, HIGH_SUB, MID, HIGH);
		for (int channel = 0; channel < WATTS.length; channel++) {
			link(h, AMP, LineArrayCableGameTest.FIRST_AMP_OUTPUT + channel, first.get(channel), 0, Segment.NO_COLOR);
		}
		link(h, MID, 1, NEXT_MID, 0, Segment.NO_COLOR);
		return id;
	}

	private static void assertGroups(GameTestHelper h, SpeakerHandle handle) {
		List<SpeakerOutput> outputs = handle.outputs();
		for (int i = 0; i < outputs.size(); i++) {
			SpeakerOutput output = outputs.get(i);
			h.assertValueEqual(handle.groupSizes().get(i), output.kind() == SpeakerKind.RAVE_HIGH ? 1 : 2,
					"group size of " + output.kind());
			if (output.block().equals(Optional.of(h.absolutePos(SUB)))) {
				h.assertValueEqual(output.position(), Vec3.atCenterOf(h.absolutePos(SUB)).subtract(0.5, 0, 0),
						"the sub sounds from between its halves");
			}
		}
	}

	@GameTest(maxTicks = 40)
	public void aWallPlays(GameTestHelper h) {
		UUID id = cabledWall(h);
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.runAfterDelay(SETTLE, () -> {
			List<BlockPos> told = StreamOutputsGameTest.outputs(h, StreamOutputsGameTest.session(h, id));
			h.assertValueEqual(told.size(), 5, "outputs told");
			h.assertValueEqual(Set.copyOf(told), Set.copyOf(List.of(h.absolutePos(SUB), h.absolutePos(HIGH_SUB),
					h.absolutePos(MID), h.absolutePos(NEXT_MID), h.absolutePos(HIGH))), "every speaker told, by its main half");
			assertGroups(h, SpeakerHosts.of(h.getLevel().getServer()).handle(id).orElseThrow());
			for (int channel = 0; channel < WATTS.length; channel++) {
				ChannelLoad load = h.getBlockEntity(AMP, AmplifierBlockEntity.class).load(channel);
				h.assertTrue(Math.abs(load.demandWatts() - WATTS[channel]) < 1 && load.ratio() <= 1,
						"channel " + channel + ": " + load);
			}
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}
}
