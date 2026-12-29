package com.ravecraft.mod.registry;

import com.ravecraft.mod.RaveCraft;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** Creative mode tabs. */
public final class ModCreativeTabs {
	public static final CreativeModeTab RAVECRAFT = Registry.register(
			BuiltInRegistries.CREATIVE_MODE_TAB, RaveCraft.id("main"),
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.ravecraft.main"))
					.icon(() -> new ItemStack(ModBlocks.PORTABLE_SPEAKER))
					.displayItems((parameters, output) -> displayItems(output))
					.build());

	private ModCreativeTabs() {
	}

	/**
	 * The tab's items, what players use first: the speakers, the player, the amplifiers, the processor and the mixers, their stands and cable, the machines,
	 * the components (the grille after the drivers) and molds, the materials next to their storage blocks, the ores, then the shale family.
	 */
	private static void displayItems(CreativeModeTab.Output output) {
		ModBlocks.sources().forEach(output::accept);
		AmpBlocks.all().forEach(output::accept);
		output.accept(AmpBlocks.SYSTEM_PROCESSOR);
		output.accept(AmpBlocks.LINE_SPLITTER);
		MixerBlocks.all().forEach(output::accept);
		HomeSpeakerBlocks.all().forEach(output::accept);
		List.of(ModBlocks.RUBBER_TOP, ModBlocks.RUBBER_SUB, ModBlocks.MOLDED_TOP, ModBlocks.MOLDED_SUB,
				LineArrayBlocks.SPEAKER, LineArrayBlocks.FESTIVAL_SUB, LineArrayBlocks.BUMPER, LineArrayBlocks.HOIST)
				.forEach(output::accept);
		RaveBlocks.all().forEach(output::accept);
		output.accept(ModBlocks.SPEAKER_TRIPOD);
		output.accept(ModBlocks.SPEAKER_TRUSS);
		output.accept(ModItems.AUDIO_CABLE);
		output.accept(ModItems.NETWORK_TESTER);
		output.accept(ModItems.HOIST_REMOTE);
		ModBlocks.machines().forEach(output::accept);
		ModItems.components().forEach(output::accept);
		output.accept(ModItems.SPEAKER_GRILLE);
		output.accept(ModItems.BLANK_MOLD);
		ModItems.molds().forEach(output::accept);
		Map<Item, Block> storage = Map.of(ModItems.RAW_NEODYMIUM, ModBlocks.RAW_NEODYMIUM_BLOCK,
				ModItems.NEODYMIUM_INGOT, ModBlocks.NEODYMIUM_BLOCK, ModItems.SILICON, ModBlocks.SILICON_BLOCK);
		for (Item material : ModItems.materials()) {
			output.accept(material);
			if (storage.containsKey(material)) {
				output.accept(storage.get(material));
			}
		}
		ModBlocks.ores().forEach(output::accept);
		ModBlocks.shaleFamily().forEach(output::accept);
	}

	/** Forces class loading, hence registration. */
	public static void init() {
	}
}
