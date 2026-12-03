package com.ravecraft.mod.client.mixin;

import com.ravecraft.mod.client.LocalClientSide;
import com.ravecraft.mod.client.SessionParts;
import com.ravecraft.mod.world.ClientSide;
import com.ravecraft.mod.world.ModClientLevel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Gives the common code the client's side of a client level: the state of the level's connection. */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin implements ModClientLevel {
	@Shadow
	@Final
	private ClientPacketListener connection;

	@Override
	public ClientSide ravecraft$side() {
		return new LocalClientSide(SessionParts.of(connection));
	}
}
