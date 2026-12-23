package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.block.AmpLed;
import com.ravecraft.mod.block.AmplifierBlock;
import com.ravecraft.mod.component.AmpCodecs;
import com.ravecraft.mod.core.amp.AmpLight;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.AmpTrips;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.amp.LoadState;
import com.ravecraft.mod.core.amp.PowerLoad;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.registry.ModBlockEntities;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.CableNetwork;
import com.ravecraft.mod.world.cable.CableView;
import com.ravecraft.mod.world.cable.PlacedAmplifier;
import java.util.Collections;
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
public class AmplifierBlockEntity extends BlockEntity implements CableDevice, PlacedAmplifier {
	private static final String SETTINGS_KEY = "settings";
	private static final String TRIPS_KEY = "trips";
	/** The key of each channel's load, A to D, as sent to the clients. */
	private static final List<String> LOAD_KEYS = List.of("load_a", "load_b", "load_c", "load_d");

	private AmpSettings settings = AmpSettings.DEFAULT;
	private AmpTrips trips = AmpTrips.NONE;
	private List<ChannelLoad> loads;
	private List<CableView> cables = List.of();

	/**
	 * A freshly placed amplifier.
	 *
	 * @param pos where the block stands
	 * @param state the block's state
	 */
	public AmplifierBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.AMPLIFIER, pos, state);
		loads = Collections.nCopies(channels(), ChannelLoad.NONE);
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
	 * Sets this amplifier: its block shows them, its clients receive them and its cables carry them. Switching it from off
	 * to on resets its protection. The pairs and channels its model lacks are dropped.
	 *
	 * @param value the new settings
	 */
	public void apply(AmpSettings value) {
		if (value.on() && !settings.on()) {
			trips = AmpTrips.NONE;
		}
		settings = value.within(model());
		changed();
	}

	/**
	 * Which channels tripped their protection.
	 *
	 * @return its trips
	 */
	public AmpTrips trips() {
		return trips;
	}

	@Override
	public void trip(int channel) {
		trips = trips.with(channel);
		changed();
	}

	@Override
	public ChannelLoad load(int channel) {
		ChannelLoad load = channel < loads.size() ? loads.get(channel) : ChannelLoad.NONE;
		return trips.channel(channel) && load.state() != LoadState.PROTECTED
				? PowerLoad.of(0, load.availableWatts(), true) : load;
	}

	@Override
	public int channels() {
		return model().channels();
	}

	@Override
	public void loads(List<ChannelLoad> value) {
		if (value.equals(loads)) {
			return;
		}
		loads = List.copyOf(value);
		if (level instanceof ServerLevel server) {
			server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public BlockState showingLeds(BlockState state, boolean[] signal) {
		SocketPlan plan = SocketPlan.amplifier(channels());
		BlockState shown = state;
		for (int channel = 0; channel < channels(); channel++) {
			int input = plan.socket(Port.AMP_IN, channel, Side.NONE);
			shown = AmplifierBlock.withLed(shown, channel, led(channel, input < signal.length && signal[input]));
		}
		return shown;
	}

	private AmpLed led(int channel, boolean signal) {
		return AmpLed.of(AmpLight.of(settings.on(), trips, channel, load(channel).state(), signal));
	}

	/** Saves the settings and trips, shows them on the block, sends them to the clients and to the cables. */
	private void changed() {
		setChanged();
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		BlockState shown = AmplifierBlock.showing(getBlockState(), settings);
		if (shown != getBlockState()) {
			server.setBlock(worldPosition, shown, Block.UPDATE_CLIENTS);
		}
		server.sendBlockUpdated(worldPosition, shown, shown, Block.UPDATE_CLIENTS);
		device().ifPresent(device -> CableNetwork.get(server).devices().updated(worldPosition, device));
	}

	/**
	 * Its model, read from its block.
	 *
	 * @return the model; compact if the block is gone
	 */
	public AmpModel model() {
		return getBlockState().getBlock() instanceof AmplifierBlock block ? block.model() : AmpModel.COMPACT;
	}

	@Override
	public List<CableView> cables() {
		return CableDevice.cables(this, cables);
	}

	/**
	 * The device a channel's output is cabled to.
	 *
	 * @param channel 0 for channel A to 3 for D
	 * @return the first device of its chain, empty when nothing is plugged in
	 */
	public Optional<DevicePos> fedBy(int channel) {
		return cables().stream().filter(cable -> !cable.loose() && cable.socket() == SocketPlan.amplifier(channels()).socket(Port.AMP_OUT, channel, Side.NONE))
				.map(CableView::otherEnd).findFirst();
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
				CableDevice.facing(getBlockState().getValue(AmplifierBlock.FACING)), settings, trips));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store(SETTINGS_KEY, AmpCodecs.SETTINGS, settings);
		output.store(TRIPS_KEY, AmpCodecs.TRIPS, trips);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		settings = input.read(SETTINGS_KEY, AmpCodecs.SETTINGS).orElse(AmpSettings.DEFAULT);
		trips = input.read(TRIPS_KEY, AmpCodecs.TRIPS).orElse(AmpTrips.NONE);
		loads = LOAD_KEYS.subList(0, channels()).stream()
				.map(key -> input.read(key, AmpCodecs.LOAD).orElse(ChannelLoad.NONE)).toList();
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
		output.discard(TRIPS_KEY);
	}

	/** The client needs the settings and loads for the screen and the cables to draw them. */
	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = CableDevice.send(this, saveCustomOnly(registries));
		for (int channel = 0; channel < loads.size(); channel++) {
			tag.store(LOAD_KEYS.get(channel), AmpCodecs.LOAD, loads.get(channel));
		}
		return tag;
	}
}
