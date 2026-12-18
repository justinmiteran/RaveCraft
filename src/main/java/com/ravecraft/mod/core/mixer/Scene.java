package com.ravecraft.mod.core.mixer;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.MixerTables;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every setting of a table, kept in one of its memories. Its blocks are counted from the Master, on the right, so that it
 * still fits after a block joined or left on the left.
 *
 * @param name what the player called it, cleaned and cut to {@link #MAX_NAME} characters
 * @param master the Master settings
 * @param blocks the settings of each block, left to right; none when the memory is empty
 * @param behind how many blocks now stand between the last of them and the Master, the Master included, as new ones
 *     joined on the right
 */
public record Scene(String name, MasterSettings master, List<MixerSettings> blocks, int behind) {
	/** The longest name. */
	public static final int MAX_NAME = 16;
	/** An empty memory. */
	public static final Scene EMPTY = new Scene("", MasterSettings.DEFAULT, List.of(), 0);

	private static final char FORMAT = '§';
	/** A table of no world, whose seats number the blocks of a scene. */
	private static final DevicePos NOWHERE = new DevicePos(0, 0, 0);

	/** Cleans the name, and caps the blocks. */
	public Scene {
		String clean = name.codePoints().filter(c -> c != FORMAT && !Character.isISOControl(c))
				.collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString().strip();
		name = clean.substring(0, Math.min(clean.length(), MAX_NAME)).strip();
		blocks = List.copyOf(blocks.subList(0, Math.min(blocks.size(), MixerTables.MAX_BLOCKS)));
		behind = Math.clamp(behind, 0, MixerTables.MAX_BLOCKS);
	}

	/**
	 * The scene of a table as it is set.
	 *
	 * @param name its name
	 * @param table the settings of each block, left to right, the Master last; at least one
	 * @return the scene
	 */
	public static Scene of(String name, List<MixerSettings> table) {
		return new Scene(name, table.getLast().master(), table, 0);
	}

	/**
	 * Whether the memory holds something.
	 *
	 * @return false when it is empty
	 */
	public boolean filled() {
		return !blocks.isEmpty();
	}

	/**
	 * This scene with another name.
	 *
	 * @param value the name
	 * @return the new scene
	 */
	public Scene withName(String value) {
		return new Scene(value, master, blocks, behind);
	}

	/**
	 * This scene after blocks joined between its last block and the Master, or left from there.
	 *
	 * @param by how many more blocks there are; negative when they left
	 * @return the new scene; an empty memory stays the same
	 */
	public Scene pushed(int by) {
		return filled() ? new Scene(name, master, blocks, behind + by) : this;
	}

	/**
	 * The settings a table takes when the scene is called back. Each saved block goes back to its place, its sends following
	 * their Aux and their effects; a block that was not there keeps its settings, and one that left is ignored.
	 *
	 * @param now the settings of each block, left to right, the Master last
	 * @param model the model of the table
	 * @return the settings each of them takes
	 */
	public List<MixerSettings> recall(List<MixerSettings> now, MixerModel model) {
		if (!filled() || now.isEmpty()) {
			return now;
		}
		int shift = now.size() - behind - blocks.size();
		Map<AuxSeats.Seat, Integer> places = new HashMap<>();
		for (int i = Math.max(0, -shift); i < blocks.size() && i + shift < now.size(); i++) {
			places.put(new AuxSeats.Seat(NOWHERE, i), i + shift);
		}
		List<MixerSettings> next = new ArrayList<>(now);
		places.forEach((seat, place) -> next.set(place, AuxSeats.reseat(blocks.get(seat.index()), seat, places, model)
				.withMaster(now.get(place).master())));
		next.set(next.size() - 1, next.getLast().withMaster(master));
		return List.copyOf(next);
	}
}
