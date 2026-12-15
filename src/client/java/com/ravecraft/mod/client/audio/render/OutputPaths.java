package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.cable.RoutedPath;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * The ways the stream reaches one output through mixer tables: told by the server, built into {@link PathRender}s
 * on the client thread only when they change, so that their filters keep their state, and played by the audio thread.
 */
final class OutputPaths {
	/** Client thread: the paths last told, and those the renders were built for. */
	private List<RoutedPath> told = List.of();
	private List<RoutedPath> built = List.of();
	/** Written on the client thread, read on the audio thread; empty: the output plays its channel. */
	private volatile List<PathRender> renders = List.of();

	/**
	 * Client thread: the paths the server told for this output.
	 *
	 * @param paths its paths, empty when it crosses no table
	 */
	void tell(List<RoutedPath> paths) {
		told = List.copyOf(paths);
	}

	/**
	 * Client thread, each tick: builds the renders of new paths, then publishes the settings of the tables they cross.
	 *
	 * @param level the client's level
	 * @param meters the meters the paths feed
	 */
	void read(ClientLevel level, MixerMeters meters) {
		if (!told.equals(built)) {
			renders = told.stream().map(path -> new PathRender(path, meters)).toList();
			built = told;
		}
		renders.forEach(render -> render.read(level));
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
