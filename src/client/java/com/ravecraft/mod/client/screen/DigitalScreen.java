package com.ravecraft.mod.client.screen;

import static com.ravecraft.mod.client.screen.DigitalLayout.BANK_H;
import static com.ravecraft.mod.client.screen.DigitalLayout.BANK_SHOWN;
import static com.ravecraft.mod.client.screen.DigitalLayout.BANK_X;
import static com.ravecraft.mod.client.screen.DigitalLayout.BANK_Y;
import static com.ravecraft.mod.client.screen.DigitalLayout.PAGE_TITLE;
import static com.ravecraft.mod.client.screen.DigitalLayout.PAGE_X;
import static com.ravecraft.mod.client.screen.DigitalLayout.PAGE_Y;
import static com.ravecraft.mod.client.screen.DigitalLayout.WINDOW_H;
import static com.ravecraft.mod.client.screen.DigitalLayout.WINDOW_W;
import static com.ravecraft.mod.client.screen.MixerLayout.MASTER_W;
import static com.ravecraft.mod.client.screen.MixerLayout.STRIP_W;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.audio.render.PflSelection;
import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.client.screen.widget.HorizontalBar;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.mixer.TableStrip;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * A digital mixer table's screen. At the top, a page of the chosen strip, or the table's effects or scenes; at the bottom, the
 * strips of a layer, voies, Aux and Matrices or DCA, and the Master. Pressing a strip chooses it.
 */
public class DigitalScreen extends TableScreen {
	private static final int TITLE = 0xFFFFFFFF;

	private final StripSelection selection = new StripSelection();
	private @Nullable DigitalPage panel;

	/**
	 * The screen of the table the digital mixer block at {@code pos} belongs to.
	 *
	 * @param pos a block of the table
	 * @param title the title
	 * @param meters the client's mixer meters
	 * @param pfl the voies listened to in the headphones, cleared when the screen closes
	 */
	public DigitalScreen(BlockPos pos, Component title, MixerMeters meters, PflSelection pfl) {
		super(pos, title, meters, pfl);
	}

	@Override
	int leastWidth() {
		return WINDOW_W;
	}

	@Override
	int leastHeight() {
		return WINDOW_H;
	}

	@Override
	Frame place() {
		selection.settle(table());
		return new Frame(Math.max(0, (width - WINDOW_W) / 2), Math.max(0, (height - WINDOW_H) / 2), WINDOW_W, WINDOW_H);
	}

	private int strips() {
		return selection.strips(table());
	}

	private int shown() {
		return Math.min(BANK_SHOWN, strips());
	}

	@Override
	int hidden() {
		return strips() - shown();
	}

	private Place strip(int shownIndex) {
		return new Place(frame().x() + BANK_X + shownIndex * MixerLayout.PITCH, frame().y() + BANK_Y, BANK_H);
	}

	private Place master() {
		return new Place(frame().x() + DigitalLayout.MASTER_X, frame().y() + BANK_Y, BANK_H);
	}

	@Override
	void addControls() {
		addTabs();
		panel = selection.panel(table(), meters(), this::rebuildWidgets);
		panel.add(this::addRenderableWidget, frame().x() + PAGE_X, frame().y() + PAGE_Y);
		for (int i = 0; i < shown(); i++) {
			addStrip(selection.at(table(), scroll() + i), strip(i));
		}
		addStrip(TableStrip.MASTER, master());
	}

	/** A name being typed keeps the keys when the controls are made again. */
	@Override
	protected void setInitialFocus() {
		if (panel == null || panel.focus() == null) {
			super.setInitialFocus();
		} else {
			setInitialFocus(panel.focus());
		}
	}

	private void addStrip(TableStrip strip, Place at) {
		switch (strip.kind()) {
			case VOIE -> BankStrip.add(this::addRenderableWidget, table(), pfl(), strip.index(), at);
			case AUX -> BusStrip.addAux(this::addRenderableWidget, table(), strip.index(), at);
			case DCA -> BusStrip.addDca(this::addRenderableWidget, table(), strip.index(), at);
			case MATRIX -> BusStrip.addMatrix(this::addRenderableWidget, table(), strip.index(), at);
			case MASTER -> BusStrip.addMaster(this::addRenderableWidget, table(), at);
		}
	}

	/** Adds the buttons on the left: the chosen strip's pages when it has some, then the layers. */
	private void addTabs() {
		if (selection.paged()) {
			int y = PAGE_Y;
			for (StripPage each : StripPage.of(selection.strip().kind())) {
				tab(each.text(), y, each == selection.page(), () -> selection.show(each));
				y += DigitalLayout.PAGE_TAB_PITCH;
			}
		}
		for (StripSelection.Layer each : StripSelection.Layer.values()) {
			int y = BANK_Y + each.ordinal() * DigitalLayout.LAYER_TAB_PITCH;
			tab(each.text(), y, selection.lit(each), () -> open(each));
		}
	}

