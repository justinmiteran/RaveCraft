package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.block.MediaPlayerBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.cable.CableGraph;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.sockets.SocketReport;
import com.ravecraft.mod.core.sockets.SocketReports;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** The sockets of a block in a level, for the sockets popup. */
public final class CableSockets {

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
		return SocketReports.of(graph, graph.systems().systemFlow(at), at, device.get(), stereo,
				AmpPower.loads(network, level, at));
	}

	private static boolean stereo(BlockState state) {
		return state.hasProperty(MediaPlayerBlock.STEREO) && state.getValue(MediaPlayerBlock.STEREO);
	}
}
