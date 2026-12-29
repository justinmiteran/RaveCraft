package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import java.util.List;
import java.util.stream.IntStream;

/**
 * What the LEDs of a line splitter show: whether its input gets a playing signal, and which outputs pass it on to a
 * cable.
 *
 * @param input whether the input gets a signal
 * @param outputs for outputs 1 to 4, whether a cable carries the copy away
 */
public record SplitterLeds(boolean input, List<Boolean> outputs) {
	/** How many outputs a splitter has. */
	public static final int OUTPUTS = SocketPlan.SPLITTER.sockets(Port.SPLITTER_OUT).size();

	/**
	 * Copies the outputs.
	 *
	 * @param input whether the input gets a signal
	 * @param outputs whether each output carries it
	 */
	public SplitterLeds {
		outputs = List.copyOf(outputs);
	}

	/**
	 * The LEDs of the splitter at {@code pos}.
	 *
	 * @param graph the cables
	 * @param playing where the signal of the playing players goes
	 * @param pos the splitter
	 * @return its LEDs
	 */
	public static SplitterLeds of(CableGraph graph, Flow playing, DevicePos pos) {
		boolean input = playing.playerOutput(
				new SocketRef(pos, SocketPlan.SPLITTER.socket(Port.SPLITTER_IN, 0, Side.NONE))).isPresent();
		return new SplitterLeds(input, IntStream.range(0, OUTPUTS).mapToObj(output -> input && graph.at(
				new SocketRef(pos, SocketPlan.SPLITTER.socket(Port.SPLITTER_OUT, output, Side.NONE))).isPresent())
				.toList());
	}
}