	private void open(StripSelection.Layer layer) {
		selection.open(layer);
		scrollTo(selection.strip().place(table().auxes()) - BANK_SHOWN / 2);
	}

	/** Adds a button on the left that chooses what is shown. */
	private void tab(Component name, int y, boolean on, Runnable choose) {
		MixerToggle.Look look = new MixerToggle.Look(name, name, VoieStrip.COPPER, in -> null);
		MixerToggle tab = new MixerToggle(frame().x() + DigitalLayout.TAB_X, frame().y() + y, DigitalLayout.TAB_W, look,
				on, in -> {
					choose.run();
					rebuildWidgets();
				});
		tab.setHeight(DigitalLayout.TAB_H);
		addRenderableWidget(tab);
	}

	/** Pressing a strip chooses it; the control under the mouse works on the same press. */
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!popupOpen() && table() != null) {
			TableStrip pressed = stripAt(event.x(), event.y());
			if (!pressed.equals(selection.strip())) {
				selection.choose(table(), pressed);
				rebuildWidgets();
			}
		}
		boolean used = super.mouseClicked(event, doubleClick);
		// the press of a button that made the controls again leaves the focus on that button, now gone: give it to the name
		if (panel != null && panel.focus() != null && getFocused() != null && !children().contains(getFocused())) {
			setFocused(panel.focus());
		}
		return used;
	}

	/** The strip there, or the chosen one when none is. */
	private TableStrip stripAt(double x, double y) {
		if (inside(master(), MASTER_W, x, y)) {
			return TableStrip.MASTER;
		}
		for (int i = 0; i < shown(); i++) {
			if (inside(strip(i), STRIP_W, x, y)) {
				return selection.at(table(), scroll() + i);
			}
		}
		return selection.strip();
	}

	private static boolean inside(Place at, int w, double x, double y) {
		return x >= at.x() && x < at.x() + w && y >= at.y() && y < at.y() + at.h();
	}

	@Override
	void back(GuiGraphicsExtractor graphics) {
		AmpPanel.recessed(graphics, frame().x() + PAGE_X, frame().y() + PAGE_Y, DigitalLayout.PAGE_W,
				DigitalLayout.PAGE_H);
	}

	@Override
	void front(GuiGraphicsExtractor graphics) {
		if (selection.paged()) {
			pageTitle(graphics);
		}
		panel.draw(graphics, font, frame().x() + PAGE_X, frame().y() + PAGE_Y);
		for (int i = 0; i < shown(); i++) {
			drawStrip(graphics, selection.at(table(), scroll() + i), strip(i));
		}
		drawStrip(graphics, TableStrip.MASTER, master());
		HorizontalBar.draw(graphics, frame().x() + BANK_X, frame().y() + DigitalLayout.BAR_Y, DigitalLayout.BANK_W,
				new HorizontalBar.Columns(strips(), shown(), scroll()));
	}

	/** Draws a strip, framed when it is the one whose page shows. */
	private void drawStrip(GuiGraphicsExtractor graphics, TableStrip strip, Place at) {
		switch (strip.kind()) {
			case VOIE -> BankStrip.draw(graphics, font, table(), meters(), strip.index(), at);
			case AUX -> BusStrip.aux(graphics, font, table(), meters(), strip.index(), at);
			case DCA -> BusStrip.dca(graphics, font, table(), strip.index(), at);
			case MATRIX -> BusStrip.matrix(graphics, font, table(), meters(), strip.index(), at);
			case MASTER -> {
				BusStrip.masterPanel(graphics, at);
				BusStrip.master(graphics, font, table(), meters(), at);
			}
		}
		if (!selection.wholeTable() && strip.equals(selection.strip())) {
			BankStrip.frame(graphics, at, strip.equals(TableStrip.MASTER) ? MASTER_W : STRIP_W);
		}
	}

	private void pageTitle(GuiGraphicsExtractor graphics) {
		int x = frame().x() + PAGE_X + PAGE_TITLE;
		int y = frame().y() + PAGE_Y + PAGE_TITLE;
		TableStrip strip = selection.strip();
		Component name = MixerText.title(strip);
		graphics.text(font, name, x, y, MixerText.color(strip.kind()), false);
		graphics.text(font, selection.page().text(), x + font.width(name) + PAGE_TITLE + 2, y, TITLE, false);
	}
}
