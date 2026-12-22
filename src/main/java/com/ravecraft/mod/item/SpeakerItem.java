package com.ravecraft.mod.item;

import com.ravecraft.mod.block.SpeakerBlock;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.queue.SpeakerQueue;
import com.ravecraft.mod.core.speaker.CarryPlace;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.ClientSide;
import com.ravecraft.mod.world.audio.CarriedSpeakers;
import com.ravecraft.mod.world.audio.SpeakerHosts;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/** A speaker as an item, of the kind of the block it places: places the block and keeps its data. */
public class SpeakerItem extends BlockItem {
	/**
	 * The item that places {@code block}.
	 *
	 * @param block the block placed
	 * @param properties the block's properties
	 */
	public SpeakerItem(Block block, Properties properties) {
		super(block, properties);
	}

	/**
	 * The kind of speaker this item places, read from its block.
	 *
	 * @return the speaker kind
	 */
	public SpeakerKind kind() {
		return getBlock() instanceof SpeakerBlock block ? block.kind() : SpeakerKind.PORTABLE;
	}

	/**
	 * The kind of the speaker in {@code stack}; a portable one if the stack is somehow not a speaker.
	 *
	 * @param stack the speaker item
	 * @return the speaker kind
	 */
	public static SpeakerKind kindOf(ItemStack stack) {
		return stack.getItem() instanceof SpeakerItem item ? item.kind() : SpeakerKind.PORTABLE;
	}

	/**
	 * Using the speaker in the air opens its screen; sneaking, a wearable one (the party speaker) goes on the back
	 * instead, swapped with the chest slot as vanilla does for armor.
	 */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isShiftKeyDown() && stack.has(DataComponents.EQUIPPABLE)) {
			return super.use(level, player, hand);
		}
		SpeakerData data = stack.get(ModDataComponents.SPEAKER);
		if (!level.isClientSide()) {
			if (data == null) {
				stack.set(ModDataComponents.SPEAKER, SpeakerData.create());
			}
		} else if (data != null) {
			ClientSide.of(level).speakerScreens().open(data.id(), stack.getHoverName(), null);
		}
		return InteractionResult.SUCCESS;
	}

	/**
	 * The stack other players get of the one a player holds: they only see the speaker, and its queue may hold hundreds
	 * of titles.
	 *
	 * @param held the stack held or worn
	 * @return the same stack when it carries no queue, else a copy without it
	 */
	public static ItemStack asSeenByOthers(ItemStack held) {
		SpeakerData data = held.get(ModDataComponents.SPEAKER);
		if (data == null || data.queue().entries().isEmpty()) {
			return held;
		}
		ItemStack seen = held.copy();
		seen.set(ModDataComponents.SPEAKER, data.withQueue(SpeakerQueue.EMPTY));
		return seen;
	}

	/** A player carrying the speaker hosts it: reported every tick, so it keeps playing from them. */
	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
		super.inventoryTick(stack, level, owner, slot);
		if (owner instanceof ServerPlayer player) {
			CarriedSpeakers.of(player.level().getServer()).carried(player, stack, placeOf(slot));
		}
	}

	/** Where a stack ticked in {@code slot} is carried: a hand, the back (chest slot), or the inventory. */
	static CarryPlace placeOf(@Nullable EquipmentSlot slot) {
		if (slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND) {
			return CarryPlace.HAND;
		}
		return slot == EquipmentSlot.CHEST ? CarryPlace.BACK : CarryPlace.INVENTORY;
	}

	/** Burnt, blown up or otherwise destroyed on the ground: its session ends for good. */
	@Override
	public void onDestroyed(ItemEntity itemEntity) {
		super.onDestroyed(itemEntity);
		SpeakerData data = itemEntity.getItem().get(ModDataComponents.SPEAKER);
		if (data != null && itemEntity.level() instanceof ServerLevel level) {
			SpeakerHosts.of(level.getServer()).destroyed(data.id());
		}
	}
}
