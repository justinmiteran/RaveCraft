package com.ravecraft.mod.client.mixin;

import com.ravecraft.mod.client.ClientParts;
import com.ravecraft.mod.client.ModClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Gives the client its RaveCraft state. Built as a field initializer, at the start of the constructor, so that it
 * exists before the first resource load starts the sound engine.
 */
@Mixin(Minecraft.class)
abstract class MinecraftMixin implements ModClient {
	@Unique
	private final ClientParts parts = new ClientParts();

	@Override
	public ClientParts ravecraft$parts() {
		return parts;
	}
}
