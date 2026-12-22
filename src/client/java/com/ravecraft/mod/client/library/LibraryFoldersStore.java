package com.ravecraft.mod.client.library;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.config.ConfigFiles;
import com.ravecraft.mod.core.io.AtomicFiles;
import com.ravecraft.mod.core.library.LibraryFolders;
import com.ravecraft.mod.core.library.LibraryFoldersJson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.minecraft.util.Util;

/** Loads and saves the chosen library folders in the config directory. Errors are logged, never thrown. */
public final class LibraryFoldersStore {
	private LibraryFolders cached;
	/** The last save, so saves run in order. */
	private CompletableFuture<Void> saving = CompletableFuture.completedFuture(null);

	private static Path file() {
		return ConfigFiles.file("library.json");
	}

	/**
	 * The chosen folders, read from their file the first time.
	 *
	 * @return the chosen folders
	 */
	public synchronized LibraryFolders get() {
		if (cached == null) {
			cached = load();
		}
		return cached;
	}

	/**
	 * Keeps {@code folders} at once and saves them off thread, one save after the other.
	 *
	 * @param folders the new chosen folders
	 */
	public synchronized void set(LibraryFolders folders) {
		cached = folders;
		Path file = file();
		String json = LibraryFoldersJson.write(folders);
		saving = saving.thenRunAsync(() -> {
			try {
				AtomicFiles.write(file, json);
			} catch (IOException e) {
				RaveCraft.LOGGER.warn("Could not save the library folders to {}", file, e);
			}
		}, Util.ioPool());
	}

	/** The saved folders; the default ones without a file, none when it is unreadable (it is then kept as {@code .bak}). */
	private LibraryFolders load() {
		Path file = file();
		if (!Files.exists(file)) {
			return LibraryFolders.firstRun(Path.of(System.getProperty("user.home")));
		}
		try {
			return LibraryFoldersJson.read(Files.readString(file, StandardCharsets.UTF_8))
					.orElseThrow(() -> new IOException("not a list of folders"));
		} catch (IOException e) {
			ConfigFiles.keepUnreadable(file, e);
			return LibraryFolders.empty();
		}
	}
}
