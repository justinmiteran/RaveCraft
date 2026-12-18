package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.block.AudioSourceBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.core.sockets.Setting;
import com.ravecraft.mod.core.sockets.SocketReport;
import com.ravecraft.mod.core.sockets.SocketReports;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** The sockets of a block in a level, for the sockets popup. */
public final class CableSockets {
	private static final SocketReport UNLOADED = new SocketReport(Setting.STEREO, List.of());

	private CableSockets() {
	}

	/**
	 * What each socket of an amplifier or a media player carries.
	 *
	 * @param level the level
	 * @param pos the block
	 * @return the report, or nothing when the block is not loaded or is no amplifier and no media player
	 */
	public static Optional<SocketReport> report(ServerLevel level, BlockPos pos) {
		Optional<Device> device = CableChanges.device(level, pos);
		if (device.isEmpty()) {
			return Optional.empty();
		}
		CableNetwork network = CableNetwork.get(level);
		CableGraph graph = network.graph();
		DevicePos at = CableDevice.pos(pos);
		// shortcut: the stereo flag of the first player stands for the system, until mixers read each voie's player
		Optional<DevicePos> player = graph.systems().playerOf(at);
		boolean stereo = stereo(level.getBlockState(CableDevice.blockPos(player.orElse(at))));
		return SocketReports.of(graph, new Signals(graph).systemFlow(at), at, device.get(), stereo,
				AmpPower.loads(network, level, at));
	}

	/**
	 * What the sockets of a device carry, block by block: the whole table of a mixer block, from the left seen from the
	 * front, or just the block for any other device.
	 *
	 * @param level the level
	 * @param pos the block
	 * @return a report per block, with no line for a table's block that is not loaded; none when there is no device
	 */
	public static List<SocketReport> reports(ServerLevel level, BlockPos pos) {
		return CableNetwork.get(level).graph().systems().table(CableDevice.pos(pos))
				.map(table -> table.blocks().stream().map(CableDevice::blockPos)
						.map(at -> report(level, at).orElse(UNLOADED)).toList())
				.orElseGet(() -> report(level, pos).stream().toList());
	}

	private static boolean stereo(BlockState state) {
		return AudioSourceBlock.showsStereo(state);
	}
}
