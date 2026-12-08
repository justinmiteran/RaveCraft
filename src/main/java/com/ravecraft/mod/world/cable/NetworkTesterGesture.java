package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.block.TowerSpeakerBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.cable.ClipHit;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.SocketRef;
import com.ravecraft.mod.registry.ModItems;
import java.util.Optional;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The clicks on blocks with the network tester in the main hand: a device, a clip or a loose end selects its cable
 * system, any other block clears the selection. The click changes nothing else: no block is used nor placed.
 */
public final class NetworkTesterGesture {
	private static final String NOTHING = "message.ravecraft.network.nothing";

	private NetworkTesterGesture() {
	}

	/** Listens to the clicks on blocks, on both sides, so that a click with the tester does nothing else. */
	public static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> use(player, hand, hit));
	}

	private static InteractionResult use(Player player, InteractionHand hand, BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator()
				|| !player.getMainHandItem().is(ModItems.NETWORK_TESTER)) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server) {
			click(server, hit);
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.SUCCESS;
	}

	/** Selects the system the click aims at; clears the selection when it aims none. */
	private static void click(ServerPlayer player, BlockHitResult hit) {
		Optional<DevicePos> aimed = aimed(player, hit);
		if (aimed.isEmpty()) {
			NetworkSelections.of(player.level().getServer()).clear(player);
		} else if (!NetworkSelections.of(player.level().getServer()).select(player, aimed.get())) {
			NetworkSelections.of(player.level().getServer()).clear(player);
			player.sendOverlayMessage(Component.translatable(NOTHING));
		}
	}

	/**
	 * The device a click aims at: the clicked device, else the device the aimed clip's cable is plugged into, else
	 * that of the loose end the click lands near.
	 */
	private static Optional<DevicePos> aimed(ServerPlayer player, BlockHitResult hit) {
		BlockPos pos = TowerSpeakerBlock.base(player.level().getBlockState(hit.getBlockPos()), hit.getBlockPos());
		DevicePos clicked = CableDevice.pos(pos);
		CableNetwork network = CableNetwork.get(player.level());
		if (network.graph().device(clicked).isPresent() || player.level().getBlockEntity(pos) instanceof CableDevice) {
			return Optional.of(clicked);
		}
		return network.aimedClips().at(hit.getBlockPos(), hit.getDirection(), hit.getLocation())
				.or(() -> LooseEnds.looseEndNear(player, network, hit.getLocation()))
				.map(ClipHit::owner).map(SocketRef::pos);
	}
}
