package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups.Group;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.RoutedPath;
import com.ravecraft.mod.core.cable.SpeakerPlace;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * The ways the stream reaches one output through mixer tables: told by the server, built into {@link PathRender}s
 * on the client thread only when they change, and played by the audio thread. A path told again keeps its render,
 * filters and ramps included; a new one fades in over its first block, and one gone fades out over its last.
 */
// shortcut: going from no path to some (a table plugged in or out) still jumps between the plain channel and the
// faded paths; fade the channel too if that click is heard
final class OutputPaths {
	/** Client thread: the speakers last told. */
	private List<SpeakerPlace> speakers = List.of();
	/** Client thread: the paths last told, and those the renders were built for. */
	private List<RoutedPath> told = List.of();
	private List<RoutedPath> built = List.of();
	/** Written on the client thread, read on the audio thread; empty: the output plays its channel. */
	private volatile List<PathRender> renders = List.of();

	/**
	 * Client thread: the speakers the server told for this output, and their paths.
	 *
	 * @param group its speakers, which share the same paths, none when they cross no table
	 */
	void tell(Group group) {
		speakers = group.members();
		told = List.copyOf(group.paths());
	}

	/**
	 * Client thread: whether the output plays a speaker.
	 *
	 * @param speaker the speaker's block
	 * @return whether it is one of the speakers last told
	 */
	boolean feed(DevicePos speaker) {
		return speakers.stream().anyMatch(place -> place.pos().equals(speaker));
	}

	/**
	 * Client thread: the paths last told.
	 *
	 * @return the paths, empty when it crosses no table
	 */
	List<RoutedPath> told() {
		return told;
	}

	/**
	 * Client thread, each tick: builds the renders of new paths, then publishes the settings of the tables they cross.
	 *
	 * @param level the client's level
	 * @param meters the meters the paths feed
	 */
	void read(ClientLevel level, MixerMeters meters) {
		if (!told.equals(built)) {
			renders = rebuilt(meters);
			built = told;
		} else if (renders.stream().anyMatch(render -> render.done)) {
			renders = renders.stream().filter(render -> !render.done).toList();
		}
		renders.forEach(render -> render.read(level));
	}

	/** The renders of the told paths, kept where the path is unchanged, then those of the paths gone, leaving. */
	private List<PathRender> rebuilt(MixerMeters meters) {
		List<PathRender> old = new ArrayList<>(renders);
		List<PathRender> next = new ArrayList<>();
		for (RoutedPath path : told) {
			PathRender kept = old.stream().filter(render -> !render.leaving && render.path.equals(path)).findFirst()
					.orElseGet(() -> new PathRender(path, meters));
			old.remove(kept);
			next.add(kept);
		}
		old.stream().filter(render -> !render.done).forEach(render -> {
			render.leaving = true;
			next.add(render);
		});
		return List.copyOf(next);
	}

	/**
	 * Audio thread: the paths to play.
	 *
	 * @return the renders, an immutable random-access list
	 */
	List<PathRender> renders() {
		return renders;
	}
}
