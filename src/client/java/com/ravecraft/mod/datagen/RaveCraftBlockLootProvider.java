package com.ravecraft.mod.datagen;

import com.ravecraft.mod.block.TowerSpeakerBlock;
import com.ravecraft.mod.block.TripodBlock;
import com.ravecraft.mod.block.WideSpeakerBlock;
import com.ravecraft.mod.core.world.OreDrops;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.MixerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricBlockLootSubProvider;
import net.minecraft.advancements.predicates.StatePropertiesPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.UniformContainerBase;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.MatchBlock;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/** Block loot tables: speakers keep their settings, ores drop their material, shale blocks drop themselves. */
public class RaveCraftBlockLootProvider extends FabricBlockLootSubProvider {

	/**
	 * A provider writing to {@code output}.
	 *
	 * @param output the pack the files go to
	 * @param registries the registries, once loaded
	 */
	public RaveCraftBlockLootProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	public void generate() {
		ModBlocks.sources().forEach(block -> speaker(block, ModDataComponents.SPEAKER));
		ModBlocks.linkedSpeakers().forEach(block -> speaker(block, ModDataComponents.GRILLE));
		AmpBlocks.all().forEach(block -> speaker(block, ModDataComponents.AMP_SETTINGS));
		speaker(AmpBlocks.SYSTEM_PROCESSOR, ModDataComponents.PROCESSOR_SETTINGS);
		dropSelf(AmpBlocks.LINE_SPLITTER);
		dropSelf(LineArrayBlocks.BUMPER);
		dropSelf(LineArrayBlocks.HOIST);
		MixerBlocks.all().forEach(block -> speaker(block, ModDataComponents.MIXER_SETTINGS, ModDataComponents.MIXER_SCENES));
		dropSelf(ModBlocks.SPEAKER_TRUSS);
		add(ModBlocks.SPEAKER_TRIPOD, tripod(ModBlocks.SPEAKER_TRIPOD));
		add(ModBlocks.DEEPSLATE_NEODYMIUM_ORE, createOreDrop(ModBlocks.DEEPSLATE_NEODYMIUM_ORE, ModItems.RAW_NEODYMIUM));
		add(ModBlocks.OIL_SHALE, oilShale(ModBlocks.OIL_SHALE));
		ModBlocks.storageBlocks().forEach(this::dropSelf);
		ModBlocks.machines().forEach(this::dropSelf);
		for (Block block : ModBlocks.shaleFamily()) {
			if (block instanceof SlabBlock) {
				add(block, createSlabItemTable(block));
			} else {
				dropSelf(block);
			}
		}
	}

	/** Like vanilla copper ore: several bitumen, raised by Fortune, decayed by explosions. */
	private LootTable.Builder oilShale(Block block) {
		return createSilkTouchDispatchTable(block, applyExplosionDecay(block, LootItem.lootTableItem(ModItems.BITUMEN)
				.apply(SetItemCountFunction.setCount(ContextIntProviders.between(OreDrops.BITUMEN_MIN, OreDrops.BITUMEN_MAX)))
				.apply(ApplyBonusCount.addOreBonusCount(enchantments.getOrThrow(Enchantments.FORTUNE)))));
	}

	/** Like vanilla doors: only the lowest part drops the tripod. */
	private LootTable.Builder tripod(Block block) {
		return LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
				.setRolls(ContextIntProviders.exactly(1))
				.add(LootItem.lootTableItem(block).when(MatchBlock.blockMatches(blocks, block,
						StatePropertiesPredicate.Builder.properties().hasProperty(TripodBlock.PART, 0))))));
	}

	/** Like vanilla shulker boxes: the dropped item keeps the block's own components, dye colour and name. */
	private void speaker(Block block, DataComponentType<?>... components) {
		CopyComponentsFunction.Builder kept = CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
				.include(DataComponents.DYED_COLOR).include(DataComponents.CUSTOM_NAME);
		for (DataComponentType<?> component : components) {
			kept.include(component);
		}
		UniformContainerBase.Builder<?> item = LootItem.lootTableItem(block).apply(kept);
		if (block instanceof TowerSpeakerBlock) {
			// Like vanilla doors: only the lower half drops the tower.
			item.when(MatchBlock.blockMatches(blocks, block, StatePropertiesPredicate.Builder.properties()
					.hasProperty(TowerSpeakerBlock.HALF, DoubleBlockHalf.LOWER)));
		} else if (block instanceof WideSpeakerBlock) {
			// Like vanilla beds: only the main half drops the speaker.
			item.when(MatchBlock.blockMatches(blocks, block, StatePropertiesPredicate.Builder.properties()
					.hasProperty(WideSpeakerBlock.FILLER, false)));
		}
		add(block, LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
				.setRolls(ContextIntProviders.exactly(1)).add(item))));
	}
}
