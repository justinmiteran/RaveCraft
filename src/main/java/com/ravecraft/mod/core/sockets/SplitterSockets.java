package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import java.util.EnumSet;
import java.util.OptionalInt;
import java.util.stream.IntStream;

/** The input and four outputs of a line splitter: each cabled socket carries what the input gets. */
final class SplitterSockets {
	private SplitterSockets() {
	}

	/**
	 * The report of a splitter. It names no setting: its popup shows no badge.
	 *
	 * @param context the splitter and its signal
	 * @return its five sockets
	 */
	static SocketReport of(SocketContext context) {
		OptionalInt source = context.playerOutput(SocketPlan.SPLITTER.socket(Port.SPLITTER_IN, 0, Side.NONE));
		return new SocketReport(Setting.STEREO,
				IntStream.range(0, SocketPlan.SPLITTER.size()).mapToObj(socket -> line(context, socket, source)).toList());
	}

	private static SocketLine line(SocketContext context, int socket, OptionalInt source) {
		return context.chain(socket)
				.map(chain -> context.line(socket, chain, source.isPresent(), context.channel(source.orElse(0), chain),
						context.muteWarnings(chain)))
				.orElseGet(() -> SocketContext.free(socket, EnumSet.noneOf(SocketWarning.class)));
	}
}
