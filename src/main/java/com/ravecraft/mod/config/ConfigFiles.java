package com.ravecraft.mod.config;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.io.AtomicFiles;
import com.ravecraft.mod.core.io.ConfigFolder;
import java.io.IOException;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Where the mod's config files are: {@code config/ravecraft/}. */
public final class ConfigFiles {
	private ConfigFiles() {
	}

	/** Moves the config files of older versions into the folder; must run before any of them is read. */
	public static void init() {
		folder().migrate((file, error) -> RaveCraft.LOGGER.warn("Cannot move {} into the ravecraft config folder: {}",
				file, error.toString()));
	}

	/**
	 * Where a config file of the mod is, whether it exists or not.
	 *
	 * @param name the file name
	 * @return the file, in {@code config/ravecraft/}
	 */
	public static Path file(String name) {
		return folder().file(name);
	}

	/**
	 * A config file could not be read, and the next save will replace it: keeps a copy as {@code <name>.bak}, so the
	 * player can still repair it.
	 *
	 * @param file the unreadable file
	 * @param error why it could not be read
	 */
	public static void keepUnreadable(Path file, Exception error) {
		try {
			RaveCraft.LOGGER.warn("Cannot read {}, starting over; a copy is kept as {}", file,
					AtomicFiles.backup(file).getFileName(), error);
		} catch (IOException e) {
			RaveCraft.LOGGER.warn("Cannot read {} ({}) nor keep a copy of it", file, error.toString(), e);
		}
	}

	private static ConfigFolder folder() {
		return new ConfigFolder(FabricLoader.getInstance().getConfigDir());
	}
}
