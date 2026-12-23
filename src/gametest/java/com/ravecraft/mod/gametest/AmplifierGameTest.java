package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.Clicks.click;

import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpSettings;
import net.minecraft.network.codec.ByteBufCodecs;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.network.AmplifierNetwork;
import com.ravecraft.mod.network.payload.AmplifierSettingsPayload;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;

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

	/**
	 * A forged packet: gains out of range, and a C-D mode a compact amp does not have.
	 *
	 * @param h the test
	 */
	@GameTest
	public void forgedSettingsAreBounded(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, AmpBlocks.COMPACT, POS);
		ServerPlayer player = Clicks.player(h);
		BlockPos at = h.absolutePos(POS);
		ByteBuf buf = Unpooled.buffer();
		BlockPos.STREAM_CODEC.encode(buf, at);
		buf.writeBoolean(true);
		ByteBufCodecs.VAR_INT.encode(buf, AmpMode.STEREO.ordinal());
		ByteBufCodecs.VAR_INT.encode(buf, AmpMode.BRIDGED.ordinal());
		for (int gain : new int[] {99, -99, -5, 7}) {
			ByteBufCodecs.VAR_INT.encode(buf, gain);
		}
		AmplifierSettingsPayload forged = AmplifierSettingsPayload.CODEC.decode(buf);
		AmplifierNetwork.receive(player, forged.pos(), forged.settings());
		AmpSettings stored = amp(h).settings();
		h.assertValueEqual(stored.gain(0), AmpSettings.MAX_GAIN, "gain A clamped");
		h.assertValueEqual(stored.gain(1), AmpSettings.GAIN_OFF, "gain B clamped");
		h.assertValueEqual(stored.mode(1), AmpMode.STEREO, "the compact amp ignores pair C-D");
		h.assertValueEqual(stored.gain(2), AmpSettings.MAX_GAIN, "and channels C and D");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	/**
	 * An item saved before the festival amp, with only {@code mode}, {@code gain_a} and {@code gain_b}.
	 *
	 * @param h the test
	 */
	@GameTest
	public void oldCompactAmpKeepsItsSettings(GameTestHelper h) {
		String json = "{\"id\":\"ravecraft:compact_amplifier\",\"count\":1,\"components\":{\"ravecraft:amp_settings\":"
				+ "{\"on\":true,\"mode\":\"bridged\",\"gain_a\":-3,\"gain_b\":-7}}}";
		ItemStack old = ItemStack.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, h.getLevel().registryAccess()),
				JsonParser.parseString(json)).getOrThrow();
		h.setBlock(POS.below(), Blocks.STONE);
		ServerPlayer player = Clicks.player(h);
		click(h, player, POS.below(), old, false);
		AmpSettings placed = amp(h).settings();
		h.assertValueEqual(placed.mode(0), AmpMode.BRIDGED, "mode kept");
		h.assertValueEqual(placed.gain(0), -3, "gain A kept");
		h.assertValueEqual(placed.gain(1), -7, "gain B kept");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	private static AmplifierBlockEntity amp(GameTestHelper h) {
		return h.getBlockEntity(POS, AmplifierBlockEntity.class);
	}
}
