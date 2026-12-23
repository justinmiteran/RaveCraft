package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Where the signal of a media player goes.
 *
 * @param fed the speakers that sound, output 0 first, nearest first
 * @param muted the speakers the signal reaches but that stay silent, with the reason
 * @param ampInputs the amplifier, processor and splitter inputs that receive the player's signal, with the player output that feeds each
 * @param loop whether the signal comes back into a mixer table it already crossed: then nothing sounds
 */
public record Flow(List<Fed> fed, Map<DevicePos, Mute> muted, Map<SocketRef, Integer> ampInputs, boolean loop) {
	/**
	 * Copies the inputs.
	 *
	 * @param fed the speakers that sound
	 * @param muted the silent speakers
	 * @param ampInputs the amplifier inputs with a signal, and their player output
	 * @param loop whether the signal loops through a mixer table
	 */
	public Flow {
		fed = List.copyOf(fed);
		muted = Map.copyOf(muted);
		ampInputs = Map.copyOf(ampInputs);
	}

	/**
	 * A flow with no loop.
	 *
	 * @param fed the speakers that sound
	 * @param muted the silent speakers
	 * @param ampInputs the amplifier inputs with a signal, and their player output
	 */
	public Flow(List<Fed> fed, Map<DevicePos, Mute> muted, Map<SocketRef, Integer> ampInputs) {
		this(fed, muted, ampInputs, false);
	}

	/**
	 * The flows of several players of one system, as one: a speaker any of them feeds sounds, with the first player
	 * that reaches it, and is no longer muted.
	 *
	 * @param flows the flows, first wins
	 * @return their union
	 */
	public static Flow merge(List<Flow> flows) {
		Map<DevicePos, Fed> fed = new LinkedHashMap<>();
		Map<DevicePos, Mute> muted = new HashMap<>();
		Map<SocketRef, Integer> inputs = new HashMap<>();
		for (Flow flow : flows) {
			flow.fed().forEach(one -> fed.putIfAbsent(one.pos(), one));
			flow.muted().forEach(muted::putIfAbsent);
			flow.ampInputs().forEach(inputs::putIfAbsent);
		}
		muted.keySet().removeAll(fed.keySet());
		return new Flow(new ArrayList<>(fed.values()), muted, inputs, flows.stream().anyMatch(Flow::loop));
	}

	/**
	 * The speakers of one output.
	 *
	 * @param socket the output
	 * @return its speakers, nearest first
	 */
	public List<DevicePos> output(int socket) {
		return fed.stream().filter(one -> one.output() == socket).map(Fed::pos).toList();
	}

	/**
	 * Every speaker that sounds.
	 *
	 * @return the speakers of output 0, then those of output 1
	 */
	public List<DevicePos> speakers() {
		return fed.stream().map(Fed::pos).toList();
	}

	/**
	 * Whether a speaker sounds, and if not, why.
	 *
	 * @param pos the speaker
	 * @return {@link Mute#NONE} if it sounds, {@link Mute#NO_PLAYER} if the signal never reaches it
	 */
	public Mute mute(DevicePos pos) {
		if (fed.stream().anyMatch(one -> one.pos().equals(pos))) {
			return Mute.NONE;
		}
		return muted.getOrDefault(pos, Mute.NO_PLAYER);
	}

	/**
	 * The amplifiers whose given input receives the player's signal; a processor's input counts too, callers that light
	 * amplifiers check the block.
	 *
	 * @param input 0 for input A, 1 for input B
	 * @return their positions
	 */
	public Set<DevicePos> ampsWithSignal(int input) {
		return ampInputs.keySet().stream().filter(one -> one.socket() == SocketPlan.AMPLIFIER.socket(Port.AMP_IN, input, Side.NONE)).map(SocketRef::pos).collect(Collectors.toSet());
	}

	/**
	 * The player output whose signal reaches an amplifier, processor or splitter input.
	 *
	 * @param input the input
	 * @return 0 or 1, or nothing when no signal reaches it
	 */
	public OptionalInt playerOutput(SocketRef input) {
		Integer output = ampInputs.get(input);
		return output == null ? OptionalInt.empty() : OptionalInt.of(output);
	}
}
