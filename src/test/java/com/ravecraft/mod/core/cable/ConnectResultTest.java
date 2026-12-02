package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConnectResultTest {
	@ParameterizedTest
	@CsvSource({"TOO_FAR,too_far", "ALREADY_LINKED,already_linked", "TWO_PLAYERS,two_players", "TOO_MANY,too_many",
			"TOO_MANY_CLIPS,too_many_clips", "NO_FREE_SOCKET,no_free_socket"})
	void refusalKeyNamesTheMessage(ConnectResult result, String key) {
		assertEquals(key, result.refusalKey());
	}
}
