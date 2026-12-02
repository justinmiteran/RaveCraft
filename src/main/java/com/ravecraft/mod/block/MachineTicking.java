package com.ravecraft.mod.block;

import com.ravecraft.mod.blockentity.MachineBlockEntity;
import com.ravecraft.mod.registry.ModBlockEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jspecify.annotations.Nullable;

/** What ticks a machine: its work on the server, its loop sound on the client ({@link MachineSounds}). */
final class MachineTicking {
	private static final BlockEntityTicker<MachineBlockEntity> SERVER = MachineBlockEntity::serverTick;
	private static final BlockEntityTicker<MachineBlockEntity> CLIENT = MachineSounds::clientTick;

	private MachineTicking() {
	}

	/** The ticker of a machine block entity on this side, none for another type (as {@code createTickerHelper}). */
	@SuppressWarnings("unchecked")
	static <T extends BlockEntity> @Nullable BlockEntityTicker<T> ticker(Level level, BlockEntityType<T> type) {
		if (type != ModBlockEntities.MACHINE) {
			return null;
		}
		return (BlockEntityTicker<T>) (level instanceof ServerLevel ? SERVER : CLIENT);
	}
}
