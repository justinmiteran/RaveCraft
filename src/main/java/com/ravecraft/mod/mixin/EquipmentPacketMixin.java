package com.ravecraft.mod.mixin;

import com.mojang.datafixers.util.Pair;
import com.ravecraft.mod.item.SpeakerItem;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Leaves the queue out of a carried speaker when its holder is shown to the players around. The holder still gets it
 * whole, in their inventory: a creative client sends its items back, and would lose it.
 */
@Mixin(ClientboundSetEquipmentPacket.class)
abstract class EquipmentPacketMixin {
	@ModifyVariable(method = "<init>(ILjava/util/List;)V", at = @At("HEAD"), argsOnly = true)
	private static List<Pair<EquipmentSlot, ItemStack>> ravecraft$withoutQueues(List<Pair<EquipmentSlot, ItemStack>> slots) {
		return slots.stream().map(slot -> slot.mapSecond(SpeakerItem::asSeenByOthers)).toList();
	}
}
