package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.MixerTables;
import com.ravecraft.mod.core.mixer.AuxSeats;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.Scenes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jspecify.annotations.Nullable;

/**
 * Keeps the Master of each mixer table in the world up to date: unplugs the sockets a block loses, and hands the Master
 * settings and the scenes to the block that takes the role. Stateless.
 */
public final class MixerRows {
	private static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

	private MixerRows() {
	}

	/**
	 * Adds a mixer block just placed to the cable graph, which keeps it even without cables, then refreshes its row.
	 *
	 * @param level the level
	 * @param pos the block
	 * @param model its model
	 */
	public static void placed(ServerLevel level, BlockPos pos, MixerModel model) {
		BlockState state = level.getBlockState(pos);
		CableNetwork.get(level).devices().placed(pos, Device.mixer(model, CableDevice.facing(state.getValue(FACING))));
		refresh(level, pos, pos);
	}

	/**
	 * Recomputes the tables of the row a mixer block stands in and gives each its Master. The Master outputs' cables
	 * follow the role to its new block when they still reach; otherwise they hang or fall, as do the cables of the right
	 * voie of a block that gains the role.
	 *
	 * @param level the level
	 * @param pos a block of the row
	 */
	public static void refresh(ServerLevel level, BlockPos pos) {
		refresh(level, pos, null);
	}

