package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.Clicks.click;

import com.ravecraft.mod.block.AmpLed;
import com.ravecraft.mod.block.AmpRear;
import com.ravecraft.mod.block.AmplifierBlock;
import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.config.AcousticConfig;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpPowers;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.PowerLoad;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.signal.Mute;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.ServerParts;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.CableNetwork;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** The festival amplifier: four channels in two pairs, each pair with its own mode, LEDs and protection. */
public class FestivalAmpGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos AMP = new BlockPos(4, 2, 1);
	private static final BlockPos TOP_A = new BlockPos(1, 2, 6);
	private static final BlockPos TOP_B = new BlockPos(2, 2, 6);
	private static final List<BlockPos> TOPS_C = List.of(new BlockPos(1, 2, 4), new BlockPos(2, 2, 4),
			new BlockPos(3, 2, 4), new BlockPos(4, 2, 4), new BlockPos(5, 2, 4));
	private static final int IN_A = 0;
	private static final int IN_C = 2;
	private static final int OUT_A = 4;
	private static final int OUT_B = 5;
	private static final int OUT_C = 6;
	/** Watts of a channel in the trip test: a bridged pair gives 400 W, five rubber tops ask 750 W. */
	private static final double LOW_WATTS = 200;
	private static final int SETTLE = 2;
	private static final int TRIPPED = SETTLE + (int) PowerLoad.TRIP_TICKS + SETTLE;

	private static AmplifierBlockEntity amp(GameTestHelper h) {
		return h.getBlockEntity(AMP, AmplifierBlockEntity.class);
	}

	private static AmpLed led(GameTestHelper h, int channel) {
		return AmplifierBlock.led(h.getBlockState(AMP), channel);
	}

	private static Mute mute(GameTestHelper h, BlockPos top) {
		CableNetwork network = CableNetwork.get(h.getLevel());
		return new Signals(network.graph()).flow(CableDevice.pos(h.absolutePos(PLAYER)))
				.mute(CableDevice.pos(h.absolutePos(top)));
	}

	private static void top(GameTestHelper h, BlockPos from, int socket, BlockPos top) {
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, top);
		CableNetworkGameTest.link(h, from, socket, top, 0, Segment.NO_COLOR);
	}

	@GameTest
	public void festivalAmpKeepsSettingsInItsItem(GameTestHelper h) {
		AmpSettings set = new AmpSettings(true, List.of(AmpMode.PARALLEL, AmpMode.BRIDGED), List.of(-6, -12, 3, -3));
		LinkedSpeakerGameTest.place(h, AmpBlocks.FESTIVAL, AMP);
		amp(h).apply(set);
		h.assertValueEqual(h.getBlockState(AMP).getValue(AmplifierBlock.MODE_CD), AmpRear.BRIDGED, "rear C-D");
		h.getLevel().destroyBlock(h.absolutePos(AMP), true);
		List<ItemEntity> drops = h.getEntities(EntityTypes.ITEM, AMP, 2);
		h.assertValueEqual(drops.size(), 1, "one drop");
		ItemStack dropped = drops.getFirst().getItem().copy();
		drops.getFirst().discard();
		h.assertValueEqual(dropped.get(ModDataComponents.AMP_SETTINGS), set, "the drop keeps both pairs");
		ServerPlayer player = Clicks.player(h);
		click(h, player, AMP.below(), dropped, false);
		h.assertValueEqual(amp(h).model(), AmpModel.FESTIVAL, "a festival amp again");
		h.assertValueEqual(amp(h).settings(), set, "placed back with its settings");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	/**
	 * The must-fix of the N-channel screen: a signal on input C lights LED C, which the screen reads.
	 *
	 * @param h the test
	 */
	@GameTest(maxTicks = 40)
	public void inputCLightsLedC(GameTestHelper h) {
		UUID id = StreamOutputsGameTest.poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, AmpBlocks.FESTIVAL, AMP);
		CableNetworkGameTest.link(h, PLAYER, 0, AMP, IN_C, Segment.NO_COLOR);
		top(h, AMP, OUT_C, TOPS_C.getFirst());
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.runAfterDelay(SETTLE, () -> {
			h.assertValueEqual(led(h, 2), AmpLed.SIGNAL, "LED C");
			h.assertValueEqual(led(h, 0), AmpLed.OFF, "LED A");
			h.assertValueEqual(mute(h, TOPS_C.getFirst()), Mute.NONE, "the top on output C sounds");
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}

	/**
	 * A-B in parallel on input A, C-D bridged on input C with five tops past the trip ratio: only channel C trips. In its
	 * own batch, apart from the isolated one, whose test pauses every player: it lowers the server's festival watts, which
	 * a concurrent test restoring the settings would undo.
	 *
	 * @param h the test
	 */
	@GameTest(maxTicks = 120, environment = "ravecraft:server_settings")
	public void festivalBridgedPairTripsAlone(GameTestHelper h) {
		AcousticConfig config = ServerParts.of(h.getLevel().getServer()).acoustics();
		AcousticSettings defaults = config.get();
		config.set(withAmps(defaults, new AmpPowers(Map.of(AmpModel.FESTIVAL, LOW_WATTS))));
		ServerPlayer owner;
		try {
			owner = wireAndPlay(h);
		} catch (RuntimeException e) {
			// the watts are the server's, shared with every later test
			config.set(defaults);
			throw e;
		}
		h.runAfterDelay(TRIPPED, () -> {
			config.set(defaults);
			h.assertTrue(amp(h).trips().channel(2), "channel C tripped");
			for (int channel : new int[] {0, 1, 3}) {
				h.assertFalse(amp(h).trips().channel(channel), "channel " + channel + " untouched");
			}
			h.assertValueEqual(mute(h, TOP_A), Mute.NONE, "output A plays");
			h.assertValueEqual(mute(h, TOP_B), Mute.NONE, "output B plays");
			h.assertValueEqual(mute(h, TOPS_C.getFirst()), Mute.PROTECTED, "output C protected");
			h.assertValueEqual(led(h, 2), AmpLed.PROTECT, "LED C");
			h.assertValueEqual(led(h, 0), AmpLed.SIGNAL, "LED A");
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}

	/** Places the amp and its tops, then plays: A-B parallel on outputs A and B, C-D bridged into five tops. */
	private static ServerPlayer wireAndPlay(GameTestHelper h) {
		UUID id = StreamOutputsGameTest.poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, AmpBlocks.FESTIVAL, AMP);
		amp(h).apply(AmpSettings.DEFAULT.withMode(0, AmpMode.PARALLEL).withMode(1, AmpMode.BRIDGED));
		CableNetworkGameTest.link(h, PLAYER, 0, AMP, IN_A, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, PLAYER, 1, AMP, IN_C, Segment.NO_COLOR);
		top(h, AMP, OUT_A, TOP_A);
		top(h, AMP, OUT_B, TOP_B);
		BlockPos from = AMP;
		int socket = OUT_C;
		for (BlockPos top : TOPS_C) {
			top(h, from, socket, top);
			from = top;
			socket = 1;
		}
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		return owner;
	}

	private static AcousticSettings withAmps(AcousticSettings s, AmpPowers amps) {
		return new AcousticSettings(s.rolloff(), s.fadeFraction(), s.audibilityThresholdDb(), s.maxRange(),
				s.referenceLevelDb(), s.profiles(), s.occlusion(), s.reverb(), s.cables(), amps);
	}
}
