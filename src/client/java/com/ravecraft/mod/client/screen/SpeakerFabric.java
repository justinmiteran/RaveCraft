package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.block.SpeakerBlock;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.registry.ModDataComponents;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import org.jspecify.annotations.Nullable;

/**
 * Where the speaker screen takes its fabric colour from: the speaker's block near the player, found once when the
 * screen opens, else the speaker carried in the player's inventory, else the undyed fabric.
 *
 * @param speakerId the speaker
 * @param block the speaker's block, or null when it was not found
 * @param carried the fabric colour of the carried speaker when there is no block, else null
 */
record SpeakerFabric(UUID speakerId, @Nullable BlockPos block, @Nullable Integer carried) {
	/** How far around the player the speaker's block is looked for. */
	private static final int BLOCK_SEARCH_RADIUS = 8;

	/**
	 * Looks for speaker {@code speakerId}'s block near the player, then in the player's inventory.
	 *
	 * @param speakerId the speaker
	 * @return where its fabric colour comes from
	 */
	static SpeakerFabric find(UUID speakerId) {
		BlockPos block = findBlock(speakerId);
		return new SpeakerFabric(speakerId, block, block == null ? findCarriedColour(speakerId) : null);
	}

	/**
	 * The fabric colour now: the block's, which a dye may change while the screen is open, else the carried one.
	 *
	 * @return an opaque colour
	 */
	int colour() {
		SpeakerBlockEntity speaker = placedSpeaker();
		if (speaker != null) {
			return ARGB.opaque(speaker.fabricColor());
		}
		return carried != null ? carried : ARGB.opaque(SpeakerBlock.DEFAULT_COLOR);
	}

	/** The speaker's block entity, when it is placed, loaded here and still holds the id. */
	private @Nullable SpeakerBlockEntity placedSpeaker() {
		ClientLevel level = Minecraft.getInstance().level;
		if (block == null || level == null) {
			return null;
		}
		return level.getBlockEntity(block) instanceof SpeakerBlockEntity speaker
				&& speaker.data().id().equals(speakerId) ? speaker : null;
	}

	/** The block of speaker {@code id} near the player, or null. Scans once, when the screen opens. */
	private static @Nullable BlockPos findBlock(UUID id) {
		Minecraft client = Minecraft.getInstance();
		Player player = client.player;
		if (client.level == null || player == null) {
			return null;
		}
		BlockPos centre = player.blockPosition();
		for (BlockPos pos : BlockPos.withinClippedManhattan(centre, BLOCK_SEARCH_RADIUS, BLOCK_SEARCH_RADIUS,
				BLOCK_SEARCH_RADIUS)) {
			if (client.level.getBlockEntity(pos) instanceof SpeakerBlockEntity speaker && speaker.data().id().equals(id)) {
				return pos.immutable();
			}
		}
		return null;
	}

	/** The fabric colour of the speaker in the local player's inventory, or null when it is not carried. */
	private static @Nullable Integer findCarriedColour(UUID id) {
		Player player = Minecraft.getInstance().player;
		if (player == null) {
			return null;
		}
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			SpeakerData data = stack.get(ModDataComponents.SPEAKER);
			if (data != null && data.id().equals(id)) {
				DyedItemColor dye = stack.get(DataComponents.DYED_COLOR);
				return ARGB.opaque(dye != null ? dye.rgb() : SpeakerBlock.DEFAULT_COLOR);
			}
		}
		return null;
	}
}
