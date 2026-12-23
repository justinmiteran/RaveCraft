package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.clip.CableDrop;
import com.ravecraft.mod.core.cable.clip.ClipLoss;
import com.ravecraft.mod.core.cable.clip.Removal;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The life of the devices of one {@link CableNetwork}: blocks that change under clips, devices that leave the world,
 * move or are switched on. Each change saves the graph and updates what it touched at the end of the tick.
 */
public final class CableDevices {
	private final CableNetwork network;
	private final Set<DevicePos> playing = new HashSet<>();

	CableDevices(CableNetwork network) {
		this.network = network;
	}

	/**
	 * Tells the cables that a block changed: when a clip is fixed to it, its faces are judged at the end of the tick.
	 *
	 * @param pos the block that changed
	 */
	public void blockChanged(BlockPos pos) {
		DevicePos host = CableDevice.pos(pos);
		if (network.graph().clips().hosts().contains(host)) {
			network.changes().clipHost(host);
		}
	}

	/**
	 * Takes the clips out of a block whose faces no longer hold them. A cable whose spans still fit tightens and
	 * drops the clips; any other splits into loose cables hanging from the clips that remain, and what is left of it
	 * with no clip unplugs and drops, all at the block. See {@link CableGraph#loseClipsAt}.
	 */
	void clipLost(DevicePos host) {
		ServerLevel level = network.level();
		BlockPos pos = CableDevice.blockPos(host);
		BlockState state = level.getBlockState(pos);
		for (ClipLoss loss : network.graph().clips().loseAt(host,
				face -> !state.isFaceSturdy(level, pos, Direction.valueOf(face.name())), network.limits())) {
			if (loss.dropped() > 0) {
				network.changes().drop(host, loss.color(), loss.dropped());
			}
			loss.ends().forEach(network::touched);
		}
	}

	/**
	 * Takes a device that left the world out of the graph. Each of its cables held by clips stays loose at the other
	 * device, hanging from the clip nearest the broken one; the others drop at its place.
	 *
	 * @param pos where it was
	 */
	public void removed(BlockPos pos) {
		removed(CableDevice.pos(pos));
	}

	/** Takes the device at {@code pos} out of the graph: its cables with clips stay loose, the others drop. */
	void removed(DevicePos pos) {
		playing.remove(pos);
		CableGraph graph = network.graph();
		List<Segment> held = graph.segments(pos);
		Removal removal = graph.moves().remove(pos);
		for (CableDrop drop : removal.drops()) {
			network.changes().drop(pos, drop.color(), drop.count());
		}
		network.touched(pos);
		held.forEach(network::touchedEnds);
		removal.left().forEach(cable -> network.touched(cable.socket().pos()));
	}

	/**
	 * Adds a device the graph keeps even without cables: a mixer block, as it is placed.
	 *
	 * @param pos its block
	 * @param device the device
	 */
	public void placed(BlockPos pos, Device device) {
		DevicePos at = CableDevice.pos(pos);
		network.graph().place(at, device);
		network.touched(at);
	}

	/**
	 * Unplugs the cable of one socket of a device that stays: a clipped cable hangs from its far side, and an
	 * unclipped one falls as an item.
	 *
	 * @param pos the device
	 * @param socket the socket
	 */
	public void release(BlockPos pos, int socket) {
		DevicePos at = CableDevice.pos(pos);
		SocketRef near = new SocketRef(at, socket);
		Optional<Segment> held = network.graph().at(near);
		Removal removal = network.graph().moves().release(near);
		for (CableDrop drop : removal.drops()) {
			network.changes().drop(at, drop.color(), drop.count());
		}
		network.touched(at);
		held.ifPresent(network::touchedEnds);
		removal.left().forEach(cable -> network.touched(cable.socket().pos()));
	}

	/**
	 * Moves the cable of one socket to the same socket of another device, when it still reaches.
	 *
	 * @param from the device that holds the cable
	 * @param to the device it goes to
	 * @param socket the socket
	 * @return true when the cable moved
	 */
	public boolean moveSocket(BlockPos from, BlockPos to, int socket) {
		SocketRef near = new SocketRef(CableDevice.pos(from), socket);
		Optional<Segment> held = network.graph().at(near);
		if (!network.graph().moves().moveSocket(near, new SocketRef(CableDevice.pos(to), socket), network.limits())) {
			return false;
		}
		network.touched(near.pos());
		network.touched(CableDevice.pos(to));
		held.ifPresent(network::touchedEnds);
		return true;
	}

	/**
	 * Whether a device may move with its cables.
	 *
	 * @param from where the device is
	 * @param to where it would go
	 * @return false when a cable would be too long
	 */
	public boolean canMove(BlockPos from, BlockPos to) {
		return network.graph().moves().canMove(CableDevice.pos(from), CableDevice.pos(to), network.limits());
	}

	/**
	 * Moves a device with its cables, when none of them would be too long.
	 *
	 * @param from where the device is
	 * @param to where it goes
	 * @return false when a cable refuses, and nothing changed
	 */
	public boolean move(BlockPos from, BlockPos to) {
		if (!canMove(from, to)) {
			return false;
		}
		shift(from, to);
		return true;
	}

	/**
	 * Whether several devices may move up or down together with their cables.
	 *
	 * @param moving where the devices are
	 * @param dy how many blocks they go up, negative to go down
	 * @return false when a cable would be too long
	 */
	public boolean canShift(Collection<BlockPos> moving, int dy) {
		return network.graph().moves().canShift(moving.stream().map(CableDevice::pos).collect(Collectors.toSet()), dy,
				network.limits());
	}

	/**
	 * Moves a device with its cables, without checking them: {@link #canMove} or {@link #canShift} allowed it.
	 *
	 * @param from where the device is
	 * @param to where it goes
	 */
	public void shift(BlockPos from, BlockPos to) {
		DevicePos source = CableDevice.pos(from);
		DevicePos target = CableDevice.pos(to);
		CableGraph graph = network.graph();
		graph.moves().move(source, target);
		graph.segments(target).forEach(network::touchedEnds);
		network.touched(target);
		network.touched(source);
	}

	/**
	 * Remembers whether a media player is on.
	 *
	 * @param pos the media player
	 * @param on whether it is on
	 */
	public void powered(BlockPos pos, boolean on) {
		powered(CableDevice.pos(pos), on);
	}

	/**
	 * Remembers what a device now is, such as an amplifier with new settings.
	 *
	 * @param pos the device
	 * @param device what it is now
	 */
	public void updated(BlockPos pos, Device device) {
		DevicePos at = CableDevice.pos(pos);
		if (network.graph().update(at, device)) {
			network.setDirty();
			network.changes().mark(at);
		}
	}

	/**
	 * Remembers whether the media player at {@code pos} plays a track, which lights the signal of its amplifiers. Memory
	 * only: a loaded player is always paused.
	 *
	 * @param pos the media player
	 * @param on whether it plays
	 */
	public void playing(BlockPos pos, boolean on) {
		DevicePos at = CableDevice.pos(pos);
		if (on ? playing.add(at) : playing.remove(at)) {
			network.changes().mark(at);
		}
	}

	/** Whether the media player at {@code pos} plays a track. */
	boolean isPlaying(DevicePos pos) {
		return playing.contains(pos);
	}

	/** Remembers whether the media player at {@code pos} is on. */
	void powered(DevicePos pos, boolean on) {
		if (network.graph().setPowered(pos, on)) {
			network.setDirty();
			network.changes().mark(pos);
		}
	}
}
