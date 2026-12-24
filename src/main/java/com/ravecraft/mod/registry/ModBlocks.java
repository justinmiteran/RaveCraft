package com.ravecraft.mod.registry;

import com.ravecraft.mod.block.CoilWinderBlock;
import com.ravecraft.mod.block.EtcherBlock;
import com.ravecraft.mod.block.ExtruderBlock;
import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.MagnetizerBlock;
import com.ravecraft.mod.block.MediaPlayerBlock;
import com.ravecraft.mod.block.PartySpeakerBlock;
import com.ravecraft.mod.block.PortableSpeakerBlock;
import com.ravecraft.mod.block.TripodBlock;
import com.ravecraft.mod.block.TrussBlock;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.item.LinkedSpeakerItem;
import com.ravecraft.mod.item.MediaPlayerItem;
import com.ravecraft.mod.item.SpeakerItem;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Blocks and their block items. */
public final class ModBlocks {
	public static final Block PORTABLE_SPEAKER = BlockRegistrar.register("portable_speaker", PortableSpeakerBlock::new,
			ModBlockProperties.speaker(),
			SpeakerItem::new, new Item.Properties().stacksTo(1));
	public static final Block PARTY_SPEAKER = BlockRegistrar.register("party_speaker", PartySpeakerBlock::new,
			ModBlockProperties.speaker(),
			SpeakerItem::new, ModBlockProperties.wornOnBack());

	public static final Block MEDIA_PLAYER = BlockRegistrar.register("media_player", MediaPlayerBlock::new,
			ModBlockProperties.speaker(),
			MediaPlayerItem::new, new Item.Properties().stacksTo(1));

	public static final Block RUBBER_TOP = linkedSpeaker("rubber_top", SpeakerKind.RUBBER_TOP,
			Shapes.or(Block.box(2, 0, 3, 14, 16, 14), Block.box(2, 0, 2, 14, 16, 3)));
	public static final Block MOLDED_TOP = linkedSpeaker("molded_top", SpeakerKind.MOLDED_TOP,
			Block.box(1, 0, 2, 15, 16, 14));
	public static final Block RUBBER_SUB = linkedSpeaker("rubber_sub", SpeakerKind.RUBBER_SUB, Shapes.block());
	public static final Block MOLDED_SUB = linkedSpeaker("molded_sub", SpeakerKind.MOLDED_SUB,
			Block.box(0, 0, 1, 16, 16, 16));
	public static final Block SPEAKER_TRIPOD = BlockRegistrar.registerSimple("speaker_tripod", TripodBlock::new,
			ModBlockProperties.tripod());
	public static final Block SPEAKER_TRUSS = BlockRegistrar.registerSimple("speaker_truss", TrussBlock::new,
			ModBlockProperties.truss());

	public static final Block OIL_SHALE = BlockRegistrar.registerSimple("oil_shale",
			p -> new DropExperienceBlock(ModBlockProperties.OIL_SHALE_XP, p), ModBlockProperties.oilShale());
	public static final Block DEEPSLATE_NEODYMIUM_ORE = BlockRegistrar.registerSimple("deepslate_neodymium_ore",
			p -> new DropExperienceBlock(ModBlockProperties.NEODYMIUM_ORE_XP, p), ModBlockProperties.deepslateOre());

	public static final Block SHALE = BlockRegistrar.registerSimple("shale", Block::new, ModBlockProperties.shale());
	public static final Block SHALE_STAIRS = BlockRegistrar.stairs("shale_stairs", SHALE, ModBlockProperties.shale());
	public static final Block SHALE_SLAB = BlockRegistrar.registerSimple("shale_slab", SlabBlock::new,
			ModBlockProperties.shale());
	public static final Block SHALE_WALL = BlockRegistrar.registerSimple("shale_wall", WallBlock::new,
			ModBlockProperties.shale().forceSolidOn());
	public static final Block POLISHED_SHALE = BlockRegistrar.registerSimple("polished_shale", Block::new,
			ModBlockProperties.polishedShale());
	public static final Block POLISHED_SHALE_STAIRS = BlockRegistrar.stairs("polished_shale_stairs", POLISHED_SHALE,
			ModBlockProperties.polishedShale());
	public static final Block POLISHED_SHALE_SLAB = BlockRegistrar.registerSimple("polished_shale_slab", SlabBlock::new,
			ModBlockProperties.polishedShale());
	public static final Block POLISHED_SHALE_WALL = BlockRegistrar.registerSimple("polished_shale_wall", WallBlock::new,
			ModBlockProperties.polishedShale().forceSolidOn());
	public static final Block SHALE_BRICKS = BlockRegistrar.registerSimple("shale_bricks", Block::new,
			ModBlockProperties.shaleBricks());
	public static final Block SHALE_BRICK_STAIRS = BlockRegistrar.stairs("shale_brick_stairs", SHALE_BRICKS,
			ModBlockProperties.shaleBricks());
	public static final Block SHALE_BRICK_SLAB = BlockRegistrar.registerSimple("shale_brick_slab", SlabBlock::new,
			ModBlockProperties.shaleBricks());
	public static final Block SHALE_BRICK_WALL = BlockRegistrar.registerSimple("shale_brick_wall", WallBlock::new,
			ModBlockProperties.shaleBricks().forceSolidOn());
	public static final Block CHISELED_SHALE = BlockRegistrar.registerSimple("chiseled_shale", Block::new,
			ModBlockProperties.shaleBricks());

