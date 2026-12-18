package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.Scene;
import com.ravecraft.mod.core.mixer.Scenes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Saves, calls back and names the scenes of a digital table, kept by its Master block. Each action answers false, and
 * changes nothing, on a table that has no scenes or on a memory that does not exist. Stateless.
 */
public final class MixerScenes {
	private MixerScenes() {
	}

	/**
	 * Saves every setting of a table in a memory, which keeps its name.
	 *
	 * @param level the level
	 * @param pos any block of the table
	 * @param memory the memory, from 0
	 * @return whether it was saved
	 */
	public static boolean save(ServerLevel level, BlockPos pos, int memory) {
		List<MixerBlockEntity> table = table(level, pos);
		if (table.isEmpty() || memory < 0 || memory >= Scenes.COUNT) {
			return false;
		}
		Scenes scenes = table.getLast().scenes();
		table.getLast().setScenes(scenes.with(memory, Scene.of(scenes.get(memory).name(), settings(table))));
		return true;
	}

	/**
	 * Gives a table the settings of a scene.
	 *
	 * @param level the level
	 * @param pos any block of the table
	 * @param memory the memory, from 0
	 * @return whether it held a scene
	 */
	public static boolean recall(ServerLevel level, BlockPos pos, int memory) {
		List<MixerBlockEntity> table = table(level, pos);
		if (table.isEmpty() || !table.getLast().scenes().get(memory).filled()) {
			return false;
		}
		List<MixerSettings> next = table.getLast().scenes().get(memory).recall(settings(table), MixerModel.DIGITAL);
		for (int i = 0; i < next.size(); i++) {
			table.get(i).apply(next.get(i));
		}
		return true;
	}

	/**
	 * Names a scene.
	 *
	 * @param level the level
	 * @param pos any block of the table
	 * @param memory the memory, from 0
	 * @param name its name, cleaned by the scene
	 * @return whether it held a scene
	 */
	public static boolean rename(ServerLevel level, BlockPos pos, int memory, String name) {
		List<MixerBlockEntity> table = table(level, pos);
		if (table.isEmpty() || !table.getLast().scenes().get(memory).filled()) {
			return false;
		}
		Scenes scenes = table.getLast().scenes();
		table.getLast().setScenes(scenes.with(memory, scenes.get(memory).withName(name)));
		return true;
	}

	private static List<MixerSettings> settings(List<MixerBlockEntity> table) {
		return table.stream().map(MixerBlockEntity::settings).toList();
	}

	/** The blocks of a digital table, left to right, the Master last; none for another one, or when one is missing. */
	private static List<MixerBlockEntity> table(ServerLevel level, BlockPos pos) {
		List<BlockPos> blocks = MixerRows.tableBlocks(level, pos);
		List<MixerBlockEntity> entities = blocks.stream().map(level::getBlockEntity)
				.filter(MixerBlockEntity.class::isInstance).map(MixerBlockEntity.class::cast)
				.filter(entity -> entity.model() == MixerModel.DIGITAL).toList();
		return entities.size() == blocks.size() ? entities : List.of();
	}
}
