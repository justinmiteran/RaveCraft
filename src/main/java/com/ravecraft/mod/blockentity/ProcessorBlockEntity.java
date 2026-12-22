package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.block.ProcessorBlock;
import com.ravecraft.mod.component.ProcessorCodecs;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.registry.ModBlockEntities;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.CableNetwork;
import com.ravecraft.mod.world.cable.CableView;
import com.ravecraft.mod.world.cable.PlacedProcessor;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A placed system processor: its settings, kept by its item, and the cables plugged into it. */
public class ProcessorBlockEntity extends BlockEntity implements CableDevice, PlacedProcessor {
	private static final String SETTINGS_KEY = "settings";

	private ProcessorSettings settings = ProcessorSettings.DEFAULT;
	private List<CableView> cables = List.of();

	/**
	 * A freshly placed processor.
	 *
	 * @param pos where the block stands
	 * @param state the block's state
	 */
	public ProcessorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.PROCESSOR, pos, state);
	}

	@Override
	public ProcessorSettings settings() {
		return settings;
	}

	/**
	 * Sets this processor: it saves them, its clients receive them and its cables carry them.
	 *
	 * @param value the new settings
	 */
	public void apply(ProcessorSettings value) {
		settings = value;
		setChanged();
		if (level instanceof ServerLevel server) {
			server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
			device().ifPresent(device -> CableNetwork.get(server).devices().updated(worldPosition, device));
		}
	}

	@Override
	public List<CableView> cables() {
		return CableDevice.cables(this, cables);
	}

	/** Its cables drop. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		CableDevice.removed(this);
	}

	@Override
	public Optional<Device> device() {
		return Optional.of(Device.processor(CableDevice.facing(getBlockState().getValue(ProcessorBlock.FACING)),
				settings));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store(SETTINGS_KEY, ProcessorCodecs.SETTINGS, settings);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		settings = input.read(SETTINGS_KEY, ProcessorCodecs.SETTINGS).orElse(ProcessorSettings.DEFAULT);
		cables = CableDevice.received(input);
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		settings = components.getOrDefault(ModDataComponents.PROCESSOR_SETTINGS, ProcessorSettings.DEFAULT);
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		components.set(ModDataComponents.PROCESSOR_SETTINGS, settings);
	}

	@Override
	public void removeComponentsFromTag(ValueOutput output) {
		output.discard(SETTINGS_KEY);
	}

	/** The client needs the settings for the screen, and the cables to draw them. */
	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return CableDevice.send(this, saveCustomOnly(registries));
	}
}
