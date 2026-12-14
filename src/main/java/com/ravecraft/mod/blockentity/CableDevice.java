package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.block.AmplifierBlock;
import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.block.SpeakerBlock;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Facing4;
import com.ravecraft.mod.world.ClientSide;
import com.ravecraft.mod.world.cable.CableCodecs;
import com.ravecraft.mod.world.cable.CableNetwork;
import com.ravecraft.mod.world.cable.CableViews;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;

/** A block entity cables plug into. */
public interface CableDevice {
	/** Where the cables are in what clients receive. */
	String CABLES_KEY = "cables";

	/**
	 * The cables plugged into this device.
	 *
	 * @return the cables, at most one per socket
	 */
	List<CableView> cables();

	/**
	 * This device as the cable graph knows it.
	 *
	 * @return the device, empty when no cable plugs into this block
	 */
	Optional<Device> device();

	/**
	 * A horizontal direction, as the core names it.
	 *
	 * @param direction the direction
	 * @return the same direction; north for a vertical one
	 */
	static Facing4 facing(Direction direction) {
		return switch (direction) {
			case EAST -> Facing4.EAST;
			case SOUTH -> Facing4.SOUTH;
			case WEST -> Facing4.WEST;
			default -> Facing4.NORTH;
		};
	}

	/**
	 * A block position, as the core names it.
	 *
	 * @param pos the position
	 * @return the same position
	 */
	static DevicePos pos(BlockPos pos) {
		return new DevicePos(pos.getX(), pos.getY(), pos.getZ());
	}

	/**
	 * A position of the core, as a block position.
	 *
	 * @param pos the position
	 * @return the same position
	 */
	static BlockPos blockPos(DevicePos pos) {
		return new BlockPos(pos.x(), pos.y(), pos.z());
	}

	/**
	 * Whether a block is the one a device stands for.
	 *
	 * @param state the block
	 * @param device the device
	 * @return true when the block is of the kind of that device
	 */
	static boolean matches(BlockState state, Device device) {
		return switch (state.getBlock()) {
			case LinkedSpeakerBlock speaker -> device.kind().equals(Optional.of(speaker.kind()));
			case AmplifierBlock amp -> device instanceof Device.Amplifier a && a.model() == amp.model();
			case MixerBlock mixer -> device instanceof Device.Mixer m && m.model() == mixer.model();
			case SpeakerBlock source -> device.isPlayer() && source.kind().isEmpty();
			default -> false;
		};
	}

	/**
	 * The cables of a device: the level's own on the server, the received ones on a client.
	 *
	 * @param device the device's block entity
	 * @param received the cables last received
	 * @return its cables
	 */
	static List<CableView> cables(BlockEntity device, List<CableView> received) {
		if (device.getLevel() instanceof ServerLevel level) {
			return CableViews.at(CableNetwork.get(level).graph(), device.getBlockPos());
		}
		ClientSide.of(device.getLevel()).localCables().received(pos(device.getBlockPos()), received);
		return received;
	}

	/**
	 * The cables a client received.
	 *
	 * @param input the block entity's data
	 * @return its cables, none in saved data
	 */
	static List<CableView> received(ValueInput input) {
		return input.read(CABLES_KEY, CableCodecs.VIEWS).orElse(List.of());
	}

	/**
	 * Adds the cables of a device to what its clients receive.
	 *
	 * @param device the device's block entity
	 * @param tag what is sent
	 * @return that tag
	 */
	static CompoundTag send(BlockEntity device, CompoundTag tag) {
		if (device.getLevel() instanceof ServerLevel level) {
			// Written even when empty: clients then forget the cable just unplugged.
			tag.store(CABLES_KEY, CableCodecs.VIEWS, CableViews.at(CableNetwork.get(level).graph(), device.getBlockPos()));
		}
		return tag;
	}

	/**
	 * Unplugs the cables of a device whose block goes.
	 *
	 * @param device the device's block entity
	 */
	static void removed(BlockEntity device) {
		if (device.getLevel() instanceof ServerLevel level) {
			CableNetwork.get(level).devices().removed(device.getBlockPos());
		}
	}
}
