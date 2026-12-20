package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.block.TowerSpeakerBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.registry.ModItems;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The clicks that lay and unplug a cable. */
public final class CableGesture {
	private CableGesture() {
	}

	/**
	 * A click on a block with a cable in one hand. A click on a tower's upper half reaches its lower half.
	 *
	 * @param player the player
	 * @param stack the cable in hand
	 * @param clicked the clicked block
	 * @param hit the clicked point
	 * @return what the click did; a pass when no cable plugs into that block
	 */
	public static InteractionResult use(Player player, ItemStack stack, BlockPos clicked, Vec3 hit) {
		BlockPos pos = TowerSpeakerBlock.base(player.level(), clicked);
		if (SocketAim.device(player.level(), pos).isEmpty()) {
			return InteractionResult.PASS;
		}
		return player instanceof ServerPlayer server ? click(server, stack, pos, hit) : InteractionResult.SUCCESS;
	}

	/**
	 * Whether a click with {@code stack} must be left to the cable in the other hand.
	 *
	 * @param player the player
	 * @param stack the clicking hand's item
	 * @return true when that hand is empty and the other one holds a cable
	 */
	public static boolean leftToOffHand(Player player, ItemStack stack) {
		return stack.isEmpty() && player.getOffhandItem().is(ModItems.AUDIO_CABLE);
	}

	/**
	 * A click with an item on a device cables plug into: a cable plugs in, and an empty hand leaves the click to a
	 * cable in the other hand.
	 *
	 * @param player the player
	 * @param stack the clicking hand's item
	 * @param clicked the clicked block
	 * @param hit the clicked point
	 * @return what the click did, or nothing when the device handles the item itself
	 */
	public static Optional<InteractionResult> itemOn(Player player, ItemStack stack, BlockPos clicked, Vec3 hit) {
		if (stack.is(ModItems.AUDIO_CABLE)) {
			return Optional.of(use(player, stack, clicked, hit));
		}
		return leftToOffHand(player, stack) ? Optional.of(InteractionResult.PASS) : Optional.empty();
	}

	/**
	 * An empty-hand click on a device that also opens a screen: unplugs the cable it lands on, unless the player sneaks.
	 *
	 * @param player the player
	 * @param pos the clicked block
	 * @param hit the clicked point
	 * @return success when a cable is unplugged, or nothing when the device should open its screen
	 */
	public static Optional<InteractionResult> unplugByHand(Player player, BlockPos pos, Vec3 hit) {
		if (player.isSecondaryUseActive() || !unplugs(player, pos, hit)) {
			return Optional.empty();
		}
		if (player instanceof ServerPlayer server) {
			unplug(server, pos, hit);
		}
		return Optional.of(InteractionResult.SUCCESS);
	}

	/**
	 * Starts a cable at a device, or ends at it the one the player started.
	 *
	 * @param player the player
	 * @param stack the cable in hand
	 * @param pos the device
	 * @param hit the clicked point
	 * @return what the click did
	 */
	public static InteractionResult click(ServerPlayer player, ItemStack stack, BlockPos pos, Vec3 hit) {
		Optional<Device> device = SocketAim.device(player.level(), pos);
		if (device.isEmpty()) {
			return InteractionResult.PASS;
		}
		int color = AudioCableItem.color(stack);
		OptionalInt socket = SocketAim.free(CableNetwork.get(player.level()).graph(), player.level(), device.get(), pos, hit);
		Optional<PendingCables.Start> start = PendingCables.of(player.level().getServer()).held(player).filter(started -> started.color() == color
				&& started.level().equals(player.level().dimension()));
		if (start.isPresent()) {
			return end(player, stack, start.get(), pos, socket.orElse(0));
		}
		if (socket.isEmpty()) {
			return CableRefusals.refuse(player, ConnectResult.NO_FREE_SOCKET);
		}
		PendingCables.of(player.level().getServer()).start(player, pos, socket.getAsInt(), color);
		return InteractionResult.SUCCESS_SERVER;
	}

