package com.ravecraft.mod.registry;

import com.ravecraft.mod.RaveCraft;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/** Creative mode tabs. */
public final class ModCreativeTabs {
	public static final CreativeModeTab RAVECRAFT = Registry.register(
			BuiltInRegistries.CREATIVE_MODE_TAB, RaveCraft.id("main"),
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.ravecraft.main"))
					.icon(() -> new ItemStack(ModBlocks.PORTABLE_SPEAKER))
					.displayItems((parameters, output) -> {
						ModBlocks.ores().forEach(output::accept);
						ModBlocks.shaleFamily().forEach(output::accept);
						ModBlocks.storageBlocks().forEach(output::accept);
						ModItems.materials().forEach(output::accept);
						ModItems.components().forEach(output::accept);
						output.accept(ModItems.BLANK_MOLD);
						ModItems.molds().forEach(output::accept);
						ModBlocks.machines().forEach(output::accept);
						ModBlocks.sources().forEach(output::accept);
						ModBlocks.linkedSpeakers().forEach(output::accept);
						output.accept(ModItems.SPEAKER_GRILLE);
						output.accept(ModBlocks.SPEAKER_TRIPOD);
						output.accept(ModBlocks.SPEAKER_TRUSS);
						output.accept(ModItems.AUDIO_CABLE);
					})
					.build());

	private ModCreativeTabs() {
	}

	/** Forces class loading, hence registration. */
	public static void init() {
	}
}
