package com.ravecraft.mod.core.library;

import com.ravecraft.mod.core.library.LibraryFolders.Result;

/**
 * What the folders popup does after adding or excluding a folder: whether it saves the new lists, and which message it
 * shows.
 *
 * @param save whether the new lists are saved
 * @param key the message's key under {@code folders.}, empty when the message stays as it is
 * @param warning whether the message is a warning
 */
public record FolderOutcome(boolean save, String key, boolean warning) {
	private static final FolderOutcome NOTHING = new FolderOutcome(false, "", false);
	private static final String FULL = "full";

	/**
	 * The outcome of adding a folder.
	 *
	 * @param result how the add went
	 * @return what to save and say
	 */
	public static FolderOutcome ofAdd(Result result) {
		return switch (result) {
			case ADDED -> saved("added");
			case REPLACED_CHILDREN -> saved("replaced");
			case DUPLICATE -> warned("duplicate");
			case INSIDE_EXISTING -> warned("inside_existing");
			case FULL -> warned(FULL);
			case OUTSIDE_CHOSEN -> NOTHING;
		};
	}

	/**
	 * The outcome of excluding a subfolder.
	 *
	 * @param result how the exclusion went
	 * @return what to save and say
	 */
	public static FolderOutcome ofExclude(Result result) {
		return switch (result) {
			case ADDED -> saved("excluded");
			case REPLACED_CHILDREN -> saved("excluded_replaced");
			case DUPLICATE -> warned("already_excluded");
			case INSIDE_EXISTING -> warned("inside_excluded");
			case FULL -> warned(FULL);
			case OUTSIDE_CHOSEN -> NOTHING;
		};
	}

	/**
	 * Whether there is a message to show.
	 *
	 * @return false when the message stays as it is
	 */
	public boolean hasMessage() {
		return !key.isEmpty();
	}

	private static FolderOutcome saved(String key) {
		return new FolderOutcome(true, key, false);
	}

	private static FolderOutcome warned(String key) {
		return new FolderOutcome(false, key, true);
	}
}
