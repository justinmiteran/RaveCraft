package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Wires the cables of each level to the game: what changed is applied at the end of the tick, and devices are checked
 * as their chunks and block entities load and unload.
 */
public final class CableEvents {
	private CableEvents() {
	}

	/** Follows the devices as they load, unload and change. */
	public static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(CableEvents::flush);
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) ->
				CableNetwork.get(level).chunks().chunkLoaded(chunk.getPos()));
		ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) ->
				CableNetwork.get(level).chunks().chunkUnloaded(chunk.getPos()));
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register(CableEvents::seen);
		ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register(CableEvents::seen);
	}

	private static void seen(BlockEntity blockEntity, ServerLevel level) {
		if (blockEntity instanceof CableDevice device && device.device().isPresent()) {
			CableNetwork.get(level).changes().mark(CableDevice.pos(blockEntity.getBlockPos()));
		}
	}

	private static void flush(ServerLevel level) {
		CableNetwork network = CableNetwork.get(level);
		network.changes().flush(network, level, id -> CableSystemChanged.EVENT.invoker().changed(level, id));
	}
}
