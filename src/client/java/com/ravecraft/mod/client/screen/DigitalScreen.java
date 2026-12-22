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

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.audio.render.PflSelection;
import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.client.screen.widget.HorizontalBar;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * A digital mixer table's screen. At the top, one treatment of the chosen voie, or the table's effects; at the bottom, the
 * strips of a layer, voies or Aux, and the Master. Pressing a voie's strip chooses it.
 */
public class DigitalScreen extends TableScreen {
	private static final int TITLE = 0xFFFFFFFF;

	private Layer layer = Layer.VOIES;
	private VoiePage page = VoiePage.INPUT;
	private int selected;
	/** The chosen voie's block: its index moves when a block joins the table on its left. */
	private @Nullable BlockPos chosen;
	private @Nullable DigitalPage panel;

	/** What the left buttons at the bottom choose. */
	private enum Layer {
		VOIES, BUS, EFFECTS;

		Component text() {
			return MixerText.text("layer." + name().toLowerCase(Locale.ROOT));
		}
	}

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
		choose(table().voieAt(chosen, selected));
		return new Frame(Math.max(0, (width - WINDOW_W) / 2), Math.max(0, (height - WINDOW_H) / 2), WINDOW_W, WINDOW_H);
	}

	private void choose(int voie) {
		selected = voie;
		chosen = table().voieBlock(voie);
	}

	/** The strips of the layer: the effects keep the voies under them. */
	private int strips() {
		return layer == Layer.BUS ? table().auxes() : table().voies();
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
		panel = layer == Layer.EFFECTS ? new EffectsPage(table()) : page.of(table(), meters(), selected);
		panel.add(this::addRenderableWidget, frame().x() + PAGE_X, frame().y() + PAGE_Y);
		for (int i = 0; i < shown(); i++) {
			if (layer == Layer.BUS) {
				BusStrip.addAux(this::addRenderableWidget, table(), scroll() + i, strip(i));
			} else {
				BankStrip.add(this::addRenderableWidget, table(), pfl(), scroll() + i, strip(i));
			}
		}
		BusStrip.addMaster(this::addRenderableWidget, table(), master());
	}

	/** Adds the buttons on the left: the pages, unless the effects show, then the layers. */
	private void addTabs() {
		if (layer != Layer.EFFECTS) {
			for (VoiePage each : VoiePage.values()) {
				int y = PAGE_Y + each.ordinal() * DigitalLayout.PAGE_TAB_PITCH;
				tab(each.text(), y, each == page, () -> page = each);
			}
		}
		for (Layer each : Layer.values()) {
			int y = BANK_Y + each.ordinal() * DigitalLayout.LAYER_TAB_PITCH;
			tab(each.text(), y, each == layer, () -> {
				layer = each;
				scrollTo(each == Layer.BUS ? 0 : selected - BANK_SHOWN / 2);
			});
		}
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

	/** Pressing a voie's strip chooses it; the control under the mouse works on the same press. */
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!popupOpen() && table() != null && layer != Layer.BUS) {
			int voie = voieAt(event.x(), event.y());
			if (voie != selected) {
				choose(voie);
				rebuildWidgets();
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	/** The voie whose strip is there, or the chosen one when none is. */
	private int voieAt(double x, double y) {
		for (int i = 0; i < shown(); i++) {
			Place at = strip(i);
			if (x >= at.x() && x < at.x() + MixerLayout.STRIP_W && y >= at.y() && y < at.y() + at.h()) {
				return scroll() + i;
			}
		}
		return selected;
	}

	@Override
	void back(GuiGraphicsExtractor graphics) {
		AmpPanel.recessed(graphics, frame().x() + PAGE_X, frame().y() + PAGE_Y, DigitalLayout.PAGE_W,
				DigitalLayout.PAGE_H);
	}

	@Override
	void front(GuiGraphicsExtractor graphics) {
		if (layer != Layer.EFFECTS) {
			pageTitle(graphics);
		}
		panel.draw(graphics, font, frame().x() + PAGE_X, frame().y() + PAGE_Y);
		for (int i = 0; i < shown(); i++) {
			drawStrip(graphics, scroll() + i, strip(i));
		}
		BusStrip.masterPanel(graphics, master());
		BusStrip.master(graphics, font, table(), meters(), master());
		HorizontalBar.draw(graphics, frame().x() + BANK_X, frame().y() + DigitalLayout.BAR_Y, DigitalLayout.BANK_W,
				new HorizontalBar.Columns(strips(), shown(), scroll()));
	}

	private void drawStrip(GuiGraphicsExtractor graphics, int index, Place at) {
		if (layer == Layer.BUS) {
			BusStrip.aux(graphics, font, table(), meters(), index, at);
			return;
		}
		BankStrip.draw(graphics, font, table(), meters(), index, at);
		if (layer == Layer.VOIES && index == selected) {
			BankStrip.frame(graphics, at);
		}
	}

	private void pageTitle(GuiGraphicsExtractor graphics) {
		int x = frame().x() + PAGE_X + PAGE_TITLE;
		int y = frame().y() + PAGE_Y + PAGE_TITLE;
		Component voie = MixerText.text("voie", selected + 1);
		graphics.text(font, voie, x, y, VoieStrip.COPPER, false);
		graphics.text(font, page.text(), x + font.width(voie) + PAGE_TITLE + 2, y, TITLE, false);
	}
}
