package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.block.SplitterBlock;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.signal.SplitterLeds;
import com.ravecraft.mod.registry.ModBlockEntities;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.CableView;
import com.ravecraft.mod.world.cable.PlacedSplitter;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;

/** A placed line splitter: no setting, only the cables plugged into it. */
public class SplitterBlockEntity extends BlockEntity implements CableDevice, PlacedSplitter {
	private List<CableView> cables = List.of();

	/**
	 * A freshly placed splitter.
	 *
	 * @param pos where the block stands
	 * @param state the block's state
	 */
	public SplitterBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SPLITTER, pos, state);
	}

	@Override
	public List<CableView> cables() {
		return CableDevice.cables(this, cables);
	}

	@Override
	public BlockState showingLeds(BlockState state, SplitterLeds leds) {
		return SplitterBlock.showing(state, leds);
	}

	/** Its cables drop. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		CableDevice.removed(this);
	}

	@Override
	public Optional<Device> device() {
		return Optional.of(Device.splitter(CableDevice.facing(getBlockState().getValue(SplitterBlock.FACING))));
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		cables = CableDevice.received(input);
	}

	/** The client needs the cables to draw them. */
	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return CableDevice.send(this, saveCustomOnly(registries));
	}
}
