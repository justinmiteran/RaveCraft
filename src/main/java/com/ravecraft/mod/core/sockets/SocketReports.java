package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.signal.Flow;
import java.util.Map;
import java.util.Optional;

/** Builds the socket report of a block, for the sockets popup. */
public final class SocketReports {
	private SocketReports() {
	}

	/**
	 * What each socket of an amplifier, a media player, a mixer block, a system processor or a line splitter
	 * carries.
	 *
	 * @param graph the cables
	 * @param flow the signal of the player of the block's system; an empty flow when it has none
	 * @param pos the block
	 * @param device the block as a device, even when no cable holds it
	 * @param stereo whether that player is in stereo
	 * @param loads what each amp output of the system is asked to deliver
	 * @return the report, or nothing for a speaker
	 */
	public static Optional<SocketReport> of(CableGraph graph, Flow flow, DevicePos pos, Device device, boolean stereo,
			Map<SocketRef, ChannelLoad> loads) {
		SocketContext context = new SocketContext(graph, flow, pos, stereo, loads);
		return switch (device) {
			case Device.Amplifier amp -> Optional.of(AmpSockets.of(context, amp.model(), amp.settings()));
			case Device.MediaPlayer _ -> Optional.of(PlayerSockets.of(context));
			case Device.Mixer mixer -> Optional.of(MixerSockets.of(context, mixer));
			case Device.Processor processor -> Optional.of(ProcessorSockets.of(context, processor.settings()));
			case Device.Splitter _ -> Optional.of(SplitterSockets.of(context));
			case Device.Speaker _ -> Optional.empty();
		};
	}
}
