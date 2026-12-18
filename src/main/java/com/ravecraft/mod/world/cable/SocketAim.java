package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.device.SocketSpots;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/**
 * The socket a click aims at on a cable device, and whether a socket is free. Stateless.
 */
final class SocketAim {
	private SocketAim() {
	}

	/** The socket a cable started from, or the other one when another cable took it meanwhile. */
	static int stillFree(CableGraph graph, PendingCables.Start start) {
		SocketRef socket = new SocketRef(CableDevice.pos(start.pos()), start.socket());
		return taken(graph, socket) ? graph.freeSocket(socket.pos()).orElse(start.socket()) : start.socket();
	}

	/** Whether a cable, laid or loose, is plugged into {@code socket}. */
	static boolean taken(CableGraph graph, SocketRef socket) {
		return graph.at(socket).isPresent() || graph.loose().at(socket).isPresent();
	}

	/** The free socket a click takes: the one it lands on, or the first one. */
	static OptionalInt free(CableGraph graph, BlockGetter level, Device device, BlockPos pos, Vec3 hit) {
		OptionalInt aimed = aimed(level, device, pos, hit);
		boolean aimedIsFree = aimed.isPresent()
				&& !taken(graph, new SocketRef(CableDevice.pos(pos), aimed.getAsInt()));
		return aimedIsFree ? aimed : graph.freeSocket(CableDevice.pos(pos));
	}

	/** The socket of {@code device} that the point {@code hit} lands on, if any. */
	static OptionalInt aimed(BlockGetter level, Device device, BlockPos pos, Vec3 hit) {
		boolean master = level.getBlockState(pos).getValueOrElse(MixerBlock.MASTER, false);
		return SocketSpots.aimed(device, CableDevice.pos(pos), new Vec(hit.x, hit.y, hit.z), master);
	}

	/** The cable device at {@code pos}, if a cable plugs into that block. */
	static Optional<Device> device(BlockGetter level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof CableDevice device ? device.device() : Optional.empty();
	}
}
