package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.client.screen.widget.MixerKnob;
import com.ravecraft.mod.core.mixer.Dca;
import com.ravecraft.mod.core.mixer.TableStrip;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * What the digital mixer's window shows: a layer, the strip chosen in it or the Master, and that strip's page. Each
 * layer keeps its strip, and each kind of strip its page.
 */
final class StripSelection {
	private final Map<Layer, Chosen> chosen = new EnumMap<>(Map.of(
			Layer.VOIES, new Chosen(new TableStrip(TableStrip.Kind.VOIE, 0), null),
			Layer.BUS, new Chosen(new TableStrip(TableStrip.Kind.AUX, 0), null),
			Layer.DCA, new Chosen(new TableStrip(TableStrip.Kind.DCA, 0), null),
			Layer.EFFECTS, new Chosen(new TableStrip(TableStrip.Kind.EFFECT, 0), null)));
	private final Map<TableStrip.Kind, StripPage> pages = new EnumMap<>(TableStrip.Kind.class);
	private final ScenesView scenes = new ScenesView();
	private final PageView view = new PageView();
	private Layer layer = Layer.VOIES;
	private boolean master;
	private boolean folded;

	/** What the buttons at the top choose. */
	enum Layer {
		VOIES, BUS, DCA, EFFECTS, SCENES;

		Component text() {
			return MixerText.text("layer." + name().toLowerCase(Locale.ROOT));
		}

		/** Its button's tooltip: its name, then what it shows. */
		Tooltip tip() {
			return MixerKnob.tip(text(), MixerText.text("layer." + name().toLowerCase(Locale.ROOT) + ".hint"));
		}
	}

	/** A strip and its block: the strip's index moves when a block joins the table on its left. */
	private record Chosen(TableStrip strip, @Nullable BlockPos block) {
	}

	/** The layer whose strips show: the scenes keep the voies under them. */
	private Layer bank() {
		return wholeTable() ? Layer.VOIES : layer;
	}

	/** Finds the chosen strips again in a table that may have changed. */
	void settle(MixerTable table) {
		chosen.replaceAll((bank, now) -> {
			TableStrip strip = table.follow(now.block(), now.strip());
			return new Chosen(strip, table.block(strip));
		});
	}

	/** Opens a layer, on the strip last chosen there. */
	void open(Layer opened) {
		layer = opened;
		master = false;
		scenes.cancel();
	}

	/** Chooses a strip of the layer, or the Master, whose pages take the place of the scenes. */
	void choose(MixerTable table, TableStrip strip) {
		master = strip.kind() == TableStrip.Kind.MASTER;
		if (master) {
			layer = bank();
		} else {
			chosen.put(bank(), new Chosen(strip, table.block(strip)));
		}
	}

	/** The chosen strip. */
	TableStrip strip() {
		return master ? TableStrip.MASTER : chosen.get(bank()).strip();
	}

	/** What the screen is called when it holds something of the whole table. */
	Component title() {
		return layer.text();
	}

	/** Whether the screen holds the scenes, which are the whole table's, and no strip's page. */
	boolean wholeTable() {
		return layer == Layer.SCENES;
	}

	/** Whether the chosen strip has pages to choose from; a DCA and an effect have a single one. */
	boolean paged() {
		return !wholeTable() && !StripPage.of(strip().kind()).isEmpty();
	}

	/** Whether a layer's button is lit: none is while the Master is chosen. */
	boolean lit(Layer each) {
		return !master && each == layer;
	}

	/** How many strips the layer has, the Master aside. */
	int strips(MixerTable table) {
		return switch (bank()) {
			case BUS -> table.auxes() + table.matrices();
			case DCA -> Dca.COUNT;
			case EFFECTS -> table.effects();
			default -> table.voies();
		};
	}

	/** The layer's strip at a place. */
	TableStrip at(MixerTable table, int place) {
		return switch (bank()) {
			case BUS -> TableStrip.bus(place, table.auxes());
			case DCA -> new TableStrip(TableStrip.Kind.DCA, place);
			case EFFECTS -> new TableStrip(TableStrip.Kind.EFFECT, place);
			default -> new TableStrip(TableStrip.Kind.VOIE, place);
		};
	}

	/** The chosen strip's page: the one last shown for its kind, or the first. */
	StripPage page() {
		return pages.computeIfAbsent(strip().kind(), kind -> StripPage.of(kind).getFirst());
	}

	/** What the screen holds; {@code rebuild} makes the window's controls again. */
	DigitalPage panel(MixerTable table, MixerMeters meters, Runnable rebuild) {
		if (wholeTable()) {
			return new ScenesPage(table, scenes, rebuild);
		}
		PageContext from = new PageContext(table, meters, view, rebuild);
		return switch (strip().kind()) {
			case DCA -> new DcaPage(table, strip().index(), rebuild);
			case EFFECT -> new EffectPage(from, strip());
			default -> page().make(from, strip());
		};
	}

	/** Shows a page of the chosen strip, opening the screen. */
	void show(StripPage page) {
		pages.put(strip().kind(), page);
		folded = false;
	}

	/** Whether the screen is folded away; the scenes, which are all in it, always open it. */
	boolean folded() {
		return folded && !wholeTable();
	}

	/** Folds the screen away, or opens it again. */
	void fold(boolean away) {
		folded = away;
	}
}
