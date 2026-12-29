package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.Direction;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import java.util.List;

/**
 * What becomes of a signal entering a device by a socket. The one place that decides it, for {@link SignalFlow} and
 * {@link MixPaths}: a device the graph does not know is walked through as a speaker with two sockets.
 */
sealed interface SignalPassage {
	/** The signal stops here. */
	SignalPassage STOPPED = new Stopped();

	/**
	 * What becomes of a signal entering {@code in}.
	 *
	 * @param graph the cables and devices
	 * @param in the socket it enters by
	 * @param powered whether it left an amplifier: only speakers take it
	 * @return the passage
	 */
	static SignalPassage of(CableGraph graph, SocketRef in, boolean powered) {
		return switch (graph.device(in.pos()).orElse(null)) {
			case null -> through(SocketPlan.SPEAKER, in);
			case Device.Speaker speaker -> through(speaker.plan(), in);
			case Device.MediaPlayer _ -> STOPPED;
			case Device.Amplifier amp -> powered || amp.plan().role(in.socket()).port().direction() == Direction.OUT ? STOPPED
					: new Amplified(AmpRoutes.of(graph, in));
			case Device.Mixer _ -> powered ? STOPPED
					: MixerRoutes.of(graph, in).<SignalPassage>map(Mixed::new).orElse(STOPPED);
			case Device.Processor _ -> powered ? STOPPED : new Processed(ProcessorRoutes.of(graph, in));
			case Device.Splitter splitter -> powered || splitter.plan().role(in.socket()).port().direction() == Direction.OUT
					? STOPPED : copied(splitter.plan(), in);
		};
	}

	/** A splitter copies its input to every output. */
	private static SignalPassage copied(SocketPlan plan, SocketRef in) {
		return new Copied(plan.sockets(Port.SPLITTER_OUT).stream().map(socket -> new SocketRef(in.pos(), socket)).toList());
	}

	/** A speaker passes the signal on by its other linked socket. */
	private static SignalPassage through(SocketPlan plan, SocketRef in) {
		return new Sounded(new SocketRef(in.pos(), plan.partner(in.socket()).orElseThrow()));
	}

	/**
	 * The signal stops: a player, an amplifier output, a mixer socket that is no active voie input, or power into anything
	 * but a speaker.
	 */
	record Stopped() implements SignalPassage {
	}

	/**
	 * A speaker takes the signal, which goes on out of its other socket.
	 *
	 * @param out the other socket
	 */
	record Sounded(SocketRef out) implements SignalPassage {
	}

	/**
	 * A line signal on an amplifier input goes out of the channels its mode routes it to.
	 *
	 * @param channels the channels, none when the mode leaves this input unused
	 */
	record Amplified(List<AmpRoutes.Channel> channels) implements SignalPassage {
		/**
		 * Copies the list.
		 *
		 * @param channels the channels
		 */
		public Amplified {
			channels = List.copyOf(channels);
		}
	}

	/**
	 * A line signal on a system processor input goes out of the outputs whose source takes it.
	 *
	 * @param outputs the outputs, none on an output socket
	 */
	record Processed(List<ProcessorRoutes.Output> outputs) implements SignalPassage {
		/**
		 * Copies the list.
		 *
		 * @param outputs the outputs
		 */
		public Processed {
			outputs = List.copyOf(outputs);
		}
	}

	/**
	 * A line signal on a splitter input goes out of each of its outputs, unchanged.
	 *
	 * @param outputs the output sockets
	 */
	record Copied(List<SocketRef> outputs) implements SignalPassage {
		/**
		 * Copies the list.
		 *
		 * @param outputs the outputs
		 */
		public Copied {
			outputs = List.copyOf(outputs);
		}
	}

	/**
	 * A line signal on an active voie input crosses the mixer table.
	 *
	 * @param route where it goes out
	 */
	record Mixed(MixerRoutes.Route route) implements SignalPassage {
	}
}
