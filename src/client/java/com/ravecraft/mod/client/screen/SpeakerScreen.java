package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.ClientParts;
import com.ravecraft.mod.client.SessionParts;
import com.ravecraft.mod.client.screen.widget.ControlRow;
import com.ravecraft.mod.client.screen.widget.PlayerBand;
import com.ravecraft.mod.client.screen.widget.QueuePanel;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.speaker.SpeakerLayout;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import com.ravecraft.mod.network.payload.SpeakerStatePayload;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The speaker's screen, a vanilla-style window: the player band on the speaker's fabric, the controls, the library
 * on the left (source tabs, search and tree) and the shared queue on the right. Its size follows the screen's (see
 * {@link SpeakerLayout}). It watches the speaker's state while open and closes when the server says it is gone or out of reach.
 */
public final class SpeakerScreen extends Screen {
	private static final int BAND_Y = 17;
	private static final int CONTROLS_Y = 65;
	private static final int MODE_Y = 3;

	private final SessionParts session;
	private final ClientParts client;
	private final UUID speakerId;
	/** Where the band's fabric colour comes from, found once when the screen opens. */
	private final SpeakerFabric fabric;
	private final LibraryColumn library;
	private SpeakerLayout layout = SpeakerLayout.of(0, 0);
	private int left;
	private int top;
	private ControlRow controls;
	private QueuePanel queue;
	private Button clearButton;
	private @Nullable SpeakerStatePayload shownState;
	/** The {@code Folders…} popup while it is open; it then gets all the input. */
	private @Nullable FoldersPopup folders;

	/**
	 * The screen of speaker {@code speakerId}, titled {@code title}.
	 *
	 * @param session the state of the connection
	 * @param client the state of the client: the player's music library and screen preferences
	 * @param speakerId the speaker
	 * @param title the screen's title
	 */
	public SpeakerScreen(SessionParts session, ClientParts client, UUID speakerId, Component title) {
		super(title);
		this.session = session;
		this.client = client;
		this.speakerId = speakerId;
		this.fabric = SpeakerFabric.find(speakerId);
		this.library = new LibraryColumn(client, session, speakerId);
		// A state kept from an earlier opening may be stale: wait for the one the server sends on watching.
		session.speakerStates().forget(speakerId);
	}

	/**
	 * The speaker this screen controls.
	 *
	 * @return the speaker's id
	 */
	public UUID speakerId() {
		return speakerId;
	}

	@Override
	protected void init() {
		layout = SpeakerLayout.of(width, height);
		left = (width - layout.width()) / 2;
		top = (height - layout.height()) / 2;
		addRenderableWidget(new PlayerBand(left + 7, top + BAND_Y, layout.bandWidth(), speakerId,
				session.speakerStates(), fabric::colour));
		controls = new ControlRow(left, top + CONTROLS_Y, layout.controlsWidth(), speakerId, this::addRenderableWidget);
		controls.addModeButton(left + layout.width() - 7, top + MODE_Y, this::addRenderableWidget);
		library.build(layout, left, top, this::addRenderableWidget, this::openFolders);
		var q = layout.queue();
		queue = addRenderableWidget(new QueuePanel(left + q.x(), top + q.y(), q.w(), q.h(), speakerId));
		int buttonW = (q.w() - 4) / 2;
		clearButton = addRenderableWidget(Button.builder(Component.translatable(SpeakerSprites.KEY + "clear"),
						b -> SpeakerStates.send(speakerId, Command.CLEAR))
				.bounds(left + q.x(), top + layout.buttonsY(), buttonW, layout.buttonsHeight()).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
				.bounds(left + q.x() + q.w() - buttonW, top + layout.buttonsY(), buttonW, layout.buttonsHeight()).build());
		shownState = null;
		if (folders != null) {
			folders.layout(width, height);
		}
		SpeakerStates.watch(speakerId, true);
		tick();
	}

	/** Opens the {@code Folders…} popup, which reloads the library whenever the chosen folders change. */
	public void openFolders() {
		if (folders == null) {
			clearFocus();
			folders = new FoldersPopup(this, client.library(), this::reloadLibrary);
			folders.layout(width, height);
		}
	}

	/** Closes the {@code Folders…} popup, back to the speaker screen. */
	public void closeFolders() {
		if (folders != null) {
			folders.close();
			folders = null;
		}
	}

	/** Lists the chosen folders again, after they changed. */
	public void reloadLibrary() {
		library.reload();
	}

	/**
	 * The library column (search field and tree), in screen coordinates.
	 *
	 * @return the library column's area
	 */
	public ScreenRectangle libraryArea() {
		var lib = layout.library();
		return new ScreenRectangle(left + lib.x(), top + lib.y(), lib.w(), lib.h());
	}

	@Override
	public void removed() {
		super.removed();
		closeFolders();
		library.close();
		SpeakerStates.watch(speakerId, false);
	}

	@Override
	public void tick() {
		SpeakerStatePayload state = session.speakerStates().get(speakerId).orElse(null);
		if (state != shownState) {
			shownState = state;
			queue.show(state);
		}
		controls.update(state, state != null && state.powered());
		clearButton.active = state != null && !state.entries().isEmpty();
		library.tick();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (folders != null) {
			// Escape closes the popup only; nothing reaches the screen underneath.
			if (event.isEscape()) {
				closeFolders();
			} else {
				folders.keyPressed(event);
			}
			return true;
		}
		if (super.keyPressed(event)) {
			return true;
		}
		if (minecraft.options.keyInventory.matches(event) && !library.typing()) {
			onClose();
			return true;
		}
		return false;
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (folders != null) {
			folders.keyReleased(event);
			return true;
		}
		return super.keyReleased(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		return folders != null || super.charTyped(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (folders != null) {
			folders.mouseClicked(event, doubleClick);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (folders != null) {
			folders.mouseReleased(event);
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (folders != null) {
			folders.mouseDragged(event, dx, dy);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (folders != null) {
			folders.mouseScrolled(x, y, scrollX, scrollY);
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.WINDOW, left, top, layout.width(),
				layout.height());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		// Under the popup, nothing is hovered.
		int screenX = folders != null ? -1 : mouseX;
		int screenY = folders != null ? -1 : mouseY;
		var lib = layout.library();
		var q = layout.queue();
		graphics.text(font, SpeakerSprites.fit(font, title.getString(), Math.max(0, layout.titleWidth() - controls.titleReserve())), left + 8, top + 6,
				SpeakerSprites.LABEL, false);
		graphics.text(font, Component.translatable(SpeakerSprites.KEY + "library"), left + lib.x() + 1,
				top + lib.y() - 10, SpeakerSprites.LABEL, false);
		graphics.text(font, Component.translatable(SpeakerSprites.KEY + "queue"), left + q.x() + 1,
				top + layout.queueLabelY(), SpeakerSprites.LABEL, false);
		super.extractRenderState(graphics, screenX, screenY, a);
		if (folders != null) {
			folders.extract(graphics, mouseX, mouseY, a);
		}
	}
}
