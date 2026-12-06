package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.client.library.FolderPicker.PickResult;
import com.ravecraft.mod.client.library.Library;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;

/**
 * The system folder dialog as the folders popup uses it: opened from the user's home, its result brought back to the
 * client thread and handed to a {@link Listener}, unless the request was abandoned or the popup closed meanwhile.
 */
final class FolderDialog {
	private final Library library;
	private final Listener listener;
	/** Bumped when a request is started or abandoned: a result for an older request is ignored. */
	private int request;
	private boolean closed;

	/** Where the result of a pick goes, on the client thread. */
	interface Listener {
		/**
		 * The user chose {@code folder}.
		 *
		 * @param folder the folder chosen
		 */
		void chosen(Path folder);

		/** The user closed the dialog without a choice. */
		void cancelled();

		/** The system dialog cannot open here. */
		void unavailable();
	}

	/**
	 * A dialog for {@code library}'s picker, reporting to {@code listener}.
	 *
	 * @param library the library whose picker opens the dialog
	 * @param listener where the result goes
	 */
	FolderDialog(Library library, Listener listener) {
		this.library = library;
		this.listener = listener;
	}

	/**
	 * Opens the dialog, starting in the user's home.
	 *
	 * @param title the dialog's title
	 */
	void pick(String title) {
		int current = ++request;
		Path home = Path.of(System.getProperty("user.home"));
		library.folderPicker().pick(title, home)
				.thenAccept(result -> Minecraft.getInstance().execute(() -> picked(current, result)));
	}

	/** Stops waiting: the system dialog cannot be closed from here, so its result is ignored. */
	void abandon() {
		request++;
	}

	/** Ignores every result from now on, the popup being gone. */
	void close() {
		closed = true;
		request++;
	}

	/** The dialog of request {@code current} closed with {@code result}. */
	private void picked(int current, PickResult result) {
		if (closed || current != request) {
			return;
		}
		switch (result) {
			case PickResult.Chosen(Path folder) -> listener.chosen(folder);
			case PickResult.Cancelled() -> listener.cancelled();
			case PickResult.Unavailable(String reason) -> {
				RaveCraft.LOGGER.warn("System folder dialog unavailable ({}), using the in-game browser", reason);
				listener.unavailable();
			}
		}
	}
}
