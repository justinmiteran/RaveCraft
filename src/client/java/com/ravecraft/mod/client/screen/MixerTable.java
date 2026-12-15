package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.core.cable.MixerModel;
import com.ravecraft.mod.core.cable.MixerTables;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.VoieSettings;
import com.ravecraft.mod.network.payload.MixerSettingsPayload;
import com.ravecraft.mod.world.cable.MixerRows;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The table a mixer block belongs to, as the client sees it: its blocks left to right seen from the front, and the
 * settings of each, which the screen edits. Voies and Aux are numbered across the table, left to right; each change
 * goes to the server with its block's whole settings.
 */
final class MixerTable {
	private final List<BlockPos> blocks;
	private final MixerModel model;
	private final MixerSettings[] settings;

	private MixerTable(List<BlockPos> blocks, MixerModel model, Level level) {
		this.blocks = blocks;
		this.model = model;
		this.settings = blocks.stream().map(pos -> level.getBlockEntity(pos) instanceof MixerBlockEntity mixer
				? mixer.settings() : MixerSettings.DEFAULT).toArray(MixerSettings[]::new);
	}

	/**
	 * The table of the block at {@code pos}, read from the client's level.
	 *
	 * @param level the client's level
	 * @param pos a mixer block
	 * @return its table; just that block when it is no longer a mixer
	 */
	static MixerTable of(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof MixerBlock mixer)) {
			return new MixerTable(List.of(pos), MixerModel.ANALOG, level);
		}
		MixerTables.Table table = MixerTables.tableOf(CableDevice.pos(pos),
				CableDevice.facing(state.getValue(MixerBlock.FACING)),
				at -> MixerRows.fuses(state, level.getBlockState(CableDevice.blockPos(at))));
		return new MixerTable(table.blocks().stream().map(CableDevice::blockPos).toList(), mixer.model(), level);
	}

	/** The blocks, left to right. */
	List<BlockPos> blocks() {
		return blocks;
	}

	/** The voies of the whole table. */
	int voies() {
		return blocks.size() * model.voies();
	}

	/** The Aux of the whole table. */
	int auxes() {
		return blocks.size() * model.auxes();
	}

	/** The block of a voie of the table. */
	BlockPos voieBlock(int voie) {
		return blocks.get(voie / model.voies());
	}

	/** A voie's index inside its block. */
	int voieSlot(int voie) {
		return voie % model.voies();
	}

	/** The block of an Aux of the table. */
	BlockPos auxBlock(int aux) {
		return blocks.get(aux / model.auxes());
	}

	/** An Aux's index inside its block. */
	int auxSlot(int aux) {
		return aux % model.auxes();
	}

	/** The Master block: the last one. */
	BlockPos masterBlock() {
		return blocks.getLast();
	}

	VoieSettings voie(int voie) {
		return settings[voie / model.voies()].voies().get(voieSlot(voie));
	}

	AuxSettings aux(int aux) {
		return settings[aux / model.auxes()].auxes().get(auxSlot(aux));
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
		send(block, settings[block].withAux(auxSlot(aux), value));
	}

	void setMaster(MasterSettings value) {
		int block = blocks.size() - 1;
		send(block, settings[block].withMaster(value));
	}

	private void send(int block, MixerSettings value) {
		settings[block] = value;
		ClientPlayNetworking.send(new MixerSettingsPayload(blocks.get(block), value));
	}
}
