package com.ravecraft.mod.item;

import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.audio.SpeakerHosts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

/** The media player as an item: it keeps its queue, but neither plays nor opens its screen until it is placed. */
public class MediaPlayerItem extends BlockItem {
	/**
	 * The item that places {@code block}.
	 *
	 * @param block the block placed
	 * @param properties the item's properties
	 */
	public MediaPlayerItem(Block block, Properties properties) {
		super(block, properties);
	}

	/** Destroyed on the ground: forgets what it played. */
	@Override
	public void onDestroyed(ItemEntity itemEntity) {
		super.onDestroyed(itemEntity);
		SpeakerData data = itemEntity.getItem().get(ModDataComponents.SPEAKER);
		if (data != null && itemEntity.level() instanceof ServerLevel level) {
			SpeakerHosts.of(level.getServer()).destroyed(data.id());
		}
	}
}
