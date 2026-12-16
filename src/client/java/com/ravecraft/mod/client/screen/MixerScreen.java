package com.ravecraft.mod.client.screen;

import static com.ravecraft.mod.client.screen.MixerLayout.GAP;
import static com.ravecraft.mod.client.screen.MixerLayout.MASTER_W;
import static com.ravecraft.mod.client.screen.MixerLayout.PITCH;
import static com.ravecraft.mod.client.screen.MixerLayout.SIDE;
import static com.ravecraft.mod.client.screen.MixerLayout.TOP;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.audio.render.PflSelection;
import com.ravecraft.mod.client.screen.widget.HorizontalBar;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * An analog mixer table's screen: a strip per voie, the Aux two to a column, then the Master pinned on the right. When
 * the table is wider than the window, the wheel scrolls it a column at a time and a bar under the strips shows where.
 */
public class MixerScreen extends TableScreen {
	private MixerLayout layout;
	private int shown;

	/**
	 * What the strips draw from: the table, its layout, its meters and the voies listened to.
	 *
	 * @param table the table
	 * @param layout its layout
	 * @param meters the meters
	 * @param pfl the voies listened to in the headphones
	 */
	record View(MixerTable table, MixerLayout layout, MixerMeters meters, PflSelection pfl) {
	}

	/**
	 * The screen of the table the mixer block at {@code pos} belongs to.
	 *
	 * @param pos a block of the table
	 * @param title the title
	 * @param meters the client's mixer meters
	 * @param pfl the voies listened to in the headphones, cleared when the screen closes
	 */
	public MixerScreen(BlockPos pos, Component title, MixerMeters meters, PflSelection pfl) {
		super(pos, title, meters, pfl);
	}

	/** The scrolling columns: one per voie, then one per two Aux. */
	private int columns() {
		return table().voies() + (table().auxes() + 1) / 2;
	}

	@Override
	int leastWidth() {
		return 0;
	}

	@Override
	int leastHeight() {
		return MixerLayout.leastScreenH(table().auxes());
	}

	@Override
	Frame place() {
		layout = MixerLayout.of(table().auxes(), height);
		int room = (width - 2 * SIDE - MASTER_W - 2 * GAP) / PITCH;
		shown = Math.max(1, Math.min(columns(), room));
		int windowW = 2 * SIDE + shown * PITCH + 2 * GAP + MASTER_W;
		return new Frame((width - windowW) / 2, Math.max(0, (height - layout.windowH()) / 2), windowW, layout.windowH());
	}

	@Override
	int hidden() {
		return columns() - shown;
	}

	private View view() {
		return new View(table(), layout, meters(), pfl());
	}

	@Override
	void addControls() {
		for (int i = 0; i < shown; i++) {
			addColumn(scroll() + i, columnX(i));
		}
		BusStrip.addReverb(this::addRenderableWidget, table(), masterX(), stripY());
		BusStrip.addMaster(this::addRenderableWidget, table(), BusStrip.underReverb(master()));
	}

	/** Adds the controls of a column: a voie's strip, or up to two Aux. */
	private void addColumn(int column, int x) {
		if (column < table().voies()) {
			VoieStrip.add(this::addRenderableWidget, view(), column, x, stripY());
			return;
		}
		for (int aux : auxes(column)) {
			BusStrip.addAux(this::addRenderableWidget, table(), aux, auxPlace(aux, x));
		}
	}

	/** The Aux of an Aux column, top first. */
	private List<Integer> auxes(int column) {
		int first = (column - table().voies()) * 2;
		return first + 1 < table().auxes() ? List.of(first, first + 1) : List.of(first);
	}

	private Place auxPlace(int aux, int x) {
		return new Place(x, stripY() + aux % 2 * (layout.half() + 2), layout.half());
	}

	private Place master() {
		return new Place(masterX(), stripY(), layout.height());
	}

	private int stripY() {
		return frame().y() + TOP;
	}

	/** A shown column's left edge; the Aux sit a gap to the right of the voies. */
	private int columnX(int shownIndex) {
		int x = frame().x() + SIDE + shownIndex * PITCH;
		return scroll() + shownIndex >= table().voies() ? x + GAP : x;
	}

	private int masterX() {
		return frame().x() + frame().w() - SIDE - MASTER_W;
	}

	@Override
	void back(GuiGraphicsExtractor graphics) {
		for (int i = 0; i < shown; i++) {
			if (scroll() + i < table().voies()) {
				VoieStrip.back(graphics, layout, columnX(i), stripY());
			}
		}
	}

	@Override
	void front(GuiGraphicsExtractor graphics) {
		View view = view();
		for (int i = 0; i < shown; i++) {
			column(graphics, view, scroll() + i, columnX(i));
		}
		BusStrip.masterPanel(graphics, master());
		BusStrip.reverb(graphics, font, table(), masterX(), stripY());
		BusStrip.master(graphics, font, table(), meters(), BusStrip.underReverb(master()));
		bar(graphics);
	}

	private void column(GuiGraphicsExtractor graphics, View view, int column, int x) {
		if (column < table().voies()) {
			VoieStrip.front(graphics, font, view, column, x, stripY());
			return;
		}
		for (int aux : auxes(column)) {
			BusStrip.aux(graphics, font, table(), meters(), aux, auxPlace(aux, x));
		}
	}

	/** The scrollbar under the strips, when the table does not fit. */
	private void bar(GuiGraphicsExtractor graphics) {
		int y = stripY() + layout.height() + (MixerLayout.BOTTOM - HorizontalBar.HEIGHT) / 2;
		HorizontalBar.draw(graphics, frame().x() + SIDE, y, shown * PITCH + GAP,
				new HorizontalBar.Columns(columns(), shown, scroll()));
	}
}
