package com.ravecraft.mod;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.signal.Mute;
import com.ravecraft.mod.core.sockets.Channel;
import com.ravecraft.mod.core.sockets.PeerKind;
import com.ravecraft.mod.core.sockets.RearPlan;
import com.ravecraft.mod.core.sockets.SocketWarning;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class SocketsLangTest {
	private static final Path FR = Path.of("src/main/resources/assets/ravecraft/lang/fr_fr.json");
	private static final Path EN = Path.of("src/main/resources/assets/ravecraft/lang/en_us.json");
	/** The digital mixer's layers and pages: what its tabs say. */
	private static final List<String> TABS = List.of("layer.voies", "layer.bus", "layer.dca", "layer.effects",
			"layer.scenes", "page.input", "page.gate", "page.comp", "page.eq", "page.sends", "page.limiter", "page.sources", "page.returns");
	private static final int TAB_CHARS = 8;
	private static final String KEY = "screen.ravecraft.sockets.";

	@Test
	void everyChainAndChannelIsNamed() throws IOException {
		List<String> keys = new ArrayList<>(List.of(KEY + "carries", KEY + "chain.mixed"));
		for (PeerKind kind : List.of(PeerKind.TOP, PeerKind.SUB, PeerKind.HOME)) {
			keys.add(KEY + "chain." + kind.id());
		}
		for (Channel channel : List.of(Channel.LEFT, Channel.RIGHT, Channel.MONO)) {
			keys.add(KEY + "channel_name." + channel.name().toLowerCase(Locale.ROOT));
		}
		assertTranslated(keys);
	}

	@Test
	void everySocketWarningIsTranslated() throws IOException {
		List<String> keys = new ArrayList<>();
		for (SocketWarning warning : SocketWarning.values()) {
			keys.add(KEY + "warning." + warning.id());
		}
		assertTranslated(keys);
	}

	@Test
	void everyMuteIsTranslated() throws IOException {
		List<String> keys = new ArrayList<>();
		for (Mute mute : Mute.values()) {
			if (mute != Mute.NONE) {
				keys.add("hud.ravecraft.network.mute." + mute.id());
			}
		}
		assertTranslated(keys);
	}

	@Test
	void ampProtectionIsTranslated() throws IOException {
		assertTranslated(List.of("screen.ravecraft.amplifier.protection"));
	}

	@Test
	void everyMixerControlIsTranslated() throws IOException {
		List<String> keys = new ArrayList<>();
		for (String control : List.of("gain", "low_cut", "high", "mid", "low", "send", "balance", "mute", "fader", "aux",
				"pre_fader", "master", "rev", "pfl", "reverb", "return", "cut", "gate", "gate_threshold", "gate_depth", "comp",
				"comp_threshold", "ratio", "attack", "release", "makeup", "band", "band_freq", "band_gain", "band_q", "shelf",
				"limiter", "limiter_threshold", "limiter_release", "matrix", "matrix_master", "matrix_aux",
				"effect_send", "effect_return", "effect_aux", "delay_time", "delay_repeats", "dca", "dca_voie",
				"scene.recall", "scene.save", "scene.replace")) {
			keys.add("screen.ravecraft.mixer." + control);
			keys.add("screen.ravecraft.mixer." + control + ".hint");
		}
		for (String word : List.of("voie", "on", "off", "silent", "centre", "left", "right", "pre", "post", "l", "r",
				"reverb.room", "reverb.hall", "reverb.plate", "open", "closed", "label.low_cut", "label.gain",
				"label.cut", "label.balance", "label.threshold", "label.depth", "label.gate", "label.comp", "label.ratio",
				"label.attack", "label.release", "label.shelf", "label.freq", "label.q",
				"label.limiter", "strip.voie", "strip.aux", "strip.matrix", "strip.master",
				"matrix_title", "label.effect", "label.reverb", "label.reverb_short", "label.type", "label.seconds", "label.band", "label.reduction",
				"label.effect_long", "effect_title", "label.delay", "label.tap", "label.time", "label.repeats",
				"effect_reverb.hint", "effect_delay.hint", "tap.hint", "label.dca_voies", "scene", "scene.empty",
				"scene.free", "fold", "unfold", "label.yes", "label.no",
				"scene.rename")) {
			keys.add("screen.ravecraft.mixer." + word);
		}
		for (String word : TABS) {
			keys.add("screen.ravecraft.mixer." + word);
		}
		for (int socket = 0; socket < MixerModel.DIGITAL.plan().size(); socket++) {
			keys.add(KEY + "socket.mixer." + socket);
		}
		for (AmpModel model : AmpModel.values()) {
			RearPlan rear = RearPlan.amp(model);
			rear.groups().forEach(group -> group.sockets().forEach(socket -> keys.add(KEY + "socket." + rear.id() + "." + socket)));
		}
		for (RearPlan.Kind kind : RearPlan.Kind.values()) {
			keys.add(KEY + kind.id());
		}
		keys.addAll(List.of(KEY + "letter.a", KEY + "letter.b", KEY + "letter.c", KEY + "letter.d"));
		assertTranslated(keys);
	}

	/** The Matrix and the Aux of a block are side by side in the popup: a longer name runs into its neighbour. */
	@Test
	void aMatrixNameFitsItsPlate() throws IOException {
		for (Path file : List.of(EN, FR)) {
			JsonObject lang = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
			String name = lang.get(KEY + "matrix").getAsString().formatted(1);
			assertTrue(name.length() <= "Matrix 1".length(), file + ": " + name);
		}
	}

	@Test
	void aTabNameFitsItsButton() throws IOException {
		for (Path file : List.of(EN, FR)) {
			JsonObject lang = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
			for (String tab : TABS) {
				String name = lang.get("screen.ravecraft.mixer." + tab).getAsString();
				assertTrue(name.length() <= TAB_CHARS, file + ": " + name);
			}
		}
	}

	private static void assertTranslated(List<String> keys) throws IOException {
		for (Path file : List.of(EN, FR)) {
			JsonObject lang = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
			for (String key : keys) {
				assertTrue(lang.has(key) && !lang.get(key).getAsString().isBlank(), file + " is missing " + key);
			}
		}
	}
}
