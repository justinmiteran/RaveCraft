package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.signal.Flow;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.core.speaker.OutputChannel;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * What every socket rule reads: the cables, the player's signal, the block and the player's layout.
 *
 * @param graph the cables
 * @param flow the signal of the player of the block's system, empty when it has none
 * @param pos the block
 * @param stereo whether that player is in stereo
 * @param loads what each amp output of the system is asked to deliver
 */
record SocketContext(CableGraph graph, Flow flow, DevicePos pos, boolean stereo, Map<SocketRef, ChannelLoad> loads) {
	/**
	 * What a socket of the block leads to.
	 *
	 * @param socket the socket index
	 * @return the chain, or nothing when the socket is free
	 */
	Optional<SocketChain> chain(int socket) {
		return SocketChain.of(graph, new SocketRef(pos, socket));
	}

	/**
	 * The player output whose signal reaches an amp input of the block.
	 *
	 * @param socket the amp input socket
	 * @return the player output, or nothing
	 */
	OptionalInt playerOutput(int socket) {
		return flow.playerOutput(new SocketRef(pos, socket));
	}

	/**
	 * The channel a cabled socket carries for a player output: mono behind a processor output that mixes both inputs,
	 * else what the first speaker plays, or the player's side.
	 *
	 * @param playerOutput the player output, 0 or 1
	 * @param chain the socket's chain
	 * @return the channel
	 */
	Channel channel(int playerOutput, SocketChain chain) {
		if (chain.speakers().stream().anyMatch(this::mono)) {
			return Channel.MONO;
		}
		ChannelLayout layout = stereo ? ChannelLayout.STEREO : ChannelLayout.MONO;
		if (chain.first() instanceof Device.Speaker speaker) {
			return of(OutputChannel.of(layout, playerOutput, speaker.model()));
		}
		if (!stereo) {
			return Channel.MONO;
		}
		return playerOutput == 0 ? Channel.LEFT : Channel.RIGHT;
	}

	/** Whether a speaker sounds behind a processor output that mixes both inputs. */
	private boolean mono(DevicePos speaker) {
		return flow.fed().stream().anyMatch(fed -> fed.pos().equals(speaker) && fed.band().mono());
	}

	private static Channel of(OutputChannel channel) {
		return switch (channel) {
			case LEFT -> Channel.LEFT;
			case RIGHT -> Channel.RIGHT;
			case BOTH -> Channel.MONO;
		};
	}

	/**
	 * The warnings that come from the speakers behind a socket staying silent.
	 *
	 * @param chain the socket's chain
	 * @return the warnings
	 */
	Set<SocketWarning> muteWarnings(SocketChain chain) {
		Set<SocketWarning> warnings = EnumSet.noneOf(SocketWarning.class);
		for (DevicePos speaker : chain.speakers()) {
			switch (flow.mute(speaker)) {
				case ON_AMP -> warnings.add(SocketWarning.ACTIVE_ON_AMP);
				case NO_AMP -> warnings.add(SocketWarning.PASSIVE_ON_PLAYER);
				case FED_TWICE -> warnings.add(SocketWarning.FED_TWICE);
				case PROTECTED -> warnings.add(SocketWarning.PROTECTED);
				case LOOP -> warnings.add(SocketWarning.LOOP);
				case PROCESSOR_MUTED -> warnings.add(SocketWarning.OUTPUT_MUTED);
				default -> {
				}
			}
		}
		return warnings;
	}

	/**
	 * A line for a socket with a cable.
	 *
	 * @param socket the socket
	 * @param chain its chain
	 * @param lit whether the signal goes through
	 * @param channel the channel when lit
	 * @param warnings its warnings
	 * @return the line, with the load of the socket when it is an amp output
	 */
	SocketLine line(int socket, SocketChain chain, boolean lit, Channel channel, Set<SocketWarning> warnings) {
		ChannelLoad load = loads.getOrDefault(new SocketRef(pos, socket), ChannelLoad.NONE);
		return new SocketLine(socket, lit, chain.peer(graph), lit ? channel : Channel.NONE, List.copyOf(warnings), load);
	}

	/**
	 * A line for a free socket.
	 *
	 * @param socket the socket
	 * @param warnings its warnings
	 * @return the line
	 */
	static SocketLine free(int socket, Set<SocketWarning> warnings) {
		return new SocketLine(socket, false, new Peer.Free(), Channel.NONE, List.copyOf(warnings), ChannelLoad.NONE);
	}
}
