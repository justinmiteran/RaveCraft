package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.core.audio.mix.PflEntries;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.MixerModel;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.TableStrip;
import com.ravecraft.mod.core.mixer.VoieSettings;
import com.ravecraft.mod.core.sockets.RearPlan;
import com.ravecraft.mod.network.payload.MixerSettingsPayload;
import com.ravecraft.mod.world.cable.MixerRows;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * The table a mixer block belongs to, as the client sees it: its blocks left to right seen from the front, and the
 * settings of each, which the screen edits. Voies, Aux and Matrices are numbered across the table, left to right.
 * Changes go to the server a few times a second with their block's whole settings, within the server's packet budget;
 * a block left alone for a second takes back what the server holds, so another player's changes show.
 */
final class MixerTable {
	/** Ticks between two sends: four a second, under the eight the server allows. */
	private static final int SEND_TICKS = 5;
	/** Ticks a block must be left alone before it reads the server's settings again. */
	private static final int SETTLE_TICKS = 20;

	private final List<BlockPos> blocks;
	private final MixerModel model;
	private final MixerSettings[] settings;
	private final boolean[] unsent;
	private final int[] quiet;
	private int ticks;

	private MixerTable(List<BlockPos> blocks, MixerModel model, Level level) {
		this.blocks = blocks;
		this.model = model;
		this.settings = blocks.stream().map(pos -> read(level, pos, model)).toArray(MixerSettings[]::new);
		this.unsent = new boolean[blocks.size()];
		this.quiet = new int[blocks.size()];
	}

	private static MixerSettings read(Level level, BlockPos pos, MixerModel model) {
		return level.getBlockEntity(pos) instanceof MixerBlockEntity mixer ? mixer.settings().fit(model)
				: MixerSettings.defaults(model);
	}

	/**
	 * The table of the block at {@code pos}, read from the client's level.
	 *
	 * @param level the client's level
	 * @param pos a mixer block
	 * @return its table; just that block when it is no longer a mixer
	 */
	static MixerTable of(Level level, BlockPos pos) {
		List<BlockPos> blocks = MixerRows.tableBlocks(level, pos);
		MixerModel model = level.getBlockState(pos).getBlock() instanceof MixerBlock mixer ? mixer.model()
				: MixerModel.ANALOG;
		return new MixerTable(blocks.isEmpty() ? List.of(pos) : blocks, model, level);
	}

	/** The blocks, left to right. */
	List<BlockPos> blocks() {
		return blocks;
	}

	/** The table's rear, for the sockets popup. */
	RearPlan rear() {
		return RearPlan.mixer(model, blocks.size());
	}

	/** The voies of the whole table: the Master block's right voie is the Master section. */
	int voies() {
		return model.tableVoies(blocks.size());
	}

	/** The Aux of the whole table. */
	int auxes() {
		return blocks.size() * model.auxes();
	}

	/** The Matrices of the whole table. */
	int matrices() {
		return blocks.size() * model.matrices();
	}

	/** The block of a voie of the table. */
	BlockPos voieBlock(int voie) {
		return blocks.get(voie / model.voies());
	}

	/** How many strips of a kind a block holds. */
	private int perBlock(TableStrip.Kind kind) {
		return switch (kind) {
			case VOIE -> model.voies();
			case AUX -> model.auxes();
			case MATRIX -> model.matrices();
			case MASTER -> 1;
		};
	}

	/** The block of a strip; the Master's is the last one. */
	BlockPos block(TableStrip strip) {
		return strip.kind() == TableStrip.Kind.MASTER ? blocks.getLast()
				: blocks.get(strip.index() / perBlock(strip.kind()));
	}

	/** A strip's index inside its block. */
	int slot(TableStrip strip) {
		return strip.index() % perBlock(strip.kind());
	}

	/**
	 * Where a strip stands now that the table may have changed.
	 *
	 * @param block its block, null when none was chosen
	 * @param strip where it stood
	 * @return the same strip, or the nearest one when its block is gone
	 */
	TableStrip follow(@Nullable BlockPos block, TableStrip strip) {
		int at = block == null ? -1 : blocks.indexOf(block);
		int perBlock = perBlock(strip.kind());
		int count = strip.kind() == TableStrip.Kind.VOIE ? voies() : blocks.size() * perBlock;
		return strip.follow(at, perBlock, count);
	}

	/** A voie's index inside its block. */
	int voieSlot(int voie) {
		return voie % model.voies();
	}

	/** A voie as the headphones (PFL) know it. */
	PflEntries.Voie pflVoie(int voie) {
		BlockPos block = voieBlock(voie);
		return new PflEntries.Voie(new DevicePos(block.getX(), block.getY(), block.getZ()), voieSlot(voie));
	}

	VoieSettings voie(int voie) {
		return settings[voie / model.voies()].voies().get(voieSlot(voie));
	}

	AuxSettings aux(int aux) {
		return settings[aux / model.auxes()].auxes().get(aux % model.auxes());
	}

	MatrixSettings matrix(int matrix) {
		return settings[matrix / model.matrices()].matrices().get(matrix % model.matrices());
	}

	MasterSettings master() {
		return settings[blocks.size() - 1].master();
	}

	void setVoie(int voie, VoieSettings value) {
		int block = voie / model.voies();
		send(block, settings[block].withVoie(voieSlot(voie), value));
	}

	void setAux(int aux, AuxSettings value) {
		int block = aux / model.auxes();
		send(block, settings[block].withAux(aux % model.auxes(), value));
	}

	void setMatrix(int matrix, MatrixSettings value) {
		int block = matrix / model.matrices();
		send(block, settings[block].withMatrix(matrix % model.matrices(), value));
	}

	void setMaster(MasterSettings value) {
		int block = blocks.size() - 1;
		send(block, settings[block].withMaster(value));
	}

	private void send(int block, MixerSettings value) {
		settings[block] = value;
		unsent[block] = true;
		quiet[block] = 0;
	}

	/**
	 * Once a tick: sends the changes due, and reads back the blocks left alone.
	 *
	 * @param level the client's level
	 * @return whether a block's settings changed from the server's side, so the controls must be rebuilt
	 */
	boolean tick(Level level) {
		if (++ticks % SEND_TICKS == 0) {
			flush();
		}
		boolean changed = false;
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
