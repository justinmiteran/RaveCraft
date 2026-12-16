package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.core.mixer.TableStrip;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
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
			Layer.BUS, new Chosen(new TableStrip(TableStrip.Kind.AUX, 0), null)));
	private final Map<TableStrip.Kind, StripPage> pages = new EnumMap<>(TableStrip.Kind.class);
	private final EffectsView effects = new EffectsView();
	private Layer layer = Layer.VOIES;
	private boolean master;

	/** What the left buttons at the bottom choose. */
	enum Layer {
		VOIES, BUS, EFFECTS;

		Component text() {
			return MixerText.text("layer." + name().toLowerCase(Locale.ROOT));
		}
	}

	/** A strip and its block: the strip's index moves when a block joins the table on its left. */
	private record Chosen(TableStrip strip, @Nullable BlockPos block) {
	}

	/** The layer whose strips show: the effects keep the voies under them. */
	private Layer bank() {
		return layer == Layer.BUS ? Layer.BUS : Layer.VOIES;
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
	}

	/** Chooses a strip of the layer, or the Master, whose pages take the place of the effects. */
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

	/** Whether the panel holds the table's effects, not a strip's page. */
	boolean effects() {
		return layer == Layer.EFFECTS;
	}

	/** Whether a layer's button is lit: none is while the Master is chosen. */
	boolean lit(Layer each) {
		return !master && each == layer;
	}

	/** How many strips the layer has, the Master aside. */
	int strips(MixerTable table) {
		return bank() == Layer.BUS ? table.auxes() + table.matrices() : table.voies();
	}

	/** The layer's strip at a place. */
	TableStrip at(MixerTable table, int place) {
		return bank() == Layer.BUS ? TableStrip.bus(place, table.auxes())
				: new TableStrip(TableStrip.Kind.VOIE, place);
	}

	/** The chosen strip's page: the one last shown for its kind, or the first. */
	StripPage page() {
		return pages.computeIfAbsent(strip().kind(), kind -> StripPage.of(kind).getFirst());
	}

	/** What the panel holds; {@code rebuild} makes the screen's controls again. */
	DigitalPage panel(MixerTable table, MixerMeters meters, Runnable rebuild) {
		return effects() ? new EffectsPage(table, effects, rebuild) : page().make(table, meters, strip());
	}

	/** Shows a page of the chosen strip. */
	void show(StripPage page) {
		pages.put(strip().kind(), page);
	}
}
