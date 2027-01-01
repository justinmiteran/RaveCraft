package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.Dca;
import com.ravecraft.mod.core.mixer.EffectSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.Scenes;
import com.ravecraft.mod.core.mixer.TableStrip;
import com.ravecraft.mod.core.mixer.VoieSettings;
import com.ravecraft.mod.core.sockets.RearPlan;
import com.ravecraft.mod.network.payload.MixerScenePayload;
import com.ravecraft.mod.world.cable.TableReader;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * The table a mixer block belongs to, as the client sees it: its blocks left to right seen from the front, and the
 * settings of each, which the screen edits. Voies, Aux and Matrices are numbered across the table, left to right.
 * {@link TableSync} shares them with the server.
 */
final class MixerTable {
	private final List<BlockPos> blocks;
	private final MixerModel model;
	private final TableSync sync;

	private MixerTable(List<BlockPos> blocks, MixerModel model, Level level) {
		this.blocks = blocks;
		this.model = model;
		this.sync = new TableSync(blocks, model, level);
	}

	/**
	 * The table of the block at {@code pos}, read from the client's level.
	 *
	 * @param level the client's level
	 * @param pos a mixer block
	 * @return its table; just that block when it is no longer a mixer
	 */
	static MixerTable of(Level level, BlockPos pos) {
		List<BlockPos> blocks = TableReader.tableBlocks(level, pos);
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

	/** The effects of the whole table. */
	int effects() {
		return blocks.size() * model.effects();
	}

	/** How many strips of a kind a block holds. */
	private int perBlock(TableStrip.Kind kind) {
		return switch (kind) {
			case VOIE -> model.voies();
			case AUX -> model.auxes();
			case MATRIX -> model.matrices();
			case DCA -> Dca.COUNT;
			case EFFECT -> model.effects();
			case MASTER -> 1;
		};
	}

	/** The block of a strip; the Master's, which keeps the DCA too, is the last one. */
	BlockPos block(TableStrip strip) {
		return switch (strip.kind()) {
			case DCA, MASTER -> blocks.getLast();
			default -> blocks.get(strip.index() / perBlock(strip.kind()));
		};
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

	VoieSettings voie(int voie) {
		return sync.get(voie / model.voies()).voies().get(voie % model.voies());
	}

	AuxSettings aux(int aux) {
		return sync.get(aux / model.auxes()).auxes().get(aux % model.auxes());
	}

	MatrixSettings matrix(int matrix) {
		return sync.get(matrix / model.matrices()).matrices().get(matrix % model.matrices());
	}

	EffectSettings effect(int effect) {
		return sync.get(effect / model.effects()).effects().get(effect % model.effects());
	}

	MasterSettings master() {
		return sync.get(blocks.size() - 1).master();
	}

	/** What the server last said of the scenes, one label per memory. */
	List<Scenes.Label> scenes() {
		return sync.scenes();
	}

	void setVoie(int voie, VoieSettings value) {
		int block = voie / model.voies();
		sync.set(block, sync.get(block).withVoie(voie % model.voies(), value));
	}

	void setAux(int aux, AuxSettings value) {
		int block = aux / model.auxes();
		sync.set(block, sync.get(block).withAux(aux % model.auxes(), value));
	}

	void setMatrix(int matrix, MatrixSettings value) {
		int block = matrix / model.matrices();
		sync.set(block, sync.get(block).withMatrix(matrix % model.matrices(), value));
	}

	void setEffect(int effect, EffectSettings value) {
		int block = effect / model.effects();
		sync.set(block, sync.get(block).withEffect(effect % model.effects(), value));
	}

	void setMaster(MasterSettings value) {
		int block = blocks.size() - 1;
		sync.set(block, sync.get(block).withMaster(value));
	}

	/** Asks the server to do something with a scene; {@code name} is empty but to rename. */
	void scene(MixerScenePayload.Action action, int memory, String name) {
		sync.scene(action, memory, name);
	}

	/** Once a tick: whether something changed from the server's side, so the controls must be rebuilt. */
	boolean tick(Level level) {
		return sync.tick(level);
	}

	/** Sends every change not sent yet. */
	void flush() {
		sync.flush();
	}
}
