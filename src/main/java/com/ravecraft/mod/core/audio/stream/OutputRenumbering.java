package com.ravecraft.mod.core.audio.stream;

import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups.Group;
import com.ravecraft.mod.core.audio.stream.GroupMatcher.Numbered;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * How a media player's outputs follow a new grouping of its speakers: which number each group plays under, which
 * outputs fade out and which go at once. Fresh numbers start above every output still present, the fading ones
 * included, so a fade-out is never cut short by a new group taking its number.
 */
public final class OutputRenumbering {
	private OutputRenumbering() {
	}

	/**
	 * What the outputs become.
	 *
	 * @param groups the groups now, with their numbers and crossfades
	 * @param fadeOut the numbers of the groups that left: their outputs fade out
	 * @param drop the numbers of outputs with no group, not fading: they go at once
	 */
	public record Plan(List<Numbered> groups, Set<Integer> fadeOut, Set<Integer> drop) {
		/**
		 * Copies the collections.
		 *
		 * @param groups the groups now
		 * @param fadeOut the outputs to fade out
		 * @param drop the outputs to drop
		 */
		public Plan {
			groups = List.copyOf(groups);
			fadeOut = Set.copyOf(fadeOut);
			drop = Set.copyOf(drop);
		}
	}

	/**
	 * Numbers the groups {@code now} against the groups {@code before} and the outputs present.
	 *
	 * @param before the groups last told, with their numbers
	 * @param now the groups told now, in order
	 * @param present the numbers of every output present, the fading ones included
	 * @param fading the numbers of the outputs already fading out
	 * @return the groups now, the outputs to fade out and the outputs to drop
	 */
	public static Plan plan(List<Numbered> before, List<Group> now, Set<Integer> present, Set<Integer> fading) {
		int firstFresh = present.stream().mapToInt(Integer::intValue).max().orElse(-1) + 1;
		GroupMatcher.Result result = GroupMatcher.match(before, now, firstFresh);
		Set<Integer> drop = new HashSet<>(present);
		result.now().forEach(group -> drop.remove(group.output()));
		drop.removeAll(fading);
		drop.removeAll(result.left());
		return new Plan(result.now(), result.left(), drop);
	}
}
