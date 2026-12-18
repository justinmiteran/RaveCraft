package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.clip.ClipLoss;
import com.ravecraft.mod.world.ClientSide;
import java.util.Optional;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Takes clips off cables with an empty hand: a click on a clip gives that clip back and the cable tightens or breaks
 * as if its block were gone; the same click while sneaking gives the whole cable back.
 */
public final class HandClipGesture {
	private HandClipGesture() {
	}

	/** Listens to the clicks on blocks, on both sides, so that a click on a clip does nothing else. */
	public static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> use(player, hand, hit));
	}

	private static InteractionResult use(Player player, InteractionHand hand, BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !player.getMainHandItem().isEmpty()
				|| CableGesture.leftToOffHand(player, player.getMainHandItem())) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server) {
			return unclip(server, hit);
		}
		boolean aimed = ClientSide.of(player.level()).localCables().near(hit.getBlockPos(), hit.getDirection(), hit.getLocation());
		return aimed ? InteractionResult.SUCCESS : InteractionResult.PASS;
	}

	private static InteractionResult unclip(ServerPlayer player, BlockHitResult hit) {
		CableNetwork network = CableNetwork.get(player.level());
		Optional<ClipLoss> loss = network.aimedClips().at(hit.getBlockPos(), hit.getDirection(), hit.getLocation())
				.flatMap(clip -> network.aimedClips().unclip(clip, player.isShiftKeyDown()));
		loss.filter(lost -> lost.dropped() > 0)
				.ifPresent(lost -> CableGesture.give(player, CableDrops.stack(lost.color(), lost.dropped())));
		return loss.isPresent() ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
	}
}
