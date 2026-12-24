package com.ravecraft.mod.core.audio.stream;

import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups.Group;
import com.ravecraft.mod.core.audio.stream.OutputMatcher.Placed;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.cable.signal.SpeakerPlace;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Keeps the output number of each group of speakers across notices. A group that is unchanged keeps its number, a
 * single speaker keeps it as {@link OutputMatcher} decides (same place, or raised on its tripod), and any other group
 * gets a fresh number, crossfading from the groups it replaces.
 */
public final class GroupMatcher {
	private static final int NONE = -1;

	private GroupMatcher() {
	}

	/**
	 * A group with its output number.
	 *
	 * @param output its number
	 * @param group the group
	 * @param crossfade whether it replaces groups that left, so it fades in while they fade out
	 */
	public record Numbered(int output, Group group, boolean crossfade) {}

	/**
	 * The numbered groups and the numbers that went away.
	 *
	 * @param now the groups now, in the order given
	 * @param left the numbers of the groups before that no group now kept
	 */
	public record Result(List<Numbered> now, Set<Integer> left) {}

	/**
	 * Numbers the groups {@code now}: an equal group keeps its number, a single keeps it as speakers do, any other
	 * group gets a fresh number above every number of {@code before}.
	 *
	 * @param before the groups last told, with their numbers
	 * @param now the groups told now, in order
	 * @return the groups now with their numbers and crossfades, and the numbers left
	 */
	public static Result match(List<Numbered> before, List<Group> now) {
		return match(before, now, 0);
	}

	/**
	 * Numbers the groups {@code now} as {@link #match(List, List)} does, but gives no fresh number below
	 * {@code firstFresh}: numbers still in use elsewhere (outputs fading out) are never handed out again.
	 *
	 * @param before the groups last told, with their numbers
	 * @param now the groups told now, in order
	 * @param firstFresh the lowest fresh number allowed
	 * @return the groups now with their numbers and crossfades, and the numbers left
	 */
	public static Result match(List<Numbered> before, List<Group> now, int firstFresh) {
		int[] outputs = new int[now.size()];
		Arrays.fill(outputs, NONE);
		List<Numbered> unused = new ArrayList<>(before);
		keepEqual(unused, now, outputs);
		keepSingles(unused, now, outputs);
		Set<Integer> left = new HashSet<>();
		before.forEach(b -> left.add(b.output()));
		Arrays.stream(outputs).forEach(left::remove);
		return new Result(number(before, now, outputs, left, firstFresh), left);
	}

	/** Gives the fresh numbers and decides the crossfades. */
	private static List<Numbered> number(List<Numbered> before, List<Group> now, int[] outputs, Set<Integer> left,
		int firstFresh) {
		int fresh = Math.max(firstFresh, before.stream().mapToInt(Numbered::output).max().orElse(NONE) + 1);
		List<Numbered> numbered = new ArrayList<>();
		for (int i = 0; i < outputs.length; i++) {
			boolean isFresh = outputs[i] == NONE;
			int output = isFresh ? fresh++ : outputs[i];
			numbered.add(new Numbered(output, now.get(i), isFresh && replaces(now.get(i), before, left)));
		}
		return numbered;
	}

	/** Gives each group equal to an unused group before the number of that one. */
	private static void keepEqual(List<Numbered> unused, List<Group> now, int[] outputs) {
		for (int i = 0; i < outputs.length; i++) {
			List<SpeakerPlace> wanted = bare(now.get(i));
			Numbered same = unused.stream().filter(u -> bare(u.group()).equals(wanted)).findFirst().orElse(null);
			if (same != null) {
				outputs[i] = same.output();
				unused.remove(same);
			}
		}
	}

	/** The speakers of a group, whatever blocks the tables they hear have, and wherever those of one block look. */
	private static List<SpeakerPlace> bare(Group group) {
		return group.members().stream().map(place -> new SpeakerPlace(place.pos(), place.kind(), place.channel(),
				place.gainDb(), place.drive(), place.paths().stream().map(RoutedPath::bare).toList(), place.band(),
				place.kind().isWide() ? place.facing() : Facing4.NORTH)).toList();
	}

	/** Matches the groups of one still without a number to the unused groups of one before, like speakers. */
	private static void keepSingles(List<Numbered> unused, List<Group> now, int[] outputs) {
		List<Placed> beforeSingles = new ArrayList<>();
		Set<Integer> offered = new HashSet<>();
		for (Numbered numbered : unused) {
			if (numbered.group().count() == 1) {
				beforeSingles.add(new Placed(numbered.output(), numbered.group().anchor()));
				offered.add(numbered.output());
			}
		}
		List<Integer> indexes = new ArrayList<>();
		List<SpeakerPlace> places = new ArrayList<>();
		for (int i = 0; i < outputs.length; i++) {
			if (outputs[i] == NONE && now.get(i).count() == 1) {
				indexes.add(i);
				places.add(now.get(i).anchor());
			}
		}
		List<Placed> matched = OutputMatcher.match(beforeSingles, places);
		for (int k = 0; k < matched.size(); k++) {
			if (offered.contains(matched.get(k).output())) {
				outputs[indexes.get(k)] = matched.get(k).output();
			}
		}
	}

	/** Whether a group shares a member's position with a group before whose number went away. */
	private static boolean replaces(Group group, List<Numbered> before, Set<Integer> left) {
		Set<DevicePos> positions = new HashSet<>();
		group.members().forEach(m -> positions.add(m.pos()));
		return before.stream().filter(old -> left.contains(old.output()))
			.anyMatch(old -> old.group().members().stream().anyMatch(m -> positions.contains(m.pos())));
	}
}
