package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableGraph;
import com.ravecraft.mod.core.cable.ConnectResult;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.SocketRef;
import com.ravecraft.mod.core.cable.SocketSpots;
import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.registry.ModItems;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** The clicks that lay and unplug a cable. */
public final class CableGesture {
	private CableGesture() {
	}

	/**
	 * A click on a block with a cable in one hand.
	 *
	 * @param player the player
	 * @param stack the cable in hand
	 * @param pos the clicked block
	 * @param hit the clicked point
	 * @return what the click did; a pass when no cable plugs into that block
	 */
	public static InteractionResult use(Player player, ItemStack stack, BlockPos pos, Vec3 hit) {
		if (device(player.level(), pos).isEmpty()) {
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
	 * Starts a cable at a device, or ends at it the one the player started.
	 *
	 * @param player the player
	 * @param stack the cable in hand
	 * @param pos the device
	 * @param hit the clicked point
	 * @return what the click did
	 */
	public static InteractionResult click(ServerPlayer player, ItemStack stack, BlockPos pos, Vec3 hit) {
		Optional<Device> device = device(player.level(), pos);
		if (device.isEmpty()) {
			return InteractionResult.PASS;
		}
		int color = AudioCableItem.color(stack);
		OptionalInt socket = free(CableNetwork.get(player.level()).graph(), device.get(), pos, hit);
		Optional<PendingCables.Start> start = PendingCables.of(player).filter(started -> started.color() == color
				&& started.level().equals(player.level().dimension()));
		if (start.isPresent()) {
			return end(player, stack, start.get(), pos, socket.orElse(0));
		}
		if (socket.isEmpty()) {
			return refuse(player, ConnectResult.NO_FREE_SOCKET);
		}
		PendingCables.start(player, pos, socket.getAsInt(), color);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Lays the started cable at {@code pos}, or lets it go when both sockets of its start were taken meanwhile. */
	private static InteractionResult end(ServerPlayer player, ItemStack stack, PendingCables.Start start, BlockPos pos,
			int socket) {
		CableNetwork network = CableNetwork.get(player.level());
		if (network.graph().freeSocket(CableDevice.pos(start.pos())).isEmpty()) {
			return letGo(player);
		}
		ConnectResult result = network.connect(start.pos(), stillFree(network.graph(), start), pos, socket, start.color());
		if (result != ConnectResult.CONNECTED) {
			return refuse(player, result);
		}
		PendingCables.cancel(player);
		stack.consume(1, player);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** The socket a cable started from, or the other one when another cable took it meanwhile. */
	private static int stillFree(CableGraph graph, PendingCables.Start start) {
		SocketRef socket = new SocketRef(CableDevice.pos(start.pos()), start.socket());
		return graph.at(socket).isEmpty() ? start.socket() : graph.freeSocket(socket.pos()).orElse(start.socket());
	}

	/** Drops the started cable, whose start socket another cable took meanwhile; it used no item. */
	private static InteractionResult letGo(ServerPlayer player) {
		PendingCables.cancel(player);
		player.sendOverlayMessage(Component.translatable("message.ravecraft.cable.start_taken"));
		return InteractionResult.SUCCESS_SERVER;
	}

	private static InteractionResult refuse(Player player, ConnectResult why) {
		player.sendOverlayMessage(Component.translatable("message.ravecraft.cable." + key(why)));
		return InteractionResult.CONSUME;
	}

	private static String key(ConnectResult why) {
		return switch (why) {
			case TOO_FAR -> "too_far";
			case ALREADY_LINKED -> "already_linked";
			case TWO_PLAYERS -> "two_players";
			case TOO_MANY -> "too_many";
			default -> "no_free_socket";
		};
	}

	/** The free socket a click takes: the one it lands on, or the first one. */
	private static OptionalInt free(CableGraph graph, Device device, BlockPos pos, Vec3 hit) {
		OptionalInt aimed = aimed(device, pos, hit);
		boolean aimedIsFree = aimed.isPresent()
				&& graph.at(new SocketRef(CableDevice.pos(pos), aimed.getAsInt())).isEmpty();
		return aimedIsFree ? aimed : graph.freeSocket(CableDevice.pos(pos));
	}

	private static OptionalInt aimed(Device device, BlockPos pos, Vec3 hit) {
		return SocketSpots.aimed(device, CableDevice.pos(pos), new Vec(hit.x, hit.y, hit.z));
	}

	private static Optional<Device> device(BlockGetter level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof CableDevice device ? device.device() : Optional.empty();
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
		OptionalInt aimed = device.device().map(d -> aimed(d, pos, hit)).orElse(OptionalInt.empty());
		return aimed.isPresent()
				&& device.cables().stream().mapToInt(CableView::socket).anyMatch(taken -> taken == aimed.getAsInt());
	}

	/**
	 * Unplugs the cable a click lands on and gives it back to the player.
	 *
	 * @param player the player
	 * @param pos the device
	 * @param hit the clicked point
	 * @return false when the click unplugs nothing
	 */
	public static boolean unplug(ServerPlayer player, BlockPos pos, Vec3 hit) {
		OptionalInt aimed = device(player.level(), pos).map(d -> aimed(d, pos, hit)).orElse(OptionalInt.empty());
		if (aimed.isEmpty()) {
			return false;
		}
		Optional<ItemStack> cable = CableNetwork.get(player.level()).unplug(pos, aimed.getAsInt())
				.map(segment -> CableDrops.stack(segment.color()));
		cable.ifPresent(stack -> give(player, stack));
		return cable.isPresent();
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		if (!player.hasInfiniteMaterials() || !player.getInventory().contains(stack)) {
			player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
		}
	}
}
