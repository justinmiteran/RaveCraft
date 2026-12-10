package com.ravecraft.mod;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ravecraft.mod.core.cable.Mute;
import com.ravecraft.mod.core.sockets.Compass;
import com.ravecraft.mod.core.sockets.SocketWarning;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SocketsLangTest {
	private static final Path FR = Path.of("src/main/resources/assets/ravecraft/lang/fr_fr.json");
	private static final Path EN = Path.of("src/main/resources/assets/ravecraft/lang/en_us.json");
	private static final String KEY = "screen.ravecraft.sockets.";

	@Test
	void frenchDirectionElidesTheArticle() throws IOException {
		JsonObject lang = JsonParser.parseString(Files.readString(FR, StandardCharsets.UTF_8)).getAsJsonObject();
		String toward = lang.get(KEY + "toward").getAsString();
		for (Compass compass : Compass.values()) {
			if (compass != Compass.VERTICAL) {
				String line = toward.replace("%s", lang.get(KEY + "compass." + compass.id()).getAsString());
				assertFalse(line.matches(".* le [aeiou].*"), line);
			}
		}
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

	private static void assertTranslated(List<String> keys) throws IOException {
		for (Path file : List.of(EN, FR)) {
			JsonObject lang = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
			for (String key : keys) {
				assertTrue(lang.has(key) && !lang.get(key).getAsString().isBlank(), file + " is missing " + key);
			}
		}
	}
}
