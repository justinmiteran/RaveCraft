package com.ravecraft.mod.core.audio.stream;

import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Predicate;

/**
 * Keeps the output number of each speaker of a media player across notices, so a speaker that stays (or is raised on
 * its tripod) keeps its source and plays on without a gap. A new speaker gets a fresh number.
 */
public final class OutputMatcher {
	private static final int NONE = -1;

	private OutputMatcher() {
	}

	/**
	 * Where a speaker is and what it is.
	 *
	 * @param pos its block
	 * @param kind its model
	 */
	public record Place(DevicePos pos, SpeakerKind kind) {}

	/**
	 * A speaker with its output number.
	 *
	 * @param output its number
	 * @param place the speaker
	 */
	public record Placed(int output, Place place) {}

	/**
	 * Numbers the speakers {@code now}: same place first, then the same model one block straight up or down, then
	 * fresh numbers above every number of {@code before}.
	 *
	 * @param before the speakers last told, with their numbers
	 * @param now the speakers told now, in order
	 * @return the speakers now, in the same order, with their numbers
	 */
	public static List<Placed> match(List<Placed> before, List<Place> now) {
		List<Placed> left = new ArrayList<>(before);
		int[] outputs = new int[now.size()];
		for (int i = 0; i < outputs.length; i++) {
			outputs[i] = take(left, now.get(i)::equals);
		}
		for (int i = 0; i < outputs.length; i++) {
			if (outputs[i] == NONE) {
				outputs[i] = take(left, raised(now.get(i)));
			}
		}
		int fresh = before.stream().mapToInt(Placed::output).max().orElse(NONE) + 1;
		List<Placed> matched = new ArrayList<>();
		for (int i = 0; i < outputs.length; i++) {
			matched.add(new Placed(outputs[i] == NONE ? fresh++ : outputs[i], now.get(i)));
		}
		return matched;
	}

	/** Whether a place is {@code place}'s model one block above or below it. */
	private static Predicate<Place> raised(Place place) {
		return other -> other.kind() == place.kind() && other.pos().x() == place.pos().x()
				&& other.pos().z() == place.pos().z() && Math.abs(other.pos().y() - place.pos().y()) == 1;
	}

	/** Takes out of {@code left} the first speaker whose place passes {@code test}, and returns its number. */
	private static int take(List<Placed> left, Predicate<Place> test) {
		Iterator<Placed> it = left.iterator();
		while (it.hasNext()) {
			Placed placed = it.next();
			if (test.test(placed.place())) {
				it.remove();
				return placed.output();
			}
		}
		return NONE;
	}
}
