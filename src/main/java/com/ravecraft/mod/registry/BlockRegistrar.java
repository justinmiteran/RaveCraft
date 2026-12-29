package com.ravecraft.mod.registry;

import com.ravecraft.mod.RaveCraft;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Registers a block and its item under the same id, for {@link ModBlocks}. */
final class BlockRegistrar {
	private BlockRegistrar() {
	}

	/** Registers stairs shaped after {@code base}. */
	static Block stairs(String name, Block base, BlockBehaviour.Properties properties) {
		return registerSimple(name, p -> new StairBlock(base.defaultBlockState(), p), properties);
	}

	/** Registers a block with a plain {@link BlockItem}. */
	static Block registerSimple(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties) {
		return register(name, factory, properties, BlockItem::new, new Item.Properties());
	}

	/** Registers a block and the item {@code itemFactory} makes for it, both under the same id. */
	static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties, BiFunction<Block, Item.Properties, Item> itemFactory,
			Item.Properties baseItemProperties) {
		Block block = withoutItem(name, factory, properties);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, RaveCraft.id(name));
		Item.Properties itemProperties = baseItemProperties.setId(itemKey).useBlockDescriptionPrefix();
		Registry.register(BuiltInRegistries.ITEM, itemKey, itemFactory.apply(block, itemProperties));
		return block;
	}

	/** Registers a block that has no item, since only another block places it. */
	static Block withoutItem(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, RaveCraft.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}
}
