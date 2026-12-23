package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.amp.GainScale;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

/** The inputs and outputs of an amplifier, one of each per channel; each pair of channels follows its own mode. */
final class AmpSockets {

	private final SocketContext context;
	private final AmpSettings settings;
	private final SocketPlan plan;

	private AmpSockets(SocketContext context, AmpSettings settings, int channels) {
		this.context = context;
		this.settings = settings;
		this.plan = SocketPlan.amplifier(channels);
	}

	/**
	 * The report of an amplifier.
	 *
	 * @param context the amp and its signal
	 * @param model its model
	 * @param settings its settings
	 * @return its inputs, then its outputs
	 */
	static SocketReport of(SocketContext context, AmpModel model, AmpSettings settings) {
		AmpSockets amp = new AmpSockets(context, settings, model.channels());
		List<SocketLine> lines = new ArrayList<>();
		for (int channel = 0; channel < model.channels(); channel++) {
			lines.add(amp.input(channel));
		}
		for (int channel = 0; channel < model.channels(); channel++) {
			lines.add(amp.output(channel));
		}
		// shortcut: the title names pair A-B's mode only; a festival badge per pair comes with its screen restyle (T7)
		Setting setting = switch (settings.mode(0)) {
			case STEREO -> Setting.STEREO;
			case PARALLEL -> Setting.PARALLEL;
			case BRIDGED -> Setting.BRIDGED;
		};
		return new SocketReport(setting, lines);
	}

	private SocketLine input(int input) {
		Set<SocketWarning> warnings = EnumSet.noneOf(SocketWarning.class);
		int socket = inputSocket(input);
		OptionalInt source = context.playerOutput(socket);
		return context.chain(socket).map(chain -> {
			if (input % 2 == 1 && mode(input) != AmpMode.STEREO) {
				warnings.add(SocketWarning.IGNORED_INPUT);
			}
			warnings.addAll(context.muteWarnings(chain));
			return context.line(socket, chain, source.isPresent(), context.channel(source.orElse(0), chain), warnings);
		}).orElseGet(() -> SocketContext.free(socket, warnings));
	}

	/** The mode of the pair of a channel. */
	private AmpMode mode(int channel) {
		return settings.mode(channel / 2);
	}

	private int inputSocket(int input) {
		return plan.socket(Port.AMP_IN, input, Side.NONE);
	}

	private int outputSocket(int channel) {
		return plan.socket(Port.AMP_OUT, channel, Side.NONE);
	}

	private SocketLine output(int channel) {
		int socket = outputSocket(channel);
		return context.chain(socket).map(chain -> {
			OptionalInt source = context.playerOutput(inputSocket(routedInput(channel)));
			Channel carried = context.channel(source.orElse(0), chain);
			return context.line(socket, chain, lit(channel), carried, outputWarnings(channel, chain));
		}).orElseGet(() -> SocketContext.free(socket, EnumSet.noneOf(SocketWarning.class)));
	}

	/** The input the mode of its pair sends to an output channel: its own in stereo, else the pair's first. */
	private int routedInput(int channel) {
		return mode(channel) == AmpMode.STEREO ? channel : channel - channel % 2;
	}

	private boolean lit(int channel) {
		int first = channel - channel % 2;
		boolean signalA = context.playerOutput(inputSocket(first)).isPresent();
		boolean signalB = context.playerOutput(inputSocket(first + 1)).isPresent();
		return settings.on() && gain(channel) != AmpSettings.GAIN_OFF
				&& GainScale.fed(mode(channel), channel % 2, signalA, signalB);
	}

	private int gain(int channel) {
		return settings.gain(channel);
	}

	/** The warnings of a cabled output: its mode, the power switch, its gain, then the speakers behind it. */
	private Set<SocketWarning> outputWarnings(int channel, SocketChain chain) {
		Set<SocketWarning> warnings = EnumSet.noneOf(SocketWarning.class);
		if (channel % 2 == 1 && mode(channel) == AmpMode.BRIDGED) {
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
