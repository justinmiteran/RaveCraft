package com.ravecraft.mod.mixin;

import com.ravecraft.mod.network.LiftNetwork;
import com.ravecraft.mod.network.NetworkNotices;
import com.ravecraft.mod.network.NetworkServer;
import com.ravecraft.mod.network.PacketLimits;
import com.ravecraft.mod.world.ModServer;
import com.ravecraft.mod.world.ServerParts;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives each server its own state of the game and of the network, built at the end of its constructor and dropped
 * with it. This is where the game's parts get the network implementation of their notices.
 */
@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin implements ModServer, NetworkServer {
	@Unique
	private ServerParts parts;
	@Unique
	private PacketLimits limits;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void ravecraft$build(CallbackInfo ci) {
		NetworkNotices notices = new NetworkNotices();
		parts = new ServerParts((MinecraftServer) (Object) this, notices, notices, new LiftNetwork());
		limits = new PacketLimits();
	}

	@Override
	public ServerParts ravecraft$parts() {
		return parts;
	}

	@Override
	public PacketLimits ravecraft$limits() {
		return limits;
	}
}
