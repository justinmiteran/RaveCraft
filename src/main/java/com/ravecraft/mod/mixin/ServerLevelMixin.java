package com.ravecraft.mod.mixin;

import com.ravecraft.mod.world.cable.CableNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells the cables of a level whenever one of its blocks changes state, so that a cable fixed to a block that
 * disappeared can tighten or unplug. {@code Level#setBlock} calls this hook for every state that really changed.
 */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
	@Inject(method = "updatePOIOnBlockStateChange", at = @At("HEAD"))
	private void ravecraft$blockChanged(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo ci) {
		CableNetwork.blockChanged((ServerLevel) (Object) this, pos);
	}
}
