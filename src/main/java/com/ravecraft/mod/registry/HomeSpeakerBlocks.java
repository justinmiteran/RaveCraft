package com.ravecraft.mod.registry;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.TowerSpeakerBlock;
import com.ravecraft.mod.core.speaker.HomeSpeakerWood;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.item.LinkedSpeakerItem;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The home speakers, one block per kind and wood, registered in the order of {@link HomeSpeakerWood#allBlockIds()}. */
public final class HomeSpeakerBlocks {
	private static final List<SpeakerKind> REGISTERED =
			List.of(SpeakerKind.BOOKSHELF, SpeakerKind.TOWER, SpeakerKind.HOME_SUB);
	private static final VoxelShape BOOKSHELF = Block.box(4, 0, 3.5, 12, 14, 13);
	private static final VoxelShape TOWER_LOWER = Block.box(4, 0, 4, 12, 16, 12.5);
	private static final VoxelShape TOWER_UPPER = Block.box(4, 0, 4, 12, 8, 12.5);
	private static final VoxelShape HOME_SUB = Block.box(2, 0, 2, 14, 13, 14.5);
	private static final Map<String, Block> BLOCKS = registerAll();

	private HomeSpeakerBlocks() {
	}

	/**
	 * The home speaker of a kind and a wood.
	 *
	 * @param kind the kind of speaker
	 * @param wood the wood of its cabinet
	 * @return its block
	 * @throws IllegalArgumentException if no such block is registered
	 */
	public static Block of(SpeakerKind kind, HomeSpeakerWood wood) {
		Block block = BLOCKS.get(wood.blockId(kind));
		if (block == null) {
			throw new IllegalArgumentException("No home speaker registered for " + kind);
		}
		return block;
	}

	/**
	 * Every home speaker block, the bookshelves, the towers then the subs, each in wood order.
	 *
	 * @return the immutable list of blocks
	 */
	public static List<Block> all() {
		return List.copyOf(BLOCKS.values());
	}

	private static Map<String, Block> registerAll() {
		Map<String, Block> blocks = new LinkedHashMap<>();
		for (SpeakerKind kind : REGISTERED) {
			for (HomeSpeakerWood wood : HomeSpeakerWood.values()) {
				blocks.put(wood.blockId(kind), register(kind, wood));
			}
		}
		return Collections.unmodifiableMap(blocks);
	}

	private static Block register(SpeakerKind kind, HomeSpeakerWood wood) {
		int color = wood.grilleColor();
		Function<BlockBehaviour.Properties, Block> block = switch (kind) {
			case TOWER -> p -> new TowerSpeakerBlock(p.pushReaction(PushReaction.POPPED), TOWER_LOWER, TOWER_UPPER,
					color);
			case BOOKSHELF -> p -> new LinkedSpeakerBlock(p, kind, BOOKSHELF, color);
			default -> p -> new LinkedSpeakerBlock(p, kind, HOME_SUB, color);
		};
		return BlockRegistrar.register(wood.blockId(kind), block, ModBlockProperties.homeSpeaker(),
				LinkedSpeakerItem::new,
				new Item.Properties().component(ModDataComponents.GRILLE, true));
	}

	/** Forces class loading, hence registration. */
	public static void init() {
	}
}
