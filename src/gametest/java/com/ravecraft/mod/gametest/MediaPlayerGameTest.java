package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.SharedQueueGameTest.leave;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.online;

import com.ravecraft.mod.block.AudioSourceBlock;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.speaker.CarryPlace;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.network.AudioRelay;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.audio.CarriedSpeakers;
import com.ravecraft.mod.world.audio.SpeakerHosts;
import com.ravecraft.mod.world.audio.SpeakerPlayback;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;

/** The media player: a queue and a screen, silent alone, paused as an item. */
public class MediaPlayerGameTest {
	private static final BlockPos POS = new BlockPos(1, 2, 1);

	private static MinecraftServer server(GameTestHelper h) {
		return h.getLevel().getServer();
	}

	private static SpeakerBlockEntity player(GameTestHelper h) {
		return h.getBlockEntity(POS, SpeakerBlockEntity.class);
	}

	/** A player switched on, on a stone floor. */
	private static UUID powered(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, POS);
		player(h).togglePower();
		return player(h).data().id();
	}

	@GameTest
	public void placedPlayerHasAQueueAndNoKind(GameTestHelper h) {
		UUID id = powered(h);
		h.assertTrue(id != null, "identity assigned");
		h.assertTrue(player(h).kind().isEmpty(), "no acoustic kind");
		h.assertTrue(player(h).device().map(Device::isPlayer).orElse(false), "cables plug into it as a player");
		h.assertTrue(player(h).device().orElseThrow().powered(), "on");
		h.assertValueEqual(AudioRelay.relayRadius(SpeakerHosts.of(server(h)).handle(id).orElseThrow()), 0.0,
				"heard by nobody alone");
		h.succeed();
	}

	@GameTest
	public void rearMarksTheOutputsOnlyInStereo(GameTestHelper h) {
		powered(h);
		h.assertBlockProperty(POS, AudioSourceBlock.STEREO, false);
		player(h).setLayout(ChannelLayout.STEREO);
		h.assertBlockProperty(POS, AudioSourceBlock.STEREO, true);
		player(h).setLayout(ChannelLayout.MONO);
		h.assertBlockProperty(POS, AudioSourceBlock.STEREO, false);
		h.succeed();
	}

	@GameTest(maxTicks = 60)
	public void brokenPlayerStaysPaused(GameTestHelper h) {
		UUID id = powered(h);
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.runAfterDelay(5, () -> {
			h.getLevel().destroyBlock(h.absolutePos(POS), true);
			h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(id), "paused at once");
			ItemEntity drop = h.getEntities(EntityTypes.ITEM, POS, 2).getFirst();
			SpeakerData data = drop.getItem().get(ModDataComponents.SPEAKER);
			h.assertValueEqual(data.id(), id, "same identity");
			h.assertValueEqual(data.queue().entries().size(), 1, "queue kept");
			h.assertTrue(data.queue().positionMs() > 0, "position kept");
			h.assertTrue(SpeakerHosts.of(server(h)).handle(id).isEmpty(), "a dropped player hosts nothing");
			ItemStack stack = drop.getItem().copy();
			drop.discard();
			owner.setItemInHand(InteractionHand.MAIN_HAND, stack);
			h.runAfterDelay(40, () -> placedAgain(h, owner, id));
		});
	}

	private static void placedAgain(GameTestHelper h, ServerPlayer owner, UUID id) {
		h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(id), "paused while carried");
		ItemStack stack = owner.getMainHandItem();
		Clicks.click(h, owner, POS.below(), stack, false);
		h.assertValueEqual(player(h).data().id(), id, "same identity");
		h.assertValueEqual(player(h).data().queue().entries().size(), 1, "same queue");
		h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(id), "still paused once placed");
		CarriedSpeakerGameTest.cleanUp(h, List.of(id), owner);
		h.succeed();
	}

	@GameTest
	public void playerIsNeitherWornNorDyed(GameTestHelper h) {
		ItemStack stack = new ItemStack(ModBlocks.MEDIA_PLAYER);
		h.assertFalse(stack.has(DataComponents.EQUIPPABLE), "not worn");
		h.assertValueEqual(stack.getMaxStackSize(), 1, "one per slot");
		CraftingInput dyeing = CraftingInput.of(2, 1, List.of(stack, new ItemStack(Items.DYE.pick(DyeColor.RED))));
		h.assertTrue(h.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, dyeing, h.getLevel()).isEmpty(),
				"not dyed");
		SpeakerData data = SpeakerData.create();
		stack.set(ModDataComponents.SPEAKER, data);
		ServerPlayer carrier = online(h, 2);
		carrier.setItemInHand(InteractionHand.MAIN_HAND, stack);
		CarriedSpeakers.of(h.getLevel().getServer()).carried(carrier, stack, CarryPlace.HAND);
		h.assertValueEqual(SpeakerHosts.of(server(h)).handle(data.id()), Optional.empty(), "its carrier hosts nothing");
		leave(h, carrier);
		h.succeed();
	}

	@GameTest
	public void playerCrafts(GameTestHelper h) {
		ItemLike iron = Items.IRON_INGOT;
		ComponentsGameTest.crafted(h, "media_player", 1, iron, ModItems.DISPLAY_SCREEN, iron, ModItems.SIMPLE_CIRCUIT,
				ModItems.CHIP, ModItems.SIMPLE_CIRCUIT, ModItems.FEMALE_CONNECTOR, ModItems.PLASTIC_CASING,
				ModItems.FEMALE_CONNECTOR);
		h.succeed();
	}
}
