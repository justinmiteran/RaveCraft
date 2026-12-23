package com.ravecraft.mod.registry;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.item.HoistRemoteItem;
import com.ravecraft.mod.item.NetworkTesterItem;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** Standalone items (block items live in {@link ModBlocks}). */
public final class ModItems {
	public static final Item BITUMEN = register("bitumen", Item::new);
	public static final Item RAW_NEODYMIUM = register("raw_neodymium", Item::new);
	public static final Item NEODYMIUM_INGOT = register("neodymium_ingot", Item::new);
	public static final Item SILICON = register("silicon", Item::new);
	public static final Item SILICON_WAFER = register("silicon_wafer", Item::new);
	public static final Item COPPER_WIRE = register("copper_wire", Item::new);
	public static final Item VOICE_COIL = register("voice_coil", Item::new);
	public static final Item IRON_MAGNET = register("iron_magnet", Item::new);
	public static final Item PLASTIC_SHEET = register("plastic_sheet", Item::new);
	public static final Item PLASTIC_CASING = register("plastic_casing", Item::new);
	public static final Item CIRCUIT_BOARD = register("circuit_board", Item::new);
	public static final Item SIMPLE_CIRCUIT = register("simple_circuit", Item::new);
	public static final Item NEODYMIUM_MAGNET = register("neodymium_magnet", Item::new);
	public static final Item REINFORCED_MEMBRANE = register("reinforced_membrane", Item::new);
	public static final Item CHIP = register("chip", Item::new);
	public static final Item MEMBRANE = register("membrane", Item::new);
	public static final Item SPEAKER_DRIVER = register("speaker_driver", Item::new);
	public static final Item AMPLIFIER_BOARD = register("amplifier_board", Item::new);
	public static final Item HEATSINK = register("heatsink", Item::new);
	public static final Item POWER_STAGE = register("power_stage", Item::new);
	public static final Item PASSIVE_CROSSOVER = register("passive_crossover", Item::new);
	public static final Item WOOFER = register("woofer", Item::new);
	public static final Item HORN_DRIVER = register("horn_driver", Item::new);
	public static final Item LARGE_WOOFER = register("large_woofer", Item::new);
	public static final Item LARGE_HORN_DRIVER = register("large_horn_driver", Item::new);
	public static final Item MALE_CONNECTOR = register("male_connector", Item::new);
	public static final Item FEMALE_CONNECTOR = register("female_connector", Item::new);
	public static final Item DISPLAY_SCREEN = register("display_screen", Item::new);
	public static final Item CABLE_SHEATH = register("cable_sheath", Item::new);
	public static final Item SPEAKER_GRILLE = register("speaker_grille", Item::new);
	public static final Item AUDIO_CABLE = register("audio_cable", AudioCableItem::new);
	public static final Item NETWORK_TESTER = register("network_tester",
			properties -> new NetworkTesterItem(properties.stacksTo(1)));
	public static final Item HOIST_REMOTE = register("hoist_remote",
			properties -> new HoistRemoteItem(properties.stacksTo(1)));
	public static final Item BLANK_MOLD = register("blank_mold", properties -> new Item(properties.stacksTo(16)));
	public static final Item SHEET_MOLD = registerMold("sheet_mold");
	public static final Item CASING_MOLD = registerMold("casing_mold");
	public static final Item MEMBRANE_MOLD = registerMold("membrane_mold");
	public static final Item BOARD_MOLD = registerMold("board_mold");
	public static final Item SHEATH_MOLD = registerMold("sheath_mold");

	private ModItems() {
	}

	/**
	 * The raw materials, in creative tab order.
	 *
	 * @return the material items
	 */
	public static List<Item> materials() {
		return List.of(BITUMEN, RAW_NEODYMIUM, NEODYMIUM_INGOT, SILICON, SILICON_WAFER);
	}

	/**
	 * The crafted components, in creative tab order: grouped by kind (wiring, magnets, membranes, plastic,
	 * electronics, drivers), each group from the simplest.
	 *
	 * @return the component items
	 */
	public static List<Item> components() {
		return List.of(COPPER_WIRE, VOICE_COIL, CABLE_SHEATH, MALE_CONNECTOR, FEMALE_CONNECTOR,
				IRON_MAGNET, NEODYMIUM_MAGNET,
				MEMBRANE, REINFORCED_MEMBRANE,
				PLASTIC_SHEET, PLASTIC_CASING,
				CIRCUIT_BOARD, SIMPLE_CIRCUIT, CHIP, AMPLIFIER_BOARD, HEATSINK, POWER_STAGE, PASSIVE_CROSSOVER,
				DISPLAY_SCREEN,
				SPEAKER_DRIVER, WOOFER, LARGE_WOOFER, HORN_DRIVER, LARGE_HORN_DRIVER);
	}

	/**
	 * The extruder molds, in creative tab order.
	 *
	 * @return the mold items
	 */
	public static List<Item> molds() {
		return List.of(SHEET_MOLD, CASING_MOLD, MEMBRANE_MOLD, BOARD_MOLD, SHEATH_MOLD);
	}

	/** Registers an item, giving its properties the id first. */
	private static Item register(String name, Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RaveCraft.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
	}

	/** Registers a mold: a tool that is never consumed, one per stack. */
	private static Item registerMold(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RaveCraft.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(1)));
	}

	/** Forces class loading, hence registration. */
	public static void init() {
	}
}
