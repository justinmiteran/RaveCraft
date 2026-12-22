package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.mixer.AuxSeats;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.Scenes;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;

/** A mixer block, as its table and its scenes set it. */
public interface PlacedMixer {
	/**
	 * Where it stands.
	 *
	 * @return its position
	 */
	BlockPos getBlockPos();

	/**
	 * What is set on this block.
	 *
	 * @return its settings
	 */
	MixerSettings settings();

	/**
	 * Changes the settings, saves them and sends them to the clients.
	 *
	 * @param value the new settings, fitted to the block's model
	 */
	void apply(MixerSettings value);

	/**
	 * Takes the Master settings and the scenes of the block that held the role.
	 *
	 * @param master the Master settings handed over
	 * @param handed the scenes handed over; when there are none, the block keeps its own
	 */
	void takeMaster(MasterSettings master, Scenes handed);

	/**
	 * The scenes of the block's table.
	 *
	 * @return them; none on a client, or on a block that is not the Master
	 */
	Scenes scenes();

	/**
	 * Changes the scenes, saves them and sends their names to the clients.
	 *
	 * @param value the new scenes
	 */
	void setScenes(Scenes value);

	/**
	 * Where the block sat when its sends were last numbered.
	 *
	 * @return its seat; none for a block whose table was never worked out
	 */
	Optional<AuxSeats.Seat> seat();

	/**
	 * Moves the block to a new seat: what its voies, Aux and Matrices take from an Aux or an effect follows it. A block
	 * without a seat keeps them.
	 *
	 * @param at its new seat
	 * @param newIndex the new place of each block of its table, by its old seat
	 */
	void reseat(AuxSeats.Seat at, Map<AuxSeats.Seat, Integer> newIndex);

	/**
	 * The model of the block.
	 *
	 * @return its model
	 */
	MixerModel model();
}
