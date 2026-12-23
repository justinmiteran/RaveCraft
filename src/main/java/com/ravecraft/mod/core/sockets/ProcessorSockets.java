package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.processor.ProcessorSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.IntStream;

/** The two inputs and four outputs of a system processor, and how its band reads. */
public final class ProcessorSockets {
	private static final int HZ_PER_KHZ = 1000;
	private static final int HZ_PER_TENTH = 100;
	private static final int TENTHS = 10;
	private static final String BETWEEN = " – ";

	private final SocketContext context;
	private final ProcessorSettings settings;

	private ProcessorSockets(SocketContext context, ProcessorSettings settings) {
		this.context = context;
		this.settings = settings;
	}

	/**
	 * The report of a processor. It names no setting: its popup shows no badge.
	 *
	 * @param context the processor and its signal
	 * @param settings what is set on it
	 * @return its six sockets
	 */
	static SocketReport of(SocketContext context, ProcessorSettings settings) {
		ProcessorSockets sockets = new ProcessorSockets(context, settings);
		List<SocketLine> lines = new ArrayList<>();
		lines.add(sockets.input(0));
		lines.add(sockets.input(1));
		IntStream.range(0, ProcessorSettings.OUTPUTS).mapToObj(sockets::output).forEach(lines::add);
		return new SocketReport(Setting.STEREO, lines);
	}

	/**
	 * A frequency as the screens show it: hertz under 1 kHz, else kilohertz with at most one decimal.
	 *
	 * @param hz the frequency, in hertz
	 * @param decimal the decimal separator of the player's language
	 * @return the text, such as {@code 100 Hz} or {@code 1,2 kHz}
	 */
	public static String hz(int hz, char decimal) {
		if (hz < HZ_PER_KHZ) {
			return hz + " Hz";
		}
		int tenths = Math.round((float) hz / HZ_PER_TENTH);
		String whole = Integer.toString(tenths / TENTHS);
		return (tenths % TENTHS == 0 ? whole : whole + decimal + tenths % TENTHS) + " kHz";
	}

	/**
	 * The band an output lets through, a cut that is off reading as the end of the range.
	 *
	 * @param output the output
	 * @param decimal the decimal separator of the player's language
	 * @return the text, such as {@code 100 Hz – 20 kHz}
	 */
	public static String bandText(ProcessorOutput output, char decimal) {
		int low = output.lowCutHz() == ProcessorOutput.CUT_OFF ? ProcessorOutput.LOW_CUT_MIN : output.lowCutHz();
		int high = output.highCutHz() == ProcessorOutput.CUT_OFF ? ProcessorOutput.HIGH_CUT_MAX : output.highCutHz();
		return hz(low, decimal) + BETWEEN + hz(high, decimal);
	}

	private SocketLine input(int input) {
		int socket = SocketPlan.PROCESSOR.socket(Port.PROCESSOR_IN, 0, input == 0 ? Side.LEFT : Side.RIGHT);
		OptionalInt source = context.playerOutput(socket);
		return context.chain(socket)
				.map(chain -> context.line(socket, chain, source.isPresent(), context.channel(source.orElse(0), chain),
						context.muteWarnings(chain)))
				.orElseGet(() -> SocketContext.free(socket, EnumSet.noneOf(SocketWarning.class)));
	}

	private SocketLine output(int index) {
		int socket = SocketPlan.PROCESSOR.socket(Port.PROCESSOR_OUT, index, Side.NONE);
		ProcessorOutput output = settings.output(index);
		return context.chain(socket).map(chain -> {
			SocketLine line = context.line(socket, chain, lit(output), channel(output, chain), warnings(output, chain));
			return new SocketLine(socket, line.lit(), line.peer(), line.channel(), line.warnings(), ampLoad(chain));
		}).orElseGet(() -> SocketContext.free(socket, EnumSet.noneOf(SocketWarning.class)));
	}

	/** The player output reaching an input, 0 for A and 1 for B. */
	private OptionalInt signal(int input) {
		return context.playerOutput(SocketPlan.PROCESSOR.socket(Port.PROCESSOR_IN, 0, input == 0 ? Side.LEFT : Side.RIGHT));
	}

	private boolean lit(ProcessorOutput output) {
		boolean fed = output.source().takes(0) && signal(0).isPresent() || output.source().takes(1) && signal(1).isPresent();
		return fed && !output.muted() && output.gain() != ProcessorOutput.GAIN_OFF;
	}

	/** Both inputs mixed read as mono; one input reads as its player side. */
	private Channel channel(ProcessorOutput output, SocketChain chain) {
		if (output.source() == ProcessorSource.BOTH) {
			return Channel.MONO;
		}
		return context.channel(signal(output.source() == ProcessorSource.A ? 0 : 1).orElse(0), chain);
	}

	private Set<SocketWarning> warnings(ProcessorOutput output, SocketChain chain) {
		Set<SocketWarning> warnings = EnumSet.noneOf(SocketWarning.class);
		if (output.muted()) {
			warnings.add(SocketWarning.OUTPUT_MUTED);
		}
		if (output.gain() == ProcessorOutput.GAIN_OFF) {
			warnings.add(SocketWarning.CHANNEL_OFF);
		}
		warnings.addAll(context.muteWarnings(chain));
		return warnings;
	}

	/** The heavier load of the amp outputs an output feeds, read in the mode of the input's pair, when an amplifier is plugged into it. */
	private ChannelLoad ampLoad(SocketChain chain) {
		if (!(chain.first() instanceof Device.Amplifier amp)
				|| amp.plan().role(chain.far().socket()).port() != Port.AMP_IN) {
			return ChannelLoad.NONE;
		}
		int input = amp.plan().role(chain.far().socket()).number();
		int first = input - input % 2;
		// the input's pair decides; unlike AmpRoutes, a pair's second input still shows the pair's load
		List<Integer> channels = amp.settings().mode(input / 2) == AmpMode.STEREO ? List.of(input) : List.of(first, first + 1);
		return channels.stream()
				.map(ch -> context.loads().getOrDefault(new SocketRef(chain.far().pos(),
						amp.plan().socket(Port.AMP_OUT, ch, Side.NONE)), ChannelLoad.NONE))
				.max(Comparator.comparingDouble(ChannelLoad::demandWatts)).orElse(ChannelLoad.NONE);
	}
}
