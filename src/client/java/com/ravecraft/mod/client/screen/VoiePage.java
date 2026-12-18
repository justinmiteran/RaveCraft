package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.audio.render.MixerMeters;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** The pages of a voie of the digital mixer, in the order of their buttons. */
enum VoiePage {
	INPUT((table, meters, voie) -> new InputPage(table, voie)),
	GATE(GatePage::new),
	COMP(CompPage::new),
	EQ((table, meters, voie) -> new EqPage(table, voie)),
	SENDS((table, meters, voie) -> new SendsPage(table, voie));

	private final Maker maker;

	VoiePage(Maker maker) {
		this.maker = maker;
	}

	/** Makes a page for a voie. */
	@FunctionalInterface
	private interface Maker {
		DigitalPage make(MixerTable table, MixerMeters meters, int voie);
	}

	/** The page, for a voie of the table. */
	DigitalPage of(MixerTable table, MixerMeters meters, int voie) {
		return maker.make(table, meters, voie);
	}

	/** Its button's text. */
	Component text() {
		return MixerText.text("page." + name().toLowerCase(Locale.ROOT));
	}
}
