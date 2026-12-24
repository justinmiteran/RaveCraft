package com.ravecraft.mod.datagen;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.speaker.HomeSpeakerWood;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.MixerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.registry.ModTags;
import com.ravecraft.mod.registry.RaveBlocks;
import net.fabricmc.fabric.api.recipe.v1.ingredient.DefaultCustomIngredients;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.CustomCraftingRecipeBuilder;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.DyeRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

/** What is crafted at the table: the components, the speakers, their stands and cable, the machines and molds. */
final class TableRecipes extends KeyedRecipes {
	private static final int CONNECTORS_PER_INGOT = 4;
	private static final int GRILLES = 4;
	private static final int CABLES = 2;
	private static final int TRUSSES = 2;
	private static final int HEATSINKS = 2;

	TableRecipes(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements) {
		super(recipes, advancements);
	}

	@Override
	public void buildRecipes() {
		speakers();
		components();
		machineCrafts();
	}

	/** The speakers, from components (spec 6.1). Both are dyeable. */
	private void speakers() {
		shapedCraft(RecipeCategory.REDSTONE, ModBlocks.PORTABLE_SPEAKER, "DBS",
				new Key[] {key(ModItems.SPEAKER_DRIVER), key(ModItems.PLASTIC_CASING), key(ModItems.SIMPLE_CIRCUIT)},
				"DBD", " S ");
		// Dyeable like leather armour: the speaker plus any dyes, colours mixed, other components kept.
		dyedItem(ModBlocks.PORTABLE_SPEAKER.asItem(), "portable_speaker_dye");
		// The portable speaker is consumed with its queue (no component transfer).
		shapedCraft(RecipeCategory.REDSTONE, ModBlocks.PARTY_SPEAKER, "IWBPA", new Key[] {iron(),
				key(ModItems.WOOFER), key(ModItems.PLASTIC_CASING), key(ModBlocks.PORTABLE_SPEAKER),
				key(ModItems.AMPLIFIER_BOARD)}, "IWI", "BPB", "IAI");
		dyedItem(ModBlocks.PARTY_SPEAKER.asItem(), "party_speaker_dye");
		linkedSpeakers();
	}

	/** The media player, the amplifiers, the tops, the subs, their grille, the stands and the cable (linked speakers spec 12.2). */
	private void linkedSpeakers() {
		Key sheet = key(ModItems.PLASTIC_SHEET);
		Key bars = key(ConventionalItemTags.IRON_BARS, Items.IRON_BARS);
		shapedCraft(RecipeCategory.MISC, ModItems.SPEAKER_GRILLE, GRILLES, "SXC",
				new Key[] {sheet, bars, copper()}, "SXS", "XCX", "SXS");
		dyedItem(ModItems.SPEAKER_GRILLE, "speaker_grille_dye");
		shapedCraft(RecipeCategory.REDSTONE, ModBlocks.MEDIA_PLAYER, "IscUfP", new Key[] {iron(),
				key(ModItems.DISPLAY_SCREEN), key(ModItems.SIMPLE_CIRCUIT), key(ModItems.CHIP),
				key(ModItems.FEMALE_CONNECTOR), key(ModItems.PLASTIC_CASING)}, "IsI", "cUc", "fPf");
		amplifiers(sheet);
		top(ModBlocks.RUBBER_TOP, sheet);
		top(ModBlocks.MOLDED_TOP, key(ModItems.PLASTIC_CASING));
		sub(ModBlocks.RUBBER_SUB, sheet);
		sub(ModBlocks.MOLDED_SUB, key(ModItems.PLASTIC_CASING));
		homeSpeakers();
		lineArray();
		raveWall();
		ModBlocks.linkedSpeakers().forEach(this::dyedSpeaker);
		shapedCraft(RecipeCategory.DECORATIONS, ModBlocks.SPEAKER_TRIPOD, 1, "SIC", new Key[] {sheet, iron(), copper()},
				" S ", "ICI", "I I");
		shapedCraft(RecipeCategory.DECORATIONS, ModBlocks.SPEAKER_TRUSS, TRUSSES, "IX",
				new Key[] {iron(), bars}, "IXI", "X X", "IXI");
		shapedCraft(RecipeCategory.MISC, ModItems.AUDIO_CABLE, CABLES, "tkw", new Key[] {key(ModItems.CABLE_SHEATH),
				key(ModItems.MALE_CONNECTOR), key(ModItems.COPPER_WIRE)}, " t ", "kwk");
		dyedItem(ModItems.AUDIO_CABLE, "audio_cable_dye");
	}

