package com.ravecraft.mod.client.render;

import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.core.world.Countdown;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws the blocks around a linked speaker again a moment after it appears. A tripod moves its speaker with several
 * block changes at once, and the game rebuilds the section's image for each; now and then an older rebuild lands last
 * and leaves the speaker drawn where it was. One more rebuild, once the changes have settled, puts it right.
 */
public final class SpeakerMeshRefresh {
	/** How long after a speaker appears its blocks are drawn again, in ticks. */
	private static final int DELAY_TICKS = 10;
	private static final Countdown<BlockPos> WAITING = new Countdown<>();

	private SpeakerMeshRefresh() {
	}

	/** Watches the linked speakers that appear and draws their blocks again once the delay is over. */
	public static void register() {
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> {
			if (blockEntity instanceof LinkedSpeakerBlockEntity) {
				WAITING.start(blockEntity.getBlockPos().immutable(), DELAY_TICKS);
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> refresh(client.level));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> WAITING.clear());
	}

	private static void refresh(ClientLevel level) {
		for (BlockPos pos : WAITING.tick()) {
			if (level != null) {
				BlockState state = level.getBlockState(pos);
				level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
			}
		}
	}
}