	/**
	 * Lays the started cable at {@code pos}, or lets it go when both sockets of its start were taken meanwhile. A start
	 * whose chunk is not loaded cannot take a plug: the cable stays started until the player is near enough for it.
	 */
	private static InteractionResult end(ServerPlayer player, ItemStack stack, PendingCables.Start start, BlockPos pos,
			int socket) {
		if (!CableChanges.loaded(player.level(), start.pos())) {
			return CableRefusals.refuse(player, "start_unloaded");
		}
		CableNetwork network = CableNetwork.get(player.level());
		if (network.graph().freeSocket(CableDevice.pos(start.pos())).isEmpty()) {
			return letGo(player);
		}
		List<Clip> kept = CableClipGesture.keepHeld(player, start);
		ConnectResult result = network.connect(start.pos(), SocketAim.stillFree(network.graph(), start), pos, socket,
				start.color(), kept);
		if (result != ConnectResult.CONNECTED) {
			return CableRefusals.refuse(player, result);
		}
		PendingCables.of(player.level().getServer()).laid(player);
		if (!start.owned()) {
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Drops the started cable, whose start socket another cable took meanwhile; its clips are given back. */
	private static InteractionResult letGo(ServerPlayer player) {
		PendingCables.of(player.level().getServer()).cancel(player);
		player.sendOverlayMessage(Component.translatable("message.ravecraft.cable.start_taken"));
		return InteractionResult.SUCCESS_SERVER;
	}

	/**
	 * Whether a click with an empty hand unplugs a cable, on either side.
	 *
	 * @param player the player
	 * @param pos the clicked block
	 * @param hit the clicked point
	 * @return true when the hand is empty and the click lands on a taken socket
	 */
	public static boolean unplugs(Player player, BlockPos pos, Vec3 hit) {
		if (!player.getMainHandItem().isEmpty() || !(player.level().getBlockEntity(pos) instanceof CableDevice device)) {
			return false;
		}
		OptionalInt aimed = device.device().map(d -> SocketAim.aimed(player.level(), d, pos, hit)).orElse(OptionalInt.empty());
		return aimed.isPresent()
				&& device.cables().stream().mapToInt(CableView::socket).anyMatch(taken -> taken == aimed.getAsInt());
	}

	/**
	 * An empty-hand click on a device: unplugs the cable it lands on, if any. A click on a tower's upper half reaches
	 * its lower half.
	 *
	 * @param player the player
	 * @param clicked the device's block
	 * @param hit where the click lands
	 * @return success when a cable is unplugged, else pass
	 */
	public static InteractionResult unplugClick(Player player, BlockPos clicked, Vec3 hit) {
		BlockPos pos = TowerSpeakerBlock.base(player.level(), clicked);
		if (!unplugs(player, pos, hit)) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server) {
			unplug(server, pos, hit);
		}
		return InteractionResult.SUCCESS;
	}

	/**
	 * Unplugs the cable a click lands on, laid or loose, and gives it back to the player.
	 *
	 * @param player the player
	 * @param pos the device
	 * @param hit the clicked point
	 * @return false when the click unplugs nothing
	 */
	public static boolean unplug(ServerPlayer player, BlockPos pos, Vec3 hit) {
		OptionalInt aimed = SocketAim.device(player.level(), pos).map(d -> SocketAim.aimed(player.level(), d, pos, hit)).orElse(OptionalInt.empty());
		if (aimed.isEmpty()) {
			return false;
		}
		CableNetwork network = CableNetwork.get(player.level());
		SocketRef socket = new SocketRef(CableDevice.pos(pos), aimed.getAsInt());
		Optional<ItemStack> cable = network.unplug(pos, socket.socket())
				.map(segment -> CableDrops.stack(segment.color(), segment.clips().size() + 1))
				.or(() -> network.resume(socket).map(loose -> CableDrops.stack(loose.color(), loose.units())));
		cable.ifPresent(stack -> give(player, stack));
		return cable.isPresent();
	}

	/** Gives a cable back to a player: into the inventory, but not twice into the one of a creative player. */
	static void give(ServerPlayer player, ItemStack stack) {
		if (!player.hasInfiniteMaterials() || !player.getInventory().contains(stack)) {
			player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
		}
	}
}
