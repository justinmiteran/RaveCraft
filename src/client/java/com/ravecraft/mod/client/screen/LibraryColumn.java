package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.ClientParts;
import com.ravecraft.mod.client.SessionParts;
import com.ravecraft.mod.client.screen.widget.IconButton;
import com.ravecraft.mod.client.screen.widget.IndexedSource;
import com.ravecraft.mod.client.screen.widget.LibraryTree;
import com.ravecraft.mod.client.screen.widget.QueueTarget;
import com.ravecraft.mod.client.screen.widget.SourceTabs;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.library.LocalFolderSource;
import com.ravecraft.mod.core.library.MusicSource;
import com.ravecraft.mod.core.library.UnavailableSource;
import com.ravecraft.mod.core.speaker.SpeakerLayout;
import com.ravecraft.mod.core.speaker.SpeakerLayout.Rect;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The library column of the speaker screen: source tabs on the window's edge, the search field with the refresh and
 * view buttons, the tree, the {@code Choose a folder…} button shown over an empty tree, and {@code Folders…} at the
 * bottom. The search text and the view outlive a rebuild of the screen (resize).
 */
final class LibraryColumn {
	/** Odd, like every icon button, so the 9 px icons sit exactly in the middle of the button's face. */
	private static final int SEARCH_H = 15;
	private static final int CHOOSE_H = 14;

	private final ClientParts client;
	private final SessionParts session;
	private final UUID speakerId;
	/** Whether the library shows the flat list instead of the tree; kept for the game session. */
	private boolean flatView;
	/** The search text, kept when the screen is rebuilt (resize). */
	private String filter = "";
	private LibraryTree library;
	private EditBox search;
	private Button chooseButton;
	private IconButton viewButton;

	/**
	 * The library column of speaker {@code speakerId}'s screen, in the view the player last chose.
	 *
	 * @param client the player's music library and screen preferences
	 * @param session the speakers' states and the local playback, where tracks are queued
	 * @param speakerId the speaker
	 */
	LibraryColumn(ClientParts client, SessionParts session, UUID speakerId) {
		this.client = client;
		this.session = session;
		this.speakerId = speakerId;
		this.flatView = client.screenPreferences().flatView();
	}

	/**
	 * Builds the column's widgets, closing the tree of an earlier build.
	 *
	 * @param layout the screen's layout
	 * @param left the window's left edge
	 * @param top the window's top edge
	 * @param add adds a widget to the screen
	 * @param openFolders opens the {@code Folders…} popup
	 */
	void build(SpeakerLayout layout, int left, int top, Consumer<AbstractWidget> add, Runnable openFolders) {
		List<MusicSource> sources = List.of(new LocalFolderSource(() -> client.library().folders().get().paths(),
				() -> client.library().folders().get().excluded()),
				new UnavailableSource("usb"), new UnavailableSource("stream"));
		Rect lib = layout.library();
		int libX = left + lib.x();
		int libY = top + lib.y();
		int treeY = libY + SEARCH_H + 2;
		add.accept(new SourceTabs(left, libY, sources, 0));
		buildSearch(libX, libY, lib.w(), add);
		if (library != null) {
			library.close(); // the screen is being rebuilt (resize)
		}
		library = new LibraryTree(libX, treeY, lib.w(), lib.h() - (treeY - libY),
				new IndexedSource(sources.get(0), client.library().index(), client.library().trackInfos()),
				new QueueTarget(speakerId, session.speakerStates(), session.localPlayback()));
		library.setFilter(filter);
		library.setFlat(flatView);
		add.accept(library);
		buildIconButtons(libX, libY, lib.w(), add);
		chooseButton = Button.builder(Component.translatable(SpeakerSprites.KEY + "choose_folder"),
				b -> openFolders.run()).bounds(libX + 6, treeY + 20, lib.w() - 12, CHOOSE_H).build();
		chooseButton.visible = false;
		add.accept(chooseButton);
		add.accept(Button.builder(Component.translatable(SpeakerSprites.KEY + "folders"), b -> openFolders.run())
				.bounds(libX, top + layout.buttonsY(), lib.w(), layout.buttonsHeight()).build());
	}

	/** The search field; the tree comes next in the focus order, then the buttons right of the field. */
	private void buildSearch(int libX, int libY, int libW, Consumer<AbstractWidget> add) {
		Component label = Component.translatable(SpeakerSprites.KEY + "search");
		search = new EditBox(Minecraft.getInstance().font, libX, libY, libW - 2 * SEARCH_H - 4, SEARCH_H, label);
		search.setHint(label);
		search.setValue(filter);
		search.setResponder(text -> {
			filter = text;
			library.setFilter(text);
		});
		add.accept(search);
	}

	/** The refresh and view buttons, right of the search field. */
	private void buildIconButtons(int libX, int libY, int libW, Consumer<AbstractWidget> add) {
		add.accept(new IconButton(libX + libW - 2 * SEARCH_H - 2, libY, SEARCH_H, SpeakerSprites.REFRESH,
				Component.translatable(SpeakerSprites.KEY + "refresh"), this::reload));
		viewButton = new IconButton(libX + libW - SEARCH_H, libY, SEARCH_H, viewIcon(), viewLabel(), this::toggleView);
		add.accept(viewButton);
	}

	/** Lists the chosen folders again, after they changed. */
	void reload() {
		library.reload();
	}

	/** Shows {@code Choose a folder…} while the library is empty. */
	void tick() {
		chooseButton.visible = library.isEmptyLibrary();
	}

	/**
	 * Whether the search field takes the keys typed.
	 *
	 * @return true while it has the focus
	 */
	boolean typing() {
		return search.canConsumeInput();
	}

	/** Stops the tree's background work, the screen being gone. */
	void close() {
		library.close();
	}

	/** The view button shows the current view: the tree or the flat list. */
	private void toggleView() {
		flatView = !flatView;
		client.screenPreferences().flatView(flatView);
		library.setFlat(flatView);
		viewButton.show(viewIcon(), viewLabel());
	}

	private Identifier viewIcon() {
		return flatView ? SpeakerSprites.VIEW_LIST : SpeakerSprites.VIEW_TREE;
	}

	private Component viewLabel() {
		return Component.translatable(SpeakerSprites.KEY + (flatView ? "view.flat" : "view.tree"));
	}
}
