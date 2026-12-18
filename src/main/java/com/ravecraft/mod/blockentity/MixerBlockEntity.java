package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.mixer.AuxSeats;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.Scenes;
import com.ravecraft.mod.registry.ModBlockEntities;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.cable.MixerCodecs;
import com.ravecraft.mod.world.cable.SceneCodecs;
import java.util.List;
import java.util.Map;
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
import org.jspecify.annotations.Nullable;

/**
 * A mixer block: the cables plugged into it, its settings and its scenes, kept by its item. Its table and its Master come from its
 * neighbours.
 */
public class MixerBlockEntity extends BlockEntity implements CableDevice {
	private static final String SETTINGS_KEY = "settings";
	private static final String SEAT_KEY = "seat";
	private static final String SCENES_KEY = "scenes";
	private static final String LABELS_KEY = "scene_labels";
	private List<CableView> cables = List.of();
	/** Already its model's, as a client reads them before the block's data arrives. */
	private MixerSettings settings = MixerSettings.defaults(model());
	/** The Master settings were just handed over as the block was placed: its item's must not replace them. */
	private boolean masterHanded;
	/** Where the block sat when its sends were last numbered; none until its table is first worked out. */
	private AuxSeats.@Nullable Seat seat;
	/** The scenes of its table, while it is the Master; always empty on a client. */
	private Scenes scenes = Scenes.EMPTY;
	/** What a client received of them; null on the server. */
	private @Nullable List<Scenes.Label> labels;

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
		changed();
	}

	private void changed() {
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	/**
	 * Takes the Master settings and the scenes of the block that held the role.
	 *
	 * @param master the Master settings handed over
	 * @param handed the scenes handed over; when there are none, the block keeps its own
	 */
	public void takeMaster(MasterSettings master, Scenes handed) {
		if (!handed.none()) {
			scenes = handed;
		}
		apply(settings.withMaster(master));
		masterHanded = true;
	}

	/**
	 * The scenes of the block's table.
	 *
	 * @return them; none on a client, or on a block that is not the Master
	 */
	public Scenes scenes() {
		return scenes;
	}

	/**
	 * Changes the scenes, saves them and sends their names to the clients.
	 *
	 * @param value the new scenes
	 */
	public void setScenes(Scenes value) {
		scenes = value;
		changed();
	}

	/**
	 * What a window shows of the scenes.
	 *
	 * @return one label per memory
	 */
	public List<Scenes.Label> sceneLabels() {
		return labels == null ? scenes.labels() : labels;
	}

	/**
	 * Where the block sat when its sends were last numbered.
	 *
	 * @return its seat; none for a block whose table was never worked out
	 */
	public Optional<AuxSeats.Seat> seat() {
		return Optional.ofNullable(seat);
	}

	/**
	 * Moves the block to a new seat: what its voies, Aux and Matrices take from an Aux or an effect follows it. A block
	 * without a seat keeps them.
	 *
	 * @param at its new seat
	 * @param newIndex the new place of each block of its table, by its old seat
	 */
	public void reseat(AuxSeats.Seat at, Map<AuxSeats.Seat, Integer> newIndex) {
		AuxSeats.Seat old = seat;
		seat = at;
		if (old == null) {
			setChanged();
			return;
		}
		apply(AuxSeats.reseat(settings, old, newIndex, model()));
	}

	/**
	 * The model of the block.
	 *
	 * @return its model
	 */
	public MixerModel model() {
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
		output.storeNullable(SEAT_KEY, MixerCodecs.SEAT, seat);
		output.storeNullable(SCENES_KEY, SceneCodecs.SCENES, scenes.none() ? null : scenes);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		cables = CableDevice.received(input);
		settings = input.read(SETTINGS_KEY, MixerCodecs.SETTINGS).orElse(MixerSettings.DEFAULT).fit(model());
		seat = input.read(SEAT_KEY, MixerCodecs.SEAT).orElse(null);
		scenes = input.read(SCENES_KEY, SceneCodecs.SCENES).orElse(Scenes.EMPTY);
		labels = input.read(LABELS_KEY, SceneCodecs.LABELS).orElse(null);
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		MixerSettings carried = components.getOrDefault(ModDataComponents.MIXER_SETTINGS, MixerSettings.DEFAULT);
		settings = (masterHanded ? carried.withMaster(settings.master()) : carried).fit(model());
		masterHanded = false;
		if (scenes.none()) {
			scenes = components.getOrDefault(ModDataComponents.MIXER_SCENES, Scenes.EMPTY);
		}
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		components.set(ModDataComponents.MIXER_SETTINGS, settings);
		components.set(ModDataComponents.MIXER_SCENES, scenes.none() ? null : scenes);
	}

	@Override
	public void removeComponentsFromTag(ValueOutput output) {
		output.discard(SETTINGS_KEY);
		output.discard(SEAT_KEY);
		output.discard(SCENES_KEY);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = CableDevice.send(this, saveCustomOnly(registries));
		if (!scenes.none()) {
			// shortcut: the scenes are written, then left out, each time a fader of the Master block moves; write the rest
			// alone if servers feel it
			tag.remove(SCENES_KEY);
			tag.store(LABELS_KEY, SceneCodecs.LABELS, scenes.labels());
		}
		return tag;
	}
}
