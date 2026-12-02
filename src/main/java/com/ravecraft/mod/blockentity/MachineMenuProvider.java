package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.menu.MachineMenu;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * Opens the {@link MachineMenu} of a machine, titled with its block's name; the client side finds the machine from the
 * position sent with it.
 *
 * @param machine the machine
 */
record MachineMenuProvider(MachineBlockEntity machine) implements ExtendedMenuProvider<BlockPos> {
	@Override
	public Component getDisplayName() {
		return machine.getBlockState().getBlock().getName();
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new MachineMenu(id, inventory, machine);
	}

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return machine.getBlockPos();
	}
}
