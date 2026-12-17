package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.MixerModel;
import com.ravecraft.mod.registry.ModBlockEntities;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;

/** A mixer block: the cables plugged into it. Its table and its Master come from its neighbours. */
public class MixerBlockEntity extends BlockEntity implements CableDevice {
	private List<CableView> cables = List.of();

	/**
	 * A mixer block's entity.
	 *
	 * @param pos the block
	 * @param state its state
	 */
	public MixerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.MIXER, pos, state);
	}

	@Override
	public List<CableView> cables() {
		return CableDevice.cables(this, cables);
	}

	@Override
	public Optional<Device> device() {
		MixerModel model = getBlockState().getBlock() instanceof MixerBlock block ? block.model() : MixerModel.ANALOG;
		return Optional.of(Device.mixer(model, CableDevice.facing(getBlockState().getValue(MixerBlock.FACING))));
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		CableDevice.removed(this);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		cables = CableDevice.received(input);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return CableDevice.send(this, saveCustomOnly(registries));
	}
}
