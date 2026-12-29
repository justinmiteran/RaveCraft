package com.ravecraft.mod.client;

import com.ravecraft.mod.core.speaker.HoistLinks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.registry.ModTags;
import java.util.List;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Shows gray lines under the tooltip of molds (the machine they go in, spec 6.3), the network tester and the hoist remote. */
public final class ComponentTooltip {
	private ComponentTooltip() {
	}

	/** Adds the "For the extruder" line to the tooltips of molds, the hints of the tester and the remote, and how many hoists the remote has. */
	public static void register() {
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			if (stack.is(ModTags.Items.MOLDS)) {
				lines.add(Component.translatable("tooltip.ravecraft.mold").withStyle(ChatFormatting.GRAY));
			}
			if (stack.is(ModItems.NETWORK_TESTER)) {
				lines.add(Component.translatable("item.ravecraft.network_tester.tooltip").withStyle(ChatFormatting.GRAY));
			}
			if (stack.is(ModItems.HOIST_REMOTE)) {
				lines.add(Component.translatable("item.ravecraft.hoist_remote.tooltip").withStyle(ChatFormatting.GRAY));
				lines.add(Component.translatable("message.ravecraft.hoist_remote.linked",
						stack.getOrDefault(ModDataComponents.HOISTS, List.of()).size(), HoistLinks.MAX)
						.withStyle(ChatFormatting.GRAY));
			}
		});
	}
}
