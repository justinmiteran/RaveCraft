package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.amp.GainScale;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.EnumSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

/** The two inputs and two outputs of an amplifier. */
final class AmpSockets {

	private final SocketContext context;
	private final AmpSettings settings;

	private AmpSockets(SocketContext context, AmpSettings settings) {
		this.context = context;
		this.settings = settings;
	}

	/**
	 * The report of an amplifier.
	 *
	 * @param context the amp and its signal
	 * @param settings its settings
	 * @return its four sockets
	 */
	static SocketReport of(SocketContext context, AmpSettings settings) {
		AmpSockets amp = new AmpSockets(context, settings);
		Setting setting = switch (settings.mode()) {
			case STEREO -> Setting.STEREO;
			case PARALLEL -> Setting.PARALLEL;
			case BRIDGED -> Setting.BRIDGED;
		};
		return new SocketReport(setting, List.of(amp.input(0), amp.input(1), amp.output(0), amp.output(1)));
	}

	private SocketLine input(int input) {
		Set<SocketWarning> warnings = EnumSet.noneOf(SocketWarning.class);
		int socket = inputSocket(input);
		OptionalInt source = context.playerOutput(socket);
		return context.chain(socket).map(chain -> {
			if (input == 1 && settings.mode() != AmpMode.STEREO) {
				warnings.add(SocketWarning.IGNORED_INPUT);
			}
			warnings.addAll(context.muteWarnings(chain));
			return context.line(socket, chain, source.isPresent(), context.channel(source.orElse(0), chain), warnings);
		}).orElseGet(() -> SocketContext.free(socket, warnings));
	}

	private static int inputSocket(int input) {
		return SocketPlan.AMPLIFIER.socket(Port.AMP_IN, input, Side.NONE);
	}

	private static int outputSocket(int channel) {
		return SocketPlan.AMPLIFIER.socket(Port.AMP_OUT, channel, Side.NONE);
	}

	private SocketLine output(int channel) {
		int socket = outputSocket(channel);
		return context.chain(socket).map(chain -> {
			OptionalInt source = context.playerOutput(inputSocket(routedInput(channel)));
			Channel carried = context.channel(source.orElse(0), chain);
			return context.line(socket, chain, lit(channel), carried, outputWarnings(channel, chain));
		}).orElseGet(() -> SocketContext.free(socket, EnumSet.noneOf(SocketWarning.class)));
	}

	/** The input the mode sends to an output channel. */
	private int routedInput(int channel) {
		return settings.mode() == AmpMode.STEREO ? channel : 0;
	}

	private boolean lit(int channel) {
		boolean signalA = context.playerOutput(0).isPresent();
		boolean signalB = context.playerOutput(1).isPresent();
		return settings.on() && gain(channel) != AmpSettings.GAIN_OFF
				&& GainScale.fed(settings.mode(), channel, signalA, signalB);
	}

	private int gain(int channel) {
		return channel == 0 ? settings.gainA() : settings.gainB();
	}

	/** The warnings of a cabled output: its mode, the power switch, its gain, then the speakers behind it. */
	private Set<SocketWarning> outputWarnings(int channel, SocketChain chain) {
		Set<SocketWarning> warnings = EnumSet.noneOf(SocketWarning.class);
		if (channel == 1 && settings.mode() == AmpMode.BRIDGED) {
			warnings.add(SocketWarning.CUT_OUTPUT);
		}
		if (!settings.on()) {
			warnings.add(SocketWarning.AMP_OFF);
		}
		if (gain(channel) == AmpSettings.GAIN_OFF) {
			warnings.add(SocketWarning.CHANNEL_OFF);
		}
		warnings.addAll(context.muteWarnings(chain));
		switch (context.loads().getOrDefault(new SocketRef(context.pos(), outputSocket(channel)), ChannelLoad.NONE).state()) {
			case CLIPPING -> warnings.add(SocketWarning.OVERLOAD);
			case PROTECTED -> warnings.add(SocketWarning.PROTECTED);
			case NORMAL -> {
			}
		}
		return warnings;
	}
}
