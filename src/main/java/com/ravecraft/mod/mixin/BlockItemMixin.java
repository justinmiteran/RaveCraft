package com.ravecraft.mod.mixin;

import com.ravecraft.mod.world.cable.ClipGuard;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps a player's block out of the cell a cable clip sits in. See {@link ClipGuard}. */
@Mixin(BlockItem.class)
abstract class BlockItemMixin {
	@Inject(method = "place", at = @At("HEAD"), cancellable = true)
	private void ravecraft$keepClipsFree(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
		if (ClipGuard.blocks(context)) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}
}
