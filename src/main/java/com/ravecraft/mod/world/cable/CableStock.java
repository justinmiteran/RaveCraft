package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.registry.ModItems;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** The cable a player carries: taking one for a lay, giving cables back, and whether a hand holds one. Stateless. */
final class CableStock {
	private CableStock() {
	}

	/** Takes one cable of {@code color} from the inventory or the off hand; false when there is none. */
	static boolean take(ServerPlayer player, int color) {
		Stream<ItemStack> held = Stream.concat(player.getInventory().getNonEquipmentItems().stream(),
				Stream.of(player.getOffhandItem()));
		Optional<ItemStack> cable = held
				.filter(stack -> stack.is(ModItems.AUDIO_CABLE) && AudioCableItem.color(stack) == color).findFirst();
		cable.ifPresent(stack -> stack.shrink(1));
		return cable.isPresent();
	}

	/** Gives {@code count} cables back: into the inventory of a living player, at the feet of a dead one. */
	static void refund(ServerPlayer player, int color, int count) {
		if (count <= 0) {
			return;
		}
		ItemStack stack = CableDrops.stack(color, count);
		if (player.isAlive()) {
			player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
			return;
		}
		ItemEntity item = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack);
		item.setDefaultPickUpDelay();
		player.level().addFreshEntity(item);
	}

	/** Whether a player holds a cable of {@code color} in either hand: switching to another item pauses the lay. */
	static boolean holds(ServerPlayer player, int color) {
		return Stream.of(player.getMainHandItem(), player.getOffhandItem())
				.anyMatch(stack -> stack.is(ModItems.AUDIO_CABLE) && AudioCableItem.color(stack) == color);
	}
}
