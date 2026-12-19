package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.cable.device.SocketPlan;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** The two outputs of a media player. */
final class PlayerSockets {
	private PlayerSockets() {
	}

	/**
	 * The report of a player.
	 *
	 * @param context the player and its signal
	 * @return its two outputs
	 */
	static SocketReport of(SocketContext context) {
		Setting setting = context.stereo() ? Setting.STEREO : Setting.MONO;
		return new SocketReport(setting, List.of(line(context, 0), line(context, 1)));
	}

	private static SocketLine line(SocketContext context, int socket) {
		return context.chain(socket)
				.map(chain -> context.line(socket, chain, lit(context, socket), context.channel(socket, chain),
						context.muteWarnings(chain)))
				.orElseGet(() -> SocketContext.free(socket, sideMissing(context, socket)));
	}

	/** Whether a speaker or an amp input gets this output's signal. */
	private static boolean lit(SocketContext context, int socket) {
		return !context.flow().output(socket).isEmpty() || context.flow().ampInputs().containsValue(socket);
	}

	private static Set<SocketWarning> sideMissing(SocketContext context, int socket) {
		Set<SocketWarning> warnings = EnumSet.noneOf(SocketWarning.class);
		if (context.stereo() && context.chain(SocketPlan.PLAYER.partner(socket).orElseThrow()).isPresent()) {
			warnings.add(SocketWarning.SIDE_MISSING);
		}
		return warnings;
	}
}
