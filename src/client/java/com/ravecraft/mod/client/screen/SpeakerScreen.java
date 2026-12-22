package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.ClientParts;
import com.ravecraft.mod.client.SessionParts;
import com.ravecraft.mod.client.audio.SpeakerStates;
import com.ravecraft.mod.client.screen.widget.ControlRow;
import com.ravecraft.mod.client.screen.widget.PlayerBand;
import com.ravecraft.mod.client.screen.widget.QueuePanel;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.sockets.RearPlan;
import com.ravecraft.mod.core.speaker.SpeakerLayout;
import com.ravecraft.mod.network.payload.SpeakerStatePayload;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The speaker's screen, a vanilla-style window: the player band on the speaker's fabric, the controls, the library
 * on the left (source tabs, search and tree) and the shared queue on the right. Its size follows the screen's (see
 * {@link SpeakerLayout}). It watches the speaker's state while open and closes when the server says it is gone or out of reach.
 */
public final class SpeakerScreen extends PopupScreen {
	private static final int BAND_Y = 17;
	private static final int CONTROLS_Y = 65;
	/** The sockets button in the title row, placed like the amplifier's power button. */
	private static final int SOCKETS_SIZE = 15;
	private static final int SOCKETS_DX = 3 + SOCKETS_SIZE;
	private static final int SOCKETS_Y = 3;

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
	/** The placed block the screen was opened from, which has a sockets button; null for a carried speaker. */
	private final @Nullable BlockPos placed;

	/**
	 * The screen of speaker {@code speakerId}, titled {@code title}.
	 *
	 * @param session the state of the connection
	 * @param client the state of the client: the player's music library and screen preferences
	 * @param speakerId the speaker
	 * @param title the screen's title
	 * @param placed the placed media player the screen was opened from, or null
	 */
	public SpeakerScreen(SessionParts session, ClientParts client, UUID speakerId, Component title,
			@Nullable BlockPos placed) {
		super(title);
		this.placed = placed;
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
		PlayerBand band = addRenderableWidget(new PlayerBand(left + 7, top + BAND_Y, layout.bandWidth(), speakerId,
				session.speakerStates(), fabric::colour));
		addRenderableWidget(band.seekBar());
		controls = new ControlRow(left, top + CONTROLS_Y, layout.controlsWidth(), speakerId, this::addRenderableWidget);
		if (placed != null) {
			addRenderableWidget(SocketsPopup.button(left + layout.width() - SOCKETS_DX, top + SOCKETS_Y, SOCKETS_SIZE,
					this::openSockets));
		}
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
		SpeakerStates.watch(speakerId, true);
		tick();
	}

	/** Opens the {@code Folders…} popup, which reloads the library whenever the chosen folders change. */
	public void openFolders() {
		if (!popupOpen()) {
			openPopup(new FoldersPopup(this::closePopup, client.library(), this::reloadLibrary));
		}
	}

	/** Opens the sockets popup of the placed media player. */
	private void openSockets() {
		if (placed != null && !popupOpen()) {
			openPopup(new SocketsPopup(this, placed, title, RearPlan::player));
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
		library.close();
		SpeakerStates.watch(speakerId, false);
	}

	@Override
	public void tick() {
		super.tick();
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
		if (super.keyPressed(event)) {
			return true;
		}
		if (!popupOpen() && minecraft.options.keyInventory.matches(event) && !library.typing()) {
			onClose();
			return true;
		}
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
		var lib = layout.library();
		var q = layout.queue();
		graphics.text(font, SpeakerSprites.fit(font, title.getString(),
				placed == null ? layout.titleWidth() : Math.min(layout.titleWidth(), layout.width() - SOCKETS_DX - 10)), left + 8, top + 6,
				SpeakerSprites.LABEL, false);
		graphics.text(font, Component.translatable(SpeakerSprites.KEY + "library"), left + lib.x() + 1,
				top + lib.y() - 10, SpeakerSprites.LABEL, false);
		graphics.text(font, Component.translatable(SpeakerSprites.KEY + "queue"), left + q.x() + 1,
				top + layout.queueLabelY(), SpeakerSprites.LABEL, false);
		super.extractRenderState(graphics, mouseX, mouseY, a);
	}
}