	/**
	 * The bookshelf speakers, the towers and the home subs, of each wood. Every speaker's grid reads like its front:
	 * the drivers down the middle column as they sit on the cabinet, the grille on the left, the amplifier on the
	 * right and the rear connector in the bottom right corner.
	 */
	private void homeSpeakers() {
		Key grille = key(ModItems.SPEAKER_GRILLE);
		for (HomeSpeakerWood wood : HomeSpeakerWood.values()) {
			Key planks = key(planks(wood));
			shapedCraft(RecipeCategory.REDSTONE, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, wood), "PGhAsf",
					new Key[] {planks, grille, key(ModItems.HORN_DRIVER), key(ModItems.AMPLIFIER_BOARD),
							key(ModItems.SPEAKER_DRIVER), key(ModItems.FEMALE_CONNECTOR)}, "PhP", "GsA", "PPf");
			shapedCraft(RecipeCategory.REDSTONE, HomeSpeakerBlocks.of(SpeakerKind.TOWER, wood), "PGWAhf",
					new Key[] {planks, grille, key(ModItems.WOOFER), key(ModItems.AMPLIFIER_BOARD),
							key(ModItems.HORN_DRIVER), key(ModItems.FEMALE_CONNECTOR)}, "PhP", "GWA", "PWf");
			shapedCraft(RecipeCategory.REDSTONE, HomeSpeakerBlocks.of(SpeakerKind.HOME_SUB, wood), "PGzAf",
					new Key[] {planks, grille, key(ModItems.LARGE_WOOFER), key(ModItems.AMPLIFIER_BOARD),
							key(ModItems.FEMALE_CONNECTOR)}, "PPP", "GzA", "PPf");
		}
	}

	/** The planks the speakers of a wood are built from: every vanilla wood names them {@code <wood>_planks}. */
	private static Item planks(HomeSpeakerWood wood) {
		return BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(wood.id() + "_planks"));
	}

	/**
	 * The two amplifiers, the touring one built on the compact one, the passive crossover of the tops and subs, the
	 * system processor and the two mixers.
	 */
	private void amplifiers(Key sheet) {
		Key board = key(ModItems.AMPLIFIER_BOARD);
		shapedCraft(RecipeCategory.REDSTONE, AmpBlocks.COMPACT, "fAIc", new Key[] {
				key(ModItems.FEMALE_CONNECTOR), board, iron(), key(ModItems.SIMPLE_CIRCUIT)}, "fAf", "IcI", "fAf");
		shapedCraft(RecipeCategory.REDSTONE, AmpBlocks.TOURING, "IAap", new Key[] {iron(), board,
				key(AmpBlocks.COMPACT), key(ModItems.CHIP)}, "IAI", "AaA", "IpI");
		shapedCraft(RecipeCategory.MISC, ModItems.PASSIVE_CROSSOVER, "WPB", new Key[] {key(ModItems.COPPER_WIRE),
				sheet, key(ModItems.CIRCUIT_BOARD)}, "WPW", " B ");
		shapedCraft(RecipeCategory.REDSTONE, MixerBlocks.ANALOG, "fBPSI", new Key[] {key(ModItems.FEMALE_CONNECTOR),
				key(ModItems.CIRCUIT_BOARD), sheet, key(ModItems.SIMPLE_CIRCUIT), iron()}, "fBf", "PSP", "III");
		shapedCraft(RecipeCategory.REDSTONE, MixerBlocks.DIGITAL, "fDpBI", new Key[] {key(ModItems.FEMALE_CONNECTOR),
				key(ModItems.DISPLAY_SCREEN), key(ModItems.CHIP), key(ModItems.CIRCUIT_BOARD), iron()}, "fDf", "pBp", "III");
		shapedCraft(RecipeCategory.REDSTONE, AmpBlocks.SYSTEM_PROCESSOR, "fDpBI", new Key[] {key(ModItems.FEMALE_CONNECTOR),
				key(ModItems.DISPLAY_SCREEN), key(ModItems.CHIP), key(ModItems.CIRCUIT_BOARD), iron()}, "fDf", "BpB", "fIf");
		festival(board);
	}

	/** The line splitter, the festival amp's heatsink and power stage, and the festival amp built on the touring one. */
	private void festival(Key board) {
		Key female = key(ModItems.FEMALE_CONNECTOR);
		shapedCraft(RecipeCategory.REDSTONE, AmpBlocks.LINE_SPLITTER, "fBI", new Key[] {female,
				key(ModItems.CIRCUIT_BOARD), iron()}, "fff", "fBf", "III");
		shapedCraft(RecipeCategory.MISC, ModItems.HEATSINK, HEATSINKS, "I", new Key[] {iron()}, "I I", " I ", "III");
		shapedCraft(RecipeCategory.MISC, ModItems.POWER_STAGE, "HApGW", new Key[] {key(ModItems.HEATSINK), board,
				key(ModItems.CHIP), key(ConventionalItemTags.GOLD_INGOTS, Items.GOLD_INGOT), key(ModItems.COPPER_WIRE)},
				"HAH", "pGp", "WWW");
		shapedCraft(RecipeCategory.REDSTONE, AmpBlocks.FESTIVAL, "IPtfD", new Key[] {iron(), key(ModItems.POWER_STAGE),
				key(AmpBlocks.TOURING), female, key(ModItems.DISPLAY_SCREEN)}, "IPI", "PtP", "fDf");
	}

	private void top(ItemLike top, Key body) {
		shapedCraft(RecipeCategory.REDSTONE, top, "SGhAWf", new Key[] {body, key(ModItems.SPEAKER_GRILLE),
				key(ModItems.HORN_DRIVER), key(ModItems.PASSIVE_CROSSOVER), key(ModItems.WOOFER),
				key(ModItems.FEMALE_CONNECTOR)}, "ShS", "GWA", "SSf");
	}

	private void sub(ItemLike sub, Key body) {
		shapedCraft(RecipeCategory.REDSTONE, sub, "SGAzf", new Key[] {body, key(ModItems.SPEAKER_GRILLE),
				key(ModItems.PASSIVE_CROSSOVER), key(ModItems.LARGE_WOOFER), key(ModItems.FEMALE_CONNECTOR)},
				"SSS", "GzA", "SSf");
	}

	/** The line array speaker, its festival sub, the bumper a column hangs from, its hoist and the remote. */
	private void lineArray() {
		Key casing = key(ModItems.PLASTIC_CASING);
		Key grille = key(ModItems.SPEAKER_GRILLE);
		Key crossover = key(ModItems.PASSIVE_CROSSOVER);
		Key female = key(ModItems.FEMALE_CONNECTOR);
		shapedCraft(RecipeCategory.REDSTONE, LineArrayBlocks.SPEAKER, "SdWGAf", new Key[] {casing,
				key(ModItems.LARGE_HORN_DRIVER), key(ModItems.WOOFER), grille, crossover, female}, "SdS", "WGW", "Adf");
		shapedCraft(RecipeCategory.REDSTONE, LineArrayBlocks.FESTIVAL_SUB, "SLGAf", new Key[] {casing,
				key(ModItems.LARGE_WOOFER), grille, crossover, female}, "SSS", "LGL", "ASf");
		Key chain = key(ConventionalItemTags.CHAINS, Items.IRON_CHAIN);
		shapedCraft(RecipeCategory.REDSTONE, LineArrayBlocks.BUMPER, "CI", new Key[] {chain, iron()}, "C C", "III");
		shapedCraft(RecipeCategory.REDSTONE, LineArrayBlocks.HOIST, "IMCR",
				new Key[] {iron(), key(ModItems.NEODYMIUM_MAGNET), chain, redstone()}, "IMI", "CRC", " C ");
		shapedCraft(RecipeCategory.MISC, ModItems.HOIST_REMOTE, "BRP", new Key[] {
				key(BlockItemTags.BUTTONS.item(), Items.STONE_BUTTON), redstone(), casing}, "B", "R", "P");
	}

	/** The rave sub, mid and high, from any wood: planks painted black on top, then the front, then the back. */
	private void raveWall() {
		Key planks = key(ItemTags.PLANKS, Items.OAK_PLANKS);
		Key black = key(ConventionalItemTags.BLACK_DYES, Items.DYE.pick(DyeColor.BLACK));
		Key grille = key(ModItems.SPEAKER_GRILLE);
		Key crossover = key(ModItems.PASSIVE_CROSSOVER);
		Key female = key(ModItems.FEMALE_CONNECTOR);
		shapedCraft(RecipeCategory.REDSTONE, RaveBlocks.SUB, "PDNzGAf", new Key[] {planks, black,
				key(ModItems.NEODYMIUM_MAGNET), key(ModItems.LARGE_WOOFER), grille, crossover, female}, "PDP", "NzN", "GAf");
		shapedCraft(RecipeCategory.REDSTONE, RaveBlocks.MID, "PDWGAf", new Key[] {planks, black,
				key(ModItems.WOOFER), grille, crossover, female}, "PDP", "WPW", "GAf");
		shapedCraft(RecipeCategory.REDSTONE, RaveBlocks.HIGH, "PDhLGAf", new Key[] {planks, black,
				key(ModItems.HORN_DRIVER), key(ModItems.LARGE_HORN_DRIVER), grille, crossover, female}, "PDP", "hLh", "GAf");
	}

	/** Dyes a top or a sub, which must have its grille unless it is a rave speaker, whose inside takes the dye too. */
	private void dyedSpeaker(Block speaker) {
		Ingredient dyeable = RaveBlocks.all().contains(speaker) ? Ingredient.of(speaker)
				: DefaultCustomIngredients.components(Ingredient.of(speaker),
						components -> components.set(ModDataComponents.GRILLE, true));
		CustomCraftingRecipeBuilder.customCrafting(RecipeCategory.MISC, (commonInfo, bookInfo) -> new DyeRecipe(
				commonInfo, bookInfo, dyeable, tag(ItemTags.DYES), new ItemStackTemplate(speaker.asItem())))
				.unlockedBy(getHasName(speaker), has(speaker))
				.group(getItemName(speaker) + "_dye")
				.save(output, ResourceKey.create(Registries.RECIPE, RaveCraft.id(getItemName(speaker) + "_dyed")));
	}

	/** The machines, the blank mold and the molds (spec 6.2). */
	private void machineCrafts() {
		shapedCraft(RecipeCategory.MISC, ModBlocks.COIL_WINDER, "ICR", new Key[] {iron(),
				copper(), redstone()}, "III", "CRC", "III");
		shapedCraft(RecipeCategory.MISC, ModBlocks.MAGNETIZER, "INCR", new Key[] {iron(),
				key(ModTags.Items.INGOTS_NEODYMIUM, ModItems.NEODYMIUM_INGOT),
				copper(), redstone()}, "INI", "CRC", "INI");
		shapedCraft(RecipeCategory.MISC, ModBlocks.ETCHER, "IGRA", new Key[] {iron(),
				key(ConventionalItemTags.GLASS_BLOCKS_COLORLESS, Items.GLASS), redstone(),
				key(ConventionalItemTags.AMETHYST_GEMS, Items.AMETHYST_SHARD)}, "IGI", "RAR", "III");
		shapedCraft(RecipeCategory.MISC, ModBlocks.EXTRUDER, "IPH",
				new Key[] {iron(), key(Items.PISTON), key(Items.BLAST_FURNACE)}, "IPI", "IHI", "III");
		shapedCraft(RecipeCategory.MISC, ModItems.BLANK_MOLD, "IK", new Key[] {iron(), key(Items.CLAY_BALL)},
				" I ", "IKI", " I ");
		mold(ModItems.SHEET_MOLD, key(Items.HEAVY_WEIGHTED_PRESSURE_PLATE));
		mold(ModItems.CASING_MOLD, key(ConventionalItemTags.STORAGE_BLOCKS_IRON, Items.IRON_BLOCK));
		mold(ModItems.MEMBRANE_MOLD, key(ModItems.MEMBRANE));
		mold(ModItems.BOARD_MOLD, key(ModItems.PLASTIC_SHEET));
		mold(ModItems.SHEATH_MOLD, key(ModItems.COPPER_WIRE));
	}

	/** The table-crafted components (spec 6.1). */
	private void components() {
		Key paper = key(Items.PAPER);
		shapelessCraft(ModItems.MEMBRANE, 2, paper, paper, key(ModItems.PLASTIC_SHEET));
		shapedCraft(RecipeCategory.MISC, ModItems.SPEAKER_DRIVER, "MIVG", new Key[] {key(ModItems.MEMBRANE),
				iron(), key(ModItems.VOICE_COIL), key(ModItems.IRON_MAGNET)}, " M ", "IVI", " G ");
		shapedCraft(RecipeCategory.MISC, ModItems.WOOFER, "MIVG", new Key[] {key(ModItems.REINFORCED_MEMBRANE),
				iron(), key(ModItems.VOICE_COIL), key(ModItems.NEODYMIUM_MAGNET)}, " M ", "IVI", " G ");
		Key wire = key(ModItems.COPPER_WIRE);
		shapelessCraft(ModItems.AMPLIFIER_BOARD, 1, key(ModItems.CHIP), key(ModItems.SIMPLE_CIRCUIT), wire, wire);
		shapelessCraft(ModItems.NETWORK_TESTER, 1, key(ModItems.PLASTIC_CASING), key(ModItems.DISPLAY_SCREEN),
				key(ModItems.SIMPLE_CIRCUIT), wire);
		linkedSpeakerParts();
	}

	/** What the linked speakers and their cables are made of (linked speakers spec 12.2). */
	private void linkedSpeakerParts() {
		Key magnet = key(ModItems.NEODYMIUM_MAGNET);
		shapedCraft(RecipeCategory.MISC, ModItems.LARGE_HORN_DRIVER, "NRIh", new Key[] {magnet,
				key(ModItems.REINFORCED_MEMBRANE), iron(), key(ModItems.HORN_DRIVER)}, "NRN", "IhI");
		shapedCraft(RecipeCategory.MISC, ModItems.HORN_DRIVER, "MIVN",
				new Key[] {key(ModItems.MEMBRANE), iron(), key(ModItems.VOICE_COIL), magnet}, " M ", "IVI", " N ");
		shapedCraft(RecipeCategory.MISC, ModItems.LARGE_WOOFER, "RIWN", new Key[] {
				key(ModItems.REINFORCED_MEMBRANE), iron(), key(ModItems.WOOFER), magnet}, " R ", "IWI", " N ");
		Key nugget = key(ConventionalItemTags.IRON_NUGGETS, Items.IRON_NUGGET);
		shapedCraft(RecipeCategory.MISC, ModItems.MALE_CONNECTOR, CONNECTORS_PER_INGOT, "nCt",
				new Key[] {nugget, copper(), key(ModItems.CABLE_SHEATH)}, "n", "C", "t");
		shapedCraft(RecipeCategory.MISC, ModItems.FEMALE_CONNECTOR, CONNECTORS_PER_INGOT, "nCS",
				new Key[] {nugget, copper(), key(ModItems.PLASTIC_SHEET)}, "nCn", " S ");
	}

	/** A mold: a blank mold and its shaping item, unlocked by either. */
	private void mold(ItemLike mold, Key shape) {
		shapelessCraft(mold, 1, key(ModItems.BLANK_MOLD), shape);
	}
}
