package com.ravecraft.mod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** The mixers' windows speak both languages. */
class MixerLangTest {
	private static final Path LANG = Path.of("src/main/resources/assets/ravecraft/lang");

	private static Map<String, String> texts(String file) throws IOException {
		JsonObject json = JsonParser.parseString(Files.readString(LANG.resolve(file))).getAsJsonObject();
		Map<String, String> texts = new TreeMap<>();
		json.entrySet().stream().filter(e -> e.getKey().startsWith("screen.ravecraft.mixer."))
				.forEach(e -> texts.put(e.getKey(), e.getValue().getAsString()));
		return texts;
	}

	@Test
	void bothLanguagesHaveEveryText() throws IOException {
		Map<String, String> english = texts("en_us.json");
		assertFalse(english.isEmpty());
		assertEquals(english.keySet(), texts("fr_fr.json").keySet());
	}

	@Test
	void noTextIsBlank() throws IOException {
		assertFalse(texts("en_us.json").containsValue(""));
		assertFalse(texts("fr_fr.json").containsValue(""));
	}
}
