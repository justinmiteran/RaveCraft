package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.block.AmpLed;
import com.ravecraft.mod.block.AmplifierBlock;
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
import com.ravecraft.mod.world.cable.AmpCodecs;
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
	private static final String TRIPS_KEY = "trips";
	private static final String LOAD_A_KEY = "load_a";
	private static final String LOAD_B_KEY = "load_b";

	private AmpSettings settings = AmpSettings.DEFAULT;
	private AmpTrips trips = AmpTrips.NONE;
	private ChannelLoad loadA = ChannelLoad.NONE;
	private ChannelLoad loadB = ChannelLoad.NONE;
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
	 * Sets this amplifier: its block shows them, its clients receive them and its cables carry them. Switching it from off
	 * to on resets its protection.
	 *
	 * @param value the new settings
	 */
	public void apply(AmpSettings value) {
		if (value.on() && !settings.on()) {
			trips = AmpTrips.NONE;
		}
		settings = value;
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

	/**
	 * Trips the protection of a channel: its speakers fall silent until the amplifier is switched off and on.
	 *
	 * @param channel 0 for channel A, 1 for channel B
	 */
	public void trip(int channel) {
		trips = trips.with(channel);
		changed();
	}

	/**
	 * What a channel is asked to deliver; a tripped channel is protected even before its load is computed.
	 *
	 * @param channel 0 for channel A, 1 for channel B
	 * @return its load
	 */
	public ChannelLoad load(int channel) {
		ChannelLoad load = channel == 0 ? loadA : loadB;
		return trips.channel(channel) && load.state() != LoadState.PROTECTED
				? PowerLoad.of(0, load.availableWatts(), true) : load;
	}

	/**
	 * Remembers what the channels are asked to deliver, and sends it to the clients when it changed. Memory only: the
	 * cables compute it again as they load.
	 *
	 * @param a the load of channel A
	 * @param b the load of channel B
	 */
	public void loads(ChannelLoad a, ChannelLoad b) {
		if (a.equals(loadA) && b.equals(loadB)) {
			return;
		}
		loadA = a;
		loadB = b;
		if (level instanceof ServerLevel server) {
			server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	/**
	 * {@code state} with the LEDs this amplifier shows.
	 *
	 * @param state its block's state
	 * @param signalA whether input A gets a playing signal
	 * @param signalB whether input B gets a playing signal
	 * @return the state to show
	 */
	public BlockState showingLeds(BlockState state, boolean signalA, boolean signalB) {
		return state.setValue(AmplifierBlock.LED_A, led(0, signalA)).setValue(AmplifierBlock.LED_B, led(1, signalB));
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

	private AmpModel model() {
		return getBlockState().getBlock() instanceof AmplifierBlock block ? block.model() : AmpModel.COMPACT;
	}

	@Override
	public List<CableView> cables() {
		return CableDevice.cables(this, cables);
	}

	/**
	 * The device a channel's output is cabled to.
	 *
	 * @param channel 0 for channel A, 1 for channel B
	 * @return the first device of its chain, empty when nothing is plugged in
	 */
	public Optional<DevicePos> fedBy(int channel) {
		return cables().stream().filter(cable -> !cable.loose() && cable.socket() == SocketPlan.AMPLIFIER.socket(Port.AMP_OUT, channel, Side.NONE))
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
		output.store(SETTINGS_KEY, CableCodecs.AMP_SETTINGS, settings);
		output.store(TRIPS_KEY, AmpCodecs.TRIPS, trips);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		settings = input.read(SETTINGS_KEY, CableCodecs.AMP_SETTINGS).orElse(AmpSettings.DEFAULT);
		trips = input.read(TRIPS_KEY, AmpCodecs.TRIPS).orElse(AmpTrips.NONE);
		loadA = input.read(LOAD_A_KEY, AmpCodecs.LOAD).orElse(ChannelLoad.NONE);
		loadB = input.read(LOAD_B_KEY, AmpCodecs.LOAD).orElse(ChannelLoad.NONE);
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
		tag.store(LOAD_A_KEY, AmpCodecs.LOAD, loadA);
		tag.store(LOAD_B_KEY, AmpCodecs.LOAD, loadB);
		return tag;
	}
}