	public static final Block RAW_NEODYMIUM_BLOCK = BlockRegistrar.registerSimple("raw_neodymium_block", Block::new,
			ModBlockProperties.rawNeodymium());
	public static final Block NEODYMIUM_BLOCK = BlockRegistrar.registerSimple("neodymium_block", Block::new,
			ModBlockProperties.neodymium());
	public static final Block SILICON_BLOCK = BlockRegistrar.registerSimple("silicon_block", Block::new,
			ModBlockProperties.silicon());
	public static final Block COIL_WINDER = BlockRegistrar.registerSimple("coil_winder", CoilWinderBlock::new,
			ModBlockProperties.machine());
	public static final Block MAGNETIZER = BlockRegistrar.registerSimple("magnetizer", MagnetizerBlock::new,
			ModBlockProperties.machine());
	public static final Block ETCHER = BlockRegistrar.registerSimple("etcher", EtcherBlock::new,
			ModBlockProperties.machine());
	public static final Block EXTRUDER = BlockRegistrar.registerSimple("extruder", ExtruderBlock::new,
			ModBlockProperties.machine());

	private ModBlocks() {
	}

	/**
	 * Every speaker block with its own queue, whatever its kind, in creative tab order.
	 *
	 * @return the speaker blocks
	 */
	public static List<Block> speakers() {
		return List.of(PORTABLE_SPEAKER, PARTY_SPEAKER);
	}

	/**
	 * Every block with a queue, in creative tab order: the speakers, then the media player. The blocks the speaker
	 * block entity type covers.
	 *
	 * @return the blocks that play
	 */
	public static List<Block> sources() {
		return List.of(PORTABLE_SPEAKER, PARTY_SPEAKER, MEDIA_PLAYER);
	}


	/**
	 * The tops then the subs, the line array speaker, the festival sub, the rave speakers, then the home speakers:
	 * the blocks the linked speaker block entity type covers.
	 *
	 * @return the linked speaker blocks
	 */
	public static List<Block> linkedSpeakers() {
		return Stream.of(paSpeakers(), List.of(LineArrayBlocks.SPEAKER, LineArrayBlocks.FESTIVAL_SUB), RaveBlocks.all(),
				HomeSpeakerBlocks.all()).flatMap(List::stream).toList();
	}

	/**
	 * The PA tops then the PA subs.
	 *
	 * @return the four PA speaker blocks
	 */
	public static List<Block> paSpeakers() {
		return List.of(RUBBER_TOP, MOLDED_TOP, RUBBER_SUB, MOLDED_SUB);
	}

	/**
	 * Every machine block: the blocks the machine block entity type covers, in creative tab order.
	 *
	 * @return the machine blocks
	 */
	public static List<Block> machines() {
		return List.of(COIL_WINDER, MAGNETIZER, ETCHER, EXTRUDER);
	}

	/**
	 * The mod's ore blocks, in creative tab order.
	 *
	 * @return the ores
	 */
	public static List<Block> ores() {
		return List.of(OIL_SHALE, DEEPSLATE_NEODYMIUM_ORE);
	}

	/**
	 * The shale rock and its decorative derivatives, in creative tab order.
	 *
	 * @return the thirteen shale blocks
	 */
	public static List<Block> shaleFamily() {
		return List.of(SHALE, SHALE_STAIRS, SHALE_SLAB, SHALE_WALL, POLISHED_SHALE, POLISHED_SHALE_STAIRS,
				POLISHED_SHALE_SLAB, POLISHED_SHALE_WALL, SHALE_BRICKS, SHALE_BRICK_STAIRS, SHALE_BRICK_SLAB,
				SHALE_BRICK_WALL, CHISELED_SHALE);
	}

	/**
	 * The storage blocks (nine items each), in creative tab order: raw neodymium, neodymium, silicon.
	 *
	 * @return the storage blocks
	 */
	public static List<Block> storageBlocks() {
		return List.of(RAW_NEODYMIUM_BLOCK, NEODYMIUM_BLOCK, SILICON_BLOCK);
	}

	/** Registers a top or a sub, its grille on, outlined by {@code north} when it faces north. */
	private static Block linkedSpeaker(String name, SpeakerKind kind, VoxelShape north) {
		return BlockRegistrar.register(name, p -> new LinkedSpeakerBlock(p, kind, north),
				ModBlockProperties.speaker(), LinkedSpeakerItem::new,
				new Item.Properties().component(ModDataComponents.GRILLE, true));
	}

	/** Forces class loading, hence registration. */
	public static void init() {
	}
}