	/** As {@link #refresh(ServerLevel, BlockPos)}; {@code fresh}, when not null, is a block just placed. */
	private static void refresh(ServerLevel level, BlockPos pos, @Nullable BlockPos fresh) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof TableBlock)) {
			return;
		}
		for (MixerTables.Table table : MixerTables.rowOf(CableDevice.pos(pos),
				CableDevice.facing(state.getValue(FACING)),
				at -> fuses(state, level.getBlockState(CableDevice.blockPos(at))))) {
			Optional<PlacedMixer> handing = previousMaster(level, table, fresh);
			handMasterCables(level, table);
			for (DevicePos block : table.blocks()) {
				BlockPos at = CableDevice.blockPos(block);
				boolean master = block.equals(table.master());
				boolean gained = setMaster(level, at, master) || at.equals(fresh);
				if (master && gained) {
					handOver(level, table, handing.orElse(null), at.equals(fresh));
				}
			}
			gatherScenes(level, table);
			reseat(level, table);
		}
	}

	/**
	 * Brings the scenes left on another block to a Master that has none. Two tables joined by the block between them keep
	 * the Master of the right one, so no role changes hands, while the scenes may be on the left one.
	 */
	private static void gatherScenes(ServerLevel level, MixerTables.Table table) {
		if (!(level.getBlockEntity(CableDevice.blockPos(table.master())) instanceof PlacedMixer master)
				|| !master.scenes().none()) {
			return;
		}
		for (DevicePos block : table.blocks()) {
			if (level.getBlockEntity(CableDevice.blockPos(block)) instanceof PlacedMixer from
					&& !from.scenes().none()) {
				master.setScenes(from.scenes().pushed(distance(table, block)));
				from.setScenes(Scenes.EMPTY);
				return;
			}
		}
	}

	/** How many blocks stand between a block and the Master, the Master included. */
	private static int distance(MixerTables.Table table, DevicePos block) {
		return table.blocks().size() - 1 - table.indexOf(block);
	}

	/** Renumbers the sends of the table's blocks when their places changed, so that each stays on its Aux. */
	private static void reseat(ServerLevel level, MixerTables.Table table) {
		List<PlacedMixer> entities = table.blocks().stream()
				.map(block -> level.getBlockEntity(CableDevice.blockPos(block)))
				.filter(PlacedMixer.class::isInstance).map(PlacedMixer.class::cast).toList();
		if (entities.size() != table.blocks().size()) {
			return;
		}
		Map<AuxSeats.Seat, Integer> newIndex = new HashMap<>();
		boolean moved = false;
		for (int i = 0; i < entities.size(); i++) {
			Optional<AuxSeats.Seat> old = entities.get(i).seat();
			int index = i;
			old.ifPresent(seat -> newIndex.put(seat, index));
			moved |= !old.equals(Optional.of(new AuxSeats.Seat(table.master(), i)));
		}
		for (int i = 0; moved && i < entities.size(); i++) {
			entities.get(i).reseat(new AuxSeats.Seat(table.master(), i), newIndex);
		}
	}

	/**
	 * Gives the block that took the Master role the settings and the scenes of the block that held it. A block that comes
	 * back to the role with nobody to hand it over (a table split) starts from the defaults; one just placed keeps its
	 * item's.
	 */
	private static void handOver(ServerLevel level, MixerTables.Table table, @Nullable PlacedMixer from,
			boolean fresh) {
		if (from == null && fresh
				|| !(level.getBlockEntity(CableDevice.blockPos(table.master())) instanceof PlacedMixer entity)) {
			return;
		}
		if (from == null) {
			entity.takeMaster(MasterSettings.DEFAULT, Scenes.EMPTY);
			return;
		}
		entity.takeMaster(from.settings().master(),
				from.scenes().pushed(distance(table, CableDevice.pos(from.getBlockPos()))));
		from.setScenes(Scenes.EMPTY);
	}

	/** The block of the table still holding the role it no longer has, if any. */
	private static Optional<PlacedMixer> previousMaster(ServerLevel level, MixerTables.Table table,
			@Nullable BlockPos fresh) {
		for (DevicePos block : table.blocks()) {
			BlockPos at = CableDevice.blockPos(block);
			if (!block.equals(table.master()) && !at.equals(fresh) && level.getBlockState(at).getValue(TableBlock.MASTER)
					&& level.getBlockEntity(at) instanceof PlacedMixer entity) {
				return Optional.of(entity);
			}
		}
		return Optional.empty();
	}

	/**
	 * The blocks of the table the mixer block at {@code pos} belongs to, left to right seen from the front.
	 *
	 * @param level the level
	 * @param pos a block
	 * @return its table's blocks; none when the block is no mixer
	 */
	public static List<BlockPos> tableBlocks(BlockGetter level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof TableBlock)) {
			return List.of();
		}
		return MixerTables.tableOf(CableDevice.pos(pos), CableDevice.facing(state.getValue(FACING)),
				at -> fuses(state, level.getBlockState(CableDevice.blockPos(at))))
				.blocks().stream().map(CableDevice::blockPos).toList();
	}

	/**
	 * Whether two mixer blocks side by side join one table: the same model, facing the same way.
	 *
	 * @param state a mixer block
	 * @param other the block beside it
	 * @return whether they join
	 */
	public static boolean fuses(BlockState state, BlockState other) {
		return other.is(state.getBlock()) && other.getValue(FACING) == state.getValue(FACING);
	}

	/** Moves the Master outputs' cables of a block that is losing the role to the table's new Master. */
	private static void handMasterCables(ServerLevel level, MixerTables.Table table) {
		BlockPos master = CableDevice.blockPos(table.master());
		MixerModel model = ((TableBlock) level.getBlockState(master).getBlock()).model();
		CableDevices devices = CableNetwork.get(level).devices();
		for (DevicePos block : table.blocks()) {
			BlockPos at = CableDevice.blockPos(block);
			if (!at.equals(master) && level.getBlockState(at).getValue(TableBlock.MASTER)) {
				IntStream.range(0, model.plan().size()).filter(socket -> model.active(socket, true) && !model.active(socket, false))
						.forEach(socket -> devices.moveSocket(at, master, socket));
			}
		}
	}

	/** Gives or takes the Master role, and unplugs the sockets the block no longer has; true when the role changed. */
	private static boolean setMaster(ServerLevel level, BlockPos pos, boolean master) {
		BlockState state = level.getBlockState(pos);
		if (state.getValue(TableBlock.MASTER) == master) {
			return false;
		}
		level.setBlock(pos, state.setValue(TableBlock.MASTER, master), Block.UPDATE_CLIENTS);
		MixerModel model = ((TableBlock) state.getBlock()).model();
		CableDevices devices = CableNetwork.get(level).devices();
		for (int socket = 0; socket < model.plan().size(); socket++) {
			if (model.active(socket, !master) && !model.active(socket, master)) {
				devices.release(pos, socket);
			}
		}
		return true;
	}
}
