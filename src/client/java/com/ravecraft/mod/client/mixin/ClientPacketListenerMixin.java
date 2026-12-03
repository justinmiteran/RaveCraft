package com.ravecraft.mod.client.mixin;

import com.ravecraft.mod.client.ClientParts;
import com.ravecraft.mod.client.ModConnection;
import com.ravecraft.mod.client.SessionParts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives each connection its own RaveCraft state, built at the end of its constructor and dropped with it. */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin implements ModConnection {
	@Unique
	private SessionParts session;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void ravecraft$build(CallbackInfo ci) {
		session = new SessionParts(ClientParts.of(Minecraft.getInstance()).acoustics().renderer());
	}

	@Override
	public SessionParts ravecraft$session() {
		return session;
	}
}
