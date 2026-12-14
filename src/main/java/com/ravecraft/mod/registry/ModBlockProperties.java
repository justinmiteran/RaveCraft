package com.ravecraft.mod.registry;

import net.minecraft.core.component.DataComponents;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** The properties {@link ModBlocks} gives its blocks and their items, by family. */
final class ModBlockProperties {
	/** The experience oil shale drops. */
	static final IntProvider OIL_SHALE_XP = UniformInt.of(0, 2);
	/** The experience deepslate neodymium ore drops: none. */
	static final IntProvider NEODYMIUM_ORE_XP = ConstantInt.of(0);

	private ModBlockProperties() {
	}

	/** A speaker, a media player, a top or a sub: metal, quick to break, not a full cube. */
	static BlockBehaviour.Properties speaker() {
		return BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_GRAY)
				.sound(SoundType.METAL)
				.strength(1.0F)
				.noOcclusion();
	}

	/** A home speaker: wood, a little slower to break than the metal ones, no tool required. */
	static BlockBehaviour.Properties homeSpeaker() {
		return BlockBehaviour.Properties.of()
				.mapColor(MapColor.WOOD)
				.sound(SoundType.WOOD)
				.strength(2.0F)
				.noOcclusion();
	}

	/** A speaker worn on the back in the chest slot; no asset id, so no armor model: BackSpeakerRenderer draws it. */
	static Item.Properties wornOnBack() {
		return new Item.Properties().stacksTo(1)
				.component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.CHEST).build());
	}

	/** The tripod: metal, popped by pistons. */
	static BlockBehaviour.Properties tripod() {
		return truss().pushReaction(PushReaction.POPPED);
	}

	/** The truss: metal, quick to break, not a full cube. */
	static BlockBehaviour.Properties truss() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).strength(1.0F)
				.noOcclusion();
	}

	/** A machine: strength and light as the furnace, metal sound; needs a stone pickaxe. */
	static BlockBehaviour.Properties machine() {
		return BlockBehaviour.Properties.of()
				.mapColor(MapColor.METAL)
				.sound(SoundType.METAL)
				.strength(3.5F)
				.requiresCorrectToolForDrops()
				.lightLevel(Blocks.litBlockEmission(13));
	}

	/** Oil shale. */
	static BlockBehaviour.Properties oilShale() {
		return stone(MapColor.COLOR_BLACK, SoundType.STONE).strength(3.0F, 3.0F);
	}

	/** Deepslate neodymium ore. */
	static BlockBehaviour.Properties deepslateOre() {
		return stone(MapColor.DEEPSLATE, SoundType.DEEPSLATE).strength(4.5F, 3.0F);
	}

	/** Raw neodymium block. */
	static BlockBehaviour.Properties rawNeodymium() {
		return stone(MapColor.COLOR_PURPLE, SoundType.STONE).strength(5.0F, 6.0F);
	}

	/** Neodymium block. */
	static BlockBehaviour.Properties neodymium() {
		return metal(MapColor.TERRACOTTA_WHITE).strength(5.0F, 6.0F);
	}

	/** Silicon block. */
	static BlockBehaviour.Properties silicon() {
		return metal(MapColor.COLOR_LIGHT_BLUE).strength(3.0F, 6.0F);
	}

	/** Shale, its stairs, slab and wall, as tuff. */
	static BlockBehaviour.Properties shale() {
		return shale(SoundType.TUFF);
	}

	/** Polished shale and its stairs, slab and wall, as polished tuff. */
	static BlockBehaviour.Properties polishedShale() {
		return shale(SoundType.POLISHED_TUFF);
	}

	/** Shale bricks, their stairs, slab and wall, and chiseled shale, as tuff bricks. */
	static BlockBehaviour.Properties shaleBricks() {
		return shale(SoundType.TUFF_BRICKS);
	}

	/** Metal block properties, as a vanilla iron block: pickaxe required, iron xylophone note. */
	private static BlockBehaviour.Properties metal(MapColor color) {
		return BlockBehaviour.Properties.of()
				.mapColor(color)
				.instrument(NoteBlockInstrument.IRON_XYLOPHONE)
				.sound(SoundType.METAL)
				.requiresCorrectToolForDrops();
	}

	/** Stone-like properties: pickaxe required, bass drum note. */
	private static BlockBehaviour.Properties stone(MapColor color, SoundType sound) {
		return BlockBehaviour.Properties.of()
				.mapColor(color)
				.instrument(NoteBlockInstrument.BASEDRUM)
				.sound(sound)
				.requiresCorrectToolForDrops();
	}

	/** Shale family properties, as vanilla tuff. */
	private static BlockBehaviour.Properties shale(SoundType sound) {
		return stone(MapColor.COLOR_GRAY, sound).strength(1.5F, 6.0F);
	}
}
