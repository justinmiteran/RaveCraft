package com.ravecraft.mod.client.library;

import com.ravecraft.mod.client.audio.TrackTableStore;

/**
 * The player's music library on this client: the chosen folders, their indexes, the info read from the tracks, the
 * folder dialog and the table of the tracks this player queued. Built once with the client; it reads its files only
 * when first asked.
 */
public final class Library {
	private final LibraryIndexStore index = new LibraryIndexStore();
	private final LibraryFoldersStore folders = new LibraryFoldersStore();
	private final TrackTableStore trackTable = new TrackTableStore();
	private final FolderPicker folderPicker = new FolderPicker(new WindowsFolderDialog());
	private final TrackInfos trackInfos = new TrackInfos();

	/**
	 * The index of each music source.
	 *
	 * @return the indexes
	 */
	public LibraryIndexStore index() {
		return index;
	}

	/**
	 * The folders the player chose.
	 *
	 * @return the chosen folders
	 */
	public LibraryFoldersStore folders() {
		return folders;
	}

	/**
	 * Which file each entry this player queued plays.
	 *
	 * @return the track table
	 */
	public TrackTableStore trackTable() {
		return trackTable;
	}

	/**
	 * The system folder dialog.
	 *
	 * @return the folder picker
	 */
	public FolderPicker folderPicker() {
		return folderPicker;
	}

	/**
	 * The info read from the tracks' tags.
	 *
	 * @return the track infos
	 */
	public TrackInfos trackInfos() {
		return trackInfos;
	}
}
