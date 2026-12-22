package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.stream.OutputKey;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which outputs of several streams are the same speakers. One of them, the carrier, holds the sound source and plays
 * the sum for all; when it goes, the next one takes the source over.
 */
public final class OutputTwins {
	private static final Comparator<Output> CARRIER_FIRST = Comparator.comparing((Output output) -> !output.held())
			.thenComparing(Output::key);

	private OutputTwins() {
	}

	/**
	 * An output fed by a table.
	 *
	 * @param key the output
	 * @param kind the model of its speakers
	 * @param speakers where they stand
	 * @param leaving whether it fades out
	 * @param held whether it holds the source now
	 */
	public record Output(OutputKey key, SpeakerKind kind, Set<DevicePos> speakers, boolean leaving, boolean held) {
		/**
		 * Copies the positions.
		 *
		 * @param key the output
		 * @param kind the model of its speakers
		 * @param speakers where they stand
		 * @param leaving whether it fades out
		 * @param held whether it holds the source now
		 */
		public Output {
			speakers = Set.copyOf(speakers);
		}
	}

	/** What twins have in common. */
	private record Speakers(SpeakerKind kind, Set<DevicePos> speakers, boolean leaving) {
	}

	/**
	 * Groups the outputs that are the same speakers.
	 *
	 * @param outputs the outputs of one mix
	 * @return the groups, the carrier first in each; an output alone is its own carrier
	 */
	public static List<List<OutputKey>> of(List<Output> outputs) {
		Map<Speakers, List<OutputKey>> groups = new LinkedHashMap<>();
		List<List<OutputKey>> alone = new ArrayList<>();
		for (Output output : outputs.stream().sorted(CARRIER_FIRST).toList()) {
			List<OutputKey> group = groups.computeIfAbsent(
					new Speakers(output.kind(), output.speakers(), output.leaving()), speakers -> new ArrayList<>());
			if (group.stream().anyMatch(key -> key.session() == output.key().session())) {
				alone.add(List.of(output.key()));
			} else {
				group.add(output.key());
			}
		}
		List<List<OutputKey>> all = new ArrayList<>(groups.values().stream().map(List::copyOf).toList());
		all.addAll(alone);
		return List.copyOf(all);
	}

	/**
	 * Whether an output takes over the voice of its carrier: the carrier went away, or fades out without it. Twins
	 * that fade out together keep their carrier, and a carrier that already faded out is not heard again.
	 *
	 * @param leaving whether the output fades out
	 * @param carrierStays whether the carrier is still an output of the mix
	 * @param carrierLeaving whether the carrier fades out
	 * @param carrierGone whether the carrier faded out
	 * @return whether the voice changes hands
	 */
	public static boolean takesOver(boolean leaving, boolean carrierStays, boolean carrierLeaving,
			boolean carrierGone) {
		boolean silent = leaving && carrierGone;
		return !silent && (!carrierStays || carrierLeaving && !leaving);
	}
}
