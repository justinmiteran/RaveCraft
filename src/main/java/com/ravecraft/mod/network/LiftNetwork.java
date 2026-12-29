package com.ravecraft.mod.network;

import com.ravecraft.mod.network.payload.LiftPayload;
import com.ravecraft.mod.world.LiftNotice;
import com.ravecraft.mod.world.LiftNotices;
import net.minecraft.server.level.ServerPlayer;

/** Sends the movements of tripods and chain hoists as packets, through {@link Net}. */
public final class LiftNetwork implements LiftNotices {
	@Override
	public void lifted(ServerPlayer to, LiftNotice notice) {
		Net.send(to, new LiftPayload(notice));
	}
}
