package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.Scenes;
import com.ravecraft.mod.network.payload.MixerScenePayload;
import com.ravecraft.mod.network.payload.MixerSettingsPayload;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * The settings of a table's blocks and the names of its scenes, shared with the server. Changes go to it a few times a
 * second with their block's whole settings, within its packet budget; a block left alone for a second takes back what the
 * server holds, so another player's changes show.
 */
final class TableSync {
	/** Ticks between two sends: four a second, under the eight the server allows. */
	private static final int SEND_TICKS = 5;
	/** Ticks a block must be left alone before it reads the server's settings again. */
	private static final int SETTLE_TICKS = 20;

	private final List<BlockPos> blocks;
	private final MixerModel model;
	private final MixerSettings[] settings;
	private final boolean[] unsent;
	private final int[] quiet;
	private List<Scenes.Label> scenes;
	private int ticks;

	/** The settings of {@code blocks}, the Master last, read from the client's level. */
	TableSync(List<BlockPos> blocks, MixerModel model, Level level) {
		this.blocks = blocks;
		this.model = model;
		this.settings = blocks.stream().map(pos -> read(level, pos, model)).toArray(MixerSettings[]::new);
		this.unsent = new boolean[blocks.size()];
		this.quiet = new int[blocks.size()];
		this.scenes = labels(level, blocks.getLast());
	}

	private static MixerSettings read(Level level, BlockPos pos, MixerModel model) {
		return level.getBlockEntity(pos) instanceof MixerBlockEntity mixer ? mixer.settings().fit(model)
				: MixerSettings.defaults(model);
	}

	private static List<Scenes.Label> labels(Level level, BlockPos master) {
		return level.getBlockEntity(master) instanceof MixerBlockEntity mixer ? mixer.sceneLabels() : Scenes.EMPTY.labels();
	}

	/** The settings of a block, the changes not sent yet included. */
	MixerSettings get(int block) {
		return settings[block];
	}

	/** Changes the settings of a block; they go out on the next send. */
	void set(int block, MixerSettings value) {
		settings[block] = value;
		unsent[block] = true;
		quiet[block] = 0;
	}

	/** What the server last said of the scenes, one label per memory. */
	List<Scenes.Label> scenes() {
		return scenes;
	}

	/**
	 * Asks the server to do something with a scene. The changes not sent yet go first: a save holds what the window shows,
	 * and no older setting follows a recall. After a recall, the settings are read back as soon as they arrive.
	 */
	void scene(MixerScenePayload.Action action, int memory, String name) {
		flush();
		ClientPlayNetworking.send(new MixerScenePayload(blocks.getLast(), action, memory, name));
		if (action == MixerScenePayload.Action.RECALL) {
			Arrays.fill(quiet, SETTLE_TICKS);
		}
	}

	/**
	 * Once a tick: sends the changes due, and reads back the scenes and the blocks left alone.
	 *
	 * @param level the client's level
	 * @return whether something changed from the server's side, so the controls must be rebuilt
	 */
	boolean tick(Level level) {
		if (++ticks % SEND_TICKS == 0) {
			flush();
		}
		List<Scenes.Label> labels = labels(level, blocks.getLast());
		boolean changed = !labels.equals(scenes);
		scenes = labels;
		for (int block = 0; block < blocks.size(); block++) {
			if (!unsent[block] && ++quiet[block] > SETTLE_TICKS) {
				MixerSettings held = read(level, blocks.get(block), model);
				changed |= !held.equals(settings[block]);
				settings[block] = held;
			}
		}
		return changed;
	}

	/** Sends every change not sent yet: on each send tick, and when the screen closes. */
	void flush() {
		for (int block = 0; block < blocks.size(); block++) {
			if (unsent[block]) {
				unsent[block] = false;
				ClientPlayNetworking.send(new MixerSettingsPayload(blocks.get(block), settings[block]));
			}
		}
	}
}
