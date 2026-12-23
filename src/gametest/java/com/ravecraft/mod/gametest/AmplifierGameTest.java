package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.Clicks.click;

import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.network.AmplifierNetwork;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** The amplifiers: their settings, the packet that changes them, and the recipes they bring. */
public class AmplifierGameTest {
	private static final BlockPos POS = new BlockPos(1, 2, 1);
	private static final AmpSettings BRIDGED = new AmpSettings(true, List.of(AmpMode.PARALLEL), List.of(-6, -12));
	private static final int FAR = 20;

	@GameTest
	public void settingsSurviveBreaking(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, AmpBlocks.TOURING, POS);
		amp(h).apply(BRIDGED);
		h.getLevel().destroyBlock(h.absolutePos(POS), true);
		List<ItemEntity> drops = h.getEntities(EntityTypes.ITEM, POS, 2);
		h.assertValueEqual(drops.size(), 1, "one drop");
		ItemStack dropped = drops.getFirst().getItem().copy();
		drops.getFirst().discard();
		h.assertValueEqual(dropped.get(ModDataComponents.AMP_SETTINGS), BRIDGED, "the drop keeps the settings");
		ServerPlayer player = Clicks.player(h);
		click(h, player, POS.below(), dropped, false);
		h.assertValueEqual(amp(h).settings(), BRIDGED, "placed back with its settings");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aForgedPacketFromAfarIsIgnored(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, AmpBlocks.COMPACT, POS);
		ServerPlayer player = Clicks.player(h);
		BlockPos at = h.absolutePos(POS);
		player.setPos(at.getX() + FAR, at.getY(), at.getZ());
		AmplifierNetwork.receive(player, at, BRIDGED);
		h.assertValueEqual(amp(h).settings(), AmpSettings.DEFAULT, "too far: unchanged");
		player.setPos(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
		AmplifierNetwork.receive(player, at, BRIDGED);
		h.assertValueEqual(amp(h).settings(), BRIDGED, "within reach: applied");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aRecipeMakesEachAmp(GameTestHelper h) {
		ItemLike f = ModItems.FEMALE_CONNECTOR;
		ItemLike a = ModItems.AMPLIFIER_BOARD;
		ItemLike i = Items.IRON_INGOT;
		ComponentsGameTest.crafted(h, "compact_amplifier", 1, f, a, f, i, ModItems.SIMPLE_CIRCUIT, i, f, a, f);
		ComponentsGameTest.crafted(h, "touring_amplifier", 1, i, a, i, a, AmpBlocks.COMPACT, a, i,
				ModItems.CHIP, i);
		ItemLike w = ModItems.COPPER_WIRE;
		ComponentsGameTest.crafted(h, "passive_crossover", 1, w, ModItems.PLASTIC_SHEET, w, null,
				ModItems.CIRCUIT_BOARD, null);
		h.succeed();
	}

	@GameTest
	public void anEmptyHandUnplugsEachAmpSocket(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, AmpBlocks.COMPACT, POS);
		ServerPlayer player = Clicks.player(h);
		for (int socket = 0; socket < 4; socket++) {
			BlockPos top = new BlockPos(1 + socket, 2, 4);
			LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, top);
			CableNetworkGameTest.link(h, POS, socket, top, 0, Segment.NO_COLOR);
		}
		for (int socket = 0; socket < 4; socket++) {
			CableGestureGameTest.clickSocket(h, player, POS, socket, ItemStack.EMPTY);
			h.assertTrue(CableGestureGameTest.at(h, POS, socket).isEmpty(), "socket " + socket + " unplugged");
		}
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	private static AmplifierBlockEntity amp(GameTestHelper h) {
		return h.getBlockEntity(POS, AmplifierBlockEntity.class);
	}
}
