package com.ravecraft.mod.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;

/** An online player in survival who remembers the last message shown to them, and how many they were shown. */
final class Reader extends ServerPlayer {
	Component read = Component.empty();
	int messages;

	Reader(GameTestHelper h, CommonListenerCookie cookie) {
		super(h.getLevel().getServer(), h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
	}

	@Override
	public void sendOverlayMessage(Component message) {
		read = message;
		messages++;
		super.sendOverlayMessage(message);
	}
}
