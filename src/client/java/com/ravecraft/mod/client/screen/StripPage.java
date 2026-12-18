package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.core.mixer.TableStrip;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;

/** The pages of the digital mixer's strips, in the order of their buttons. */
enum StripPage {
	INPUT((table, meters, strip) -> new InputPage(table, strip.index()), TableStrip.Kind.VOIE),
	GATE((table, meters, strip) -> new GatePage(table, meters, strip.index()), TableStrip.Kind.VOIE),
	COMP((table, meters, strip) -> new CompPage(table, meters, strip.index()), TableStrip.Kind.VOIE),
	EQ((table, meters, strip) -> EqPage.of(table, strip), TableStrip.Kind.VOIE, TableStrip.Kind.AUX,
			TableStrip.Kind.MASTER),
	LIMITER(LimiterPage::new, TableStrip.Kind.AUX, TableStrip.Kind.MASTER),
	RETURNS((table, meters, strip) -> new ReturnsPage(table, strip), TableStrip.Kind.AUX),
	SENDS((table, meters, strip) -> new SendsPage(table, strip.index()), TableStrip.Kind.VOIE),
	SOURCES((table, meters, strip) -> new SourcesPage(table, strip), TableStrip.Kind.MATRIX);

	private final Maker maker;
	private final Set<TableStrip.Kind> kinds;

	StripPage(Maker maker, TableStrip.Kind... kinds) {
		this.maker = maker;
		this.kinds = Set.of(kinds);
	}

	/** Makes a page for a strip. */
	@FunctionalInterface
	private interface Maker {
		DigitalPage make(MixerTable table, MixerMeters meters, TableStrip strip);
	}

	/** The pages of a kind of strip. */
	static List<StripPage> of(TableStrip.Kind kind) {
		return Stream.of(values()).filter(page -> page.kinds.contains(kind)).toList();
	}

	/** The page, for a strip of the table. */
	DigitalPage make(MixerTable table, MixerMeters meters, TableStrip strip) {
		return maker.make(table, meters, strip);
	}

	/** Its button's text. */
	Component text() {
		return MixerText.text("page." + name().toLowerCase(Locale.ROOT));
	}
}
