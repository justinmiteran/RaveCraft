package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.MixerModel;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.registry.ModBlockEntities;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.cable.MixerCodecs;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A mixer block: the cables plugged into it and its settings, kept by its item. Its table and its Master come from its
 * neighbours.
 */
public class MixerBlockEntity extends BlockEntity implements CableDevice {
	private static final String SETTINGS_KEY = "settings";
	private List<CableView> cables = List.of();
	private MixerSettings settings = MixerSettings.DEFAULT;
	/** The Master settings were just handed over as the block was placed: its item's must not replace them. */
	private boolean masterHanded;

	/**
	 * A mixer block's entity.
	 *
	 * @param pos the block
	 * @param state its state
	 */
	public MixerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.MIXER, pos, state);
	}

	/**
	 * What is set on this block.
	 *
	 * @return its settings
	 */
	public MixerSettings settings() {
		return settings;
	}

	/**
	 * Changes the settings, saves them and sends them to the clients.
	 *
	 * @param value the new settings, fitted to the block's model
	 */
	public void apply(MixerSettings value) {
		settings = value.fit(model());
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	/**
	 * Takes the Master settings of the block that held the role.
	 *
	 * @param master the Master settings handed over
	 */
	public void takeMaster(MasterSettings master) {
		apply(settings.withMaster(master));
		masterHanded = true;
	}

	private MixerModel model() {
		return getBlockState().getBlock() instanceof MixerBlock block ? block.model() : MixerModel.ANALOG;
	}

	@Override
	public List<CableView> cables() {
		return CableDevice.cables(this, cables);
	}

	@Override
	public Optional<Device> device() {
		return Optional.of(Device.mixer(model(), CableDevice.facing(getBlockState().getValue(MixerBlock.FACING))));
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		CableDevice.removed(this);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store(SETTINGS_KEY, MixerCodecs.SETTINGS, settings);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		cables = CableDevice.received(input);
		settings = input.read(SETTINGS_KEY, MixerCodecs.SETTINGS).orElse(MixerSettings.DEFAULT).fit(model());
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		MixerSettings carried = components.getOrDefault(ModDataComponents.MIXER_SETTINGS, MixerSettings.DEFAULT);
		settings = (masterHanded ? carried.withMaster(settings.master()) : carried).fit(model());
		masterHanded = false;
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		components.set(ModDataComponents.MIXER_SETTINGS, settings);
	}

	@Override
	public void removeComponentsFromTag(ValueOutput output) {
		output.discard(SETTINGS_KEY);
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
