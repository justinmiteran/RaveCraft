package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.block.AmplifierBlock;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.registry.ModBlockEntities;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.cable.CableCodecs;
import com.ravecraft.mod.world.cable.CableNetwork;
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

/** A placed amplifier: its settings, kept by its item, and the cables plugged into it. */
public class AmplifierBlockEntity extends BlockEntity implements CableDevice {
	private static final String SETTINGS_KEY = "settings";

	private AmpSettings settings = AmpSettings.DEFAULT;
	private List<CableView> cables = List.of();

	/**
	 * A freshly placed amplifier.
	 *
	 * @param pos where the block stands
	 * @param state the block's state
	 */
	public AmplifierBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.AMPLIFIER, pos, state);
	}

	/**
	 * What is set on this amplifier.
	 *
	 * @return its settings
	 */
	public AmpSettings settings() {
		return settings;
	}

	/**
	 * Sets this amplifier: its block shows them, its clients receive them and its cables carry them.
	 *
	 * @param value the new settings
	 */
	public void apply(AmpSettings value) {
		settings = value;
		setChanged();
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		BlockState shown = AmplifierBlock.showing(getBlockState(), value);
		if (shown != getBlockState()) {
			server.setBlock(worldPosition, shown, Block.UPDATE_CLIENTS);
		}
		server.sendBlockUpdated(worldPosition, shown, shown, Block.UPDATE_CLIENTS);
		device().ifPresent(device -> CableNetwork.get(server).devices().updated(worldPosition, device));
	}

	private AmpModel model() {
		return getBlockState().getBlock() instanceof AmplifierBlock block ? block.model() : AmpModel.COMPACT;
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
		return Optional.of(Device.amplifier(model(),
				CableDevice.facing(getBlockState().getValue(AmplifierBlock.FACING)), settings));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store(SETTINGS_KEY, CableCodecs.AMP_SETTINGS, settings);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		settings = input.read(SETTINGS_KEY, CableCodecs.AMP_SETTINGS).orElse(AmpSettings.DEFAULT);
		cables = CableDevice.received(input);
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		settings = components.getOrDefault(ModDataComponents.AMP_SETTINGS, AmpSettings.DEFAULT);
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		components.set(ModDataComponents.AMP_SETTINGS, settings);
	}

	@Override
	public void removeComponentsFromTag(ValueOutput output) {
		output.discard(SETTINGS_KEY);
	}

	/** The client needs the settings for the screen and the cables to draw them. */
	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return CableDevice.send(this, saveCustomOnly(registries));
	}
}
