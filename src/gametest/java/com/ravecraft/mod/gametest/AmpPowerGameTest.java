package com.ravecraft.mod.gametest;

import com.ravecraft.mod.block.AmpLed;
import com.ravecraft.mod.block.AmplifierBlock;
import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.config.AcousticConfig;
import com.ravecraft.mod.core.acoustics.DeviceProfile;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.amp.LoadState;
import com.ravecraft.mod.core.amp.PowerLoad;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.signal.Mute;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.ServerParts;
import com.ravecraft.mod.world.audio.StreamOutputNotices;
import com.ravecraft.mod.world.audio.StreamOutputsNotice;
import com.ravecraft.mod.world.cable.AmpTripService;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.CableNetwork;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/** A compact amp (400 W a channel) driving rubber tops (150 W each) on its output A: it clips, then trips. */
public class AmpPowerGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos AMP = new BlockPos(4, 2, 1);
	private static final List<BlockPos> TOPS = List.of(new BlockPos(1, 2, 4), new BlockPos(2, 2, 4),
			new BlockPos(3, 2, 4), new BlockPos(4, 2, 4), new BlockPos(5, 2, 4));
	private static final int SETTLE = 2;
	private static final int TRIPPED = SETTLE + (int) PowerLoad.TRIP_TICKS + SETTLE;

	/** A playing player, the amp, and {@code tops} rubber tops chained on its output A. */
	private static ServerPlayer chain(GameTestHelper h, int tops) {
		return chain(h, ModBlocks.RUBBER_TOP, tops);
	}

	/** A playing player, the amp, and {@code tops} speakers {@code block} chained on its output A. */
	private static ServerPlayer chain(GameTestHelper h, Block block, int tops) {
		UUID id = StreamOutputsGameTest.poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, AmpBlocks.COMPACT, AMP);
		CableNetworkGameTest.link(h, PLAYER, 0, AMP, 0, Segment.NO_COLOR);
		BlockPos from = AMP;
		int socket = 2;
		for (BlockPos top : TOPS.subList(0, tops)) {
			LinkedSpeakerGameTest.place(h, block, top);
			CableNetworkGameTest.link(h, from, socket, top, 0, Segment.NO_COLOR);
			from = top;
			socket = 1;
		}
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		return owner;
	}

	private static AmplifierBlockEntity amp(GameTestHelper h) {
		return h.getBlockEntity(AMP, AmplifierBlockEntity.class);
	}

	private static AmpLed ledA(GameTestHelper h) {
		return h.getBlockState(AMP).getValue(AmplifierBlock.LED_A);
	}

	private static Mute mute(GameTestHelper h, BlockPos top) {
		CableNetwork network = CableNetwork.get(h.getLevel());
		return new Signals(network.graph()).flow(CableDevice.pos(h.absolutePos(PLAYER)))
				.mute(CableDevice.pos(h.absolutePos(top)));
	}

	private static void finish(GameTestHelper h, ServerPlayer owner) {
		SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
	}

	@GameTest(maxTicks = 40)
	public void threeTopsClip(GameTestHelper h) {
		ServerPlayer owner = chain(h, 3);
		h.runAfterDelay(SETTLE, () -> {
			h.assertValueEqual(amp(h).load(0).state(), LoadState.CLIPPING, "450 W on 400 W");
			h.assertValueEqual(ledA(h), AmpLed.CLIP, "LED A");
			finish(h, owner);
		});
	}

	@GameTest(maxTicks = 40)
	public void clippingTopsAreToldTheirDrive(GameTestHelper h) {
		ServerPlayer owner = chain(h, 3);
		UUID id = h.getBlockEntity(PLAYER, SpeakerBlockEntity.class).data().id();
		h.runAfterDelay(SETTLE, () -> {
			int session = StreamOutputsGameTest.session(h, id);
			List<StreamOutputsNotice.Output> told = StreamOutputNotices.of(h.getLevel().getServer()).noticeOf(session)
					.orElseThrow().outputs();
			h.assertValueEqual(told.size(), 3, "three tops told");
			for (StreamOutputsNotice.Output output : told) {
				h.assertTrue(Math.abs(output.drive() - 450.0 / 400.0) < 1e-6, "drive 450/400, was " + output.drive());
			}
			finish(h, owner);
		});
	}

	@GameTest(maxTicks = 120)
	public void fiveTopsTrip(GameTestHelper h) {
		ServerPlayer owner = chain(h, 5);
		h.runAfterDelay(TRIPPED, () -> {
			h.assertTrue(amp(h).trips().channel(0), "channel A tripped");
			for (BlockPos top : TOPS) {
				h.assertValueEqual(mute(h, top), Mute.PROTECTED, "top " + top);
			}
			h.assertValueEqual(ledA(h), AmpLed.PROTECT, "LED A");
			finish(h, owner);
		});
	}

	@GameTest(maxTicks = 120)
	public void offOnClears(GameTestHelper h) {
		ServerPlayer owner = chain(h, 5);
		h.runAfterDelay(TRIPPED, () -> {
			h.assertTrue(amp(h).trips().channel(0), "tripped first");
			// breaking the 2nd and 3rd tops leaves only the first one on the amp: 150 W
			h.setBlock(TOPS.get(1), Blocks.AIR);
			h.setBlock(TOPS.get(2), Blocks.AIR);
			amp(h).apply(AmpSettings.DEFAULT.withOn(false));
			amp(h).apply(AmpSettings.DEFAULT);
			h.assertFalse(amp(h).trips().channel(0), "cleared by off then on");
		});
		h.runAfterDelay(TRIPPED + SETTLE, () -> {
			h.assertValueEqual(amp(h).load(0).state(), LoadState.NORMAL, "150 W on 400 W");
			h.assertValueEqual(mute(h, TOPS.get(0)), Mute.NONE, "the first top sounds again");
			finish(h, owner);
		});
	}

	@GameTest(maxTicks = 120)
	public void tripSurvivesReload(GameTestHelper h) {
		ServerPlayer owner = chain(h, 5);
		h.runAfterDelay(TRIPPED, () -> {
			AmplifierBlockEntity amp = amp(h);
			CompoundTag tag = amp.saveWithFullMetadata(h.getLevel().registryAccess());
			AmplifierBlockEntity copy = new AmplifierBlockEntity(h.absolutePos(AMP), amp.getBlockState());
			copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), tag));
			h.assertTrue(copy.trips().channel(0), "trips saved");
			// the saved graph rebuilds amplifiers untripped; the block entity puts its trips back as its chunk loads
			CableNetwork network = CableNetwork.get(h.getLevel());
			network.devices().updated(h.absolutePos(AMP), Device.amplifier(AmpModel.COMPACT, Facing4.NORTH,
					AmpSettings.DEFAULT));
			network.chunks().chunkLoaded(ChunkPos.containing(h.absolutePos(AMP)));
		});
		h.runAfterDelay(TRIPPED + SETTLE, () -> {
			h.assertValueEqual(mute(h, TOPS.get(0)), Mute.PROTECTED, "still protected after a reload");
			finish(h, owner);
		});
	}

	/**
	 * Pick-block copies the block entity's data into the item minus its components: a tripped amp must not hand
	 * its trips to the item, or the placed copy would start in protection.
	 *
	 * @param h the test
	 */
	@GameTest(maxTicks = 120)
	public void tripsAreNotCarriedInItems(GameTestHelper h) {
		ServerPlayer owner = chain(h, 5);
		h.runAfterDelay(TRIPPED, () -> {
			AmplifierBlockEntity amp = amp(h);
			h.assertTrue(amp.trips().channel(0), "tripped first");
			TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING,
					h.getLevel().registryAccess());
			amp.saveCustomOnly(output);
			amp.removeComponentsFromTag(output);
			AmplifierBlockEntity copy = new AmplifierBlockEntity(h.absolutePos(AMP), amp.getBlockState());
			copy.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(),
					output.buildResult()));
			h.assertFalse(copy.trips().channel(0), "the item's copy starts untripped");
			finish(h, owner);
		});
	}

	@GameTest(maxTicks = 120)
	public void brokenAmpStopsTheCountdown(GameTestHelper h) {
		ServerPlayer owner = chain(h, 5);
		AmpTripService trips = AmpTripService.of(h.getLevel().getServer());
		h.runAfterDelay(SETTLE, () -> h.assertTrue(trips.watches(h.getLevel(), h.absolutePos(AMP)), "counting"));
		h.runAfterDelay(20, () -> h.setBlock(AMP, Blocks.AIR));
		h.runAfterDelay(80, () -> {
			h.assertFalse(trips.watches(h.getLevel(), h.absolutePos(AMP)), "no countdown left for a broken amp");
			finish(h, owner);
		});
	}

	/**
	 * Molded tops (100 W, used by no other amp test): three are 300 W, then 600 W once the server doubles them.
	 *
	 * @param h the test
	 */
	@GameTest(maxTicks = 40)
	public void acousticSettingsRecomputeTheLoads(GameTestHelper h) {
		ServerPlayer owner = chain(h, ModBlocks.MOLDED_TOP, 3);
		AcousticConfig config = ServerParts.of(h.getLevel().getServer()).acoustics();
		AcousticSettings defaults = config.get();
		h.runAfterDelay(SETTLE, () -> {
			h.assertValueEqual(amp(h).load(0).state(), LoadState.NORMAL, "300 W on 400 W");
			DeviceProfile molded = defaults.profile(SpeakerKind.MOLDED_TOP);
			config.set(withProfile(defaults, new DeviceProfile(2 * molded.powerWatts(), molded.sensitivityDb(),
					molded.bassCutDb(), molded.bassCutHz(), molded.lowCutHz(), molded.highCutHz())));
		});
		h.runAfterDelay(2 * SETTLE, () -> {
			ChannelLoad load = amp(h).load(0);
			config.set(defaults);
			h.assertValueEqual(load.state(), LoadState.CLIPPING, "600 W on 400 W");
			finish(h, owner);
		});
	}

	private static AcousticSettings withProfile(AcousticSettings s, DeviceProfile molded) {
		return new AcousticSettings(s.rolloff(), s.fadeFraction(), s.audibilityThresholdDb(), s.maxRange(),
				s.referenceLevelDb(), s.profiles().with(SpeakerKind.MOLDED_TOP, molded), s.occlusion(), s.reverb(),
				s.cables(), s.amps());
	}
}
