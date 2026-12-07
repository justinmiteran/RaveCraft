package com.ravecraft.mod.client;

import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.registry.ModTags;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Shows a gray line under the tooltip of molds (the machine they go in, spec 6.3) and of the network tester. */
public final class ComponentTooltip {
	private ComponentTooltip() {
	}

	/** Adds the "For the extruder" line to the tooltips of molds and the tester's hint. */
	public static void register() {
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			if (stack.is(ModTags.Items.MOLDS)) {
				lines.add(Component.translatable("tooltip.ravecraft.mold").withStyle(ChatFormatting.GRAY));
			}
			if (stack.is(ModItems.NETWORK_TESTER)) {
				lines.add(Component.translatable("item.ravecraft.network_tester.tooltip").withStyle(ChatFormatting.GRAY));
			}
		});
	}
}
