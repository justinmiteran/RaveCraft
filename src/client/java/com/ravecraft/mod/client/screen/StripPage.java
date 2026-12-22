package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.mixer.TableStrip;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;

/** The pages of the digital mixer's strips, in the order of their buttons. */
enum StripPage {
	INPUT((from, strip) -> new InputPage(from.table(), strip.index()), TableStrip.Kind.VOIE),
	GATE((from, strip) -> new GatePage(from.table(), from.meters(), strip.index()), TableStrip.Kind.VOIE),
	COMP((from, strip) -> new CompPage(from.table(), from.meters(), strip.index()), TableStrip.Kind.VOIE),
	EQ((from, strip) -> EqPage.of(from.table(), strip), TableStrip.Kind.VOIE, TableStrip.Kind.AUX,
			TableStrip.Kind.MASTER),
	LIMITER((from, strip) -> new LimiterPage(from.table(), from.meters(), strip), TableStrip.Kind.AUX, TableStrip.Kind.MASTER),
	RETURNS((from, strip) -> new ReturnsPage(from.table(), strip), TableStrip.Kind.AUX),
	SENDS((from, strip) -> new SendsPage(from.table(), strip.index()), TableStrip.Kind.VOIE),
	SOURCES((from, strip) -> new SourcesPage(from.table(), strip), TableStrip.Kind.MATRIX);

	private final Maker maker;
	private final Set<TableStrip.Kind> kinds;

	StripPage(Maker maker, TableStrip.Kind... kinds) {
		this.maker = maker;
		this.kinds = Set.of(kinds);
	}

	/** Makes a page for a strip. */
	@FunctionalInterface
	private interface Maker {
		DigitalPage make(PageContext from, TableStrip strip);
	}

	/** The pages of a kind of strip. */
	static List<StripPage> of(TableStrip.Kind kind) {
		return Stream.of(values()).filter(page -> page.kinds.contains(kind)).toList();
	}

	/** The page, for a strip of the table. */
	DigitalPage make(PageContext from, TableStrip strip) {
		return maker.make(from, strip);
	}

	/** Its button's text. */
	Component text() {
		return MixerText.text("page." + name().toLowerCase(Locale.ROOT));
	}
}
