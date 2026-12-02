package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.config.AcousticConfig;
import com.ravecraft.mod.core.cable.CableGraph;
import com.ravecraft.mod.core.cable.CableSpans;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClipFace;
import com.ravecraft.mod.core.cable.ConnectResult;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.SocketRef;
import com.ravecraft.mod.core.cable.SocketSpots;
import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.registry.ModItems;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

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
		Optional<PendingCables.Start> start = PendingCables.of(player.level().getServer()).held(player).filter(started -> started.color() == color
				&& started.level().equals(player.level().dimension()));
		if (start.isPresent()) {
			return end(player, stack, start.get(), pos, socket.orElse(0));
		}
		if (socket.isEmpty()) {
			return refuse(player, ConnectResult.NO_FREE_SOCKET);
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
			return refuse(player, "start_unloaded");
		}
		CableNetwork network = CableNetwork.get(player.level());
		if (network.graph().freeSocket(CableDevice.pos(start.pos())).isEmpty()) {
			return letGo(player);
		}
		List<Clip> kept = keepHeld(player, start);
		ConnectResult result = network.connect(start.pos(), stillFree(network.graph(), start), pos, socket,
				start.color(), kept);
		if (result != ConnectResult.CONNECTED) {
			return refuse(player, result);
		}
		PendingCables.of(player.level().getServer()).laid(player);
		if (!start.owned()) {
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	/**
	 * The clips of a started cable that still hold on a sturdy face; the others are left out and refunded. A start in a
	 * level that is gone keeps its clips.
	 */
	static List<Clip> keepHeld(ServerPlayer player, PendingCables.Start start) {
		ServerLevel level = player.level().getServer().getLevel(start.level());
		if (level == null) {
			return start.clips();
		}
		List<Clip> kept = start.clips().stream().filter(clip -> holds(level, clip)).toList();
		int lost = start.clips().size() - kept.size();
		if (lost > 0) {
			PendingCables.of(player.level().getServer()).prune(player, kept, Math.min(lost, start.paid()));
		}
		return kept;
	}

	/** Whether a clip still holds; one in an unloaded chunk is kept, as its block must not be loaded for this. */
	private static boolean holds(ServerLevel level, Clip clip) {
		BlockPos host = CableDevice.blockPos(clip.host());
		return !CableChanges.loaded(level, host) || level.getBlockState(host).isFaceSturdy(level, host, Direction.valueOf(clip.face().name()));
	}

	/** The socket a cable started from, or the other one when another cable took it meanwhile. */
	private static int stillFree(CableGraph graph, PendingCables.Start start) {
		SocketRef socket = new SocketRef(CableDevice.pos(start.pos()), start.socket());
		return taken(graph, socket) ? graph.freeSocket(socket.pos()).orElse(start.socket()) : start.socket();
	}

	/** Whether a cable, laid or loose, is plugged into {@code socket}. */
	private static boolean taken(CableGraph graph, SocketRef socket) {
		return graph.at(socket).isPresent() || graph.loose().at(socket).isPresent();
	}

	/** Drops the started cable, whose start socket another cable took meanwhile; its clips are given back. */
	private static InteractionResult letGo(ServerPlayer player) {
		PendingCables.of(player.level().getServer()).cancel(player);
		player.sendOverlayMessage(Component.translatable("message.ravecraft.cable.start_taken"));
		return InteractionResult.SUCCESS_SERVER;
	}

	static InteractionResult refuse(Player player, ConnectResult why) {
		return refuse(player, key(why));
	}

	static InteractionResult refuse(Player player, String key) {
		player.sendOverlayMessage(Component.translatable("message.ravecraft.cable." + key));
		return InteractionResult.CONSUME;
	}

	/**
	 * A click on a block while a cable is started: fixes the cable there with a clip, at the cost of one cable.
	 *
	 * @param player the player
	 * @param stack the cable in hand
	 * @param pos the clicked block
	 * @param face the clicked face
	 * @param hit the clicked point
	 * @return what the click did; a pass when the player started no cable of this colour
	 */
	public static InteractionResult clip(ServerPlayer player, ItemStack stack, BlockPos pos, Direction face,
			Vec3 hit) {
		int color = AudioCableItem.color(stack);
		Optional<PendingCables.Start> start = PendingCables.of(player.level().getServer()).held(player).filter(started -> started.color() == color
				&& started.level().equals(player.level().dimension()));
		if (start.isEmpty()) {
			return InteractionResult.PASS;
		}
		InteractionResult onCable = onCable(player, stack, start.get(), pos, face, hit);
		if (onCable != null) {
			return onCable;
		}
		String refusal = refusal(player, stack, start.get(), pos, face);
		if (refusal != null) {
			return refuse(player, refusal);
		}
		Clip clip = Clip.on(CableDevice.pos(pos), ClipFace.valueOf(face.name()), new Vec(hit.x, hit.y, hit.z));
		return place(player, stack, start.get(), clip);
	}

	/**
	 * A click of a lay on a cable rather than on a bare face: on a clip of the lay, which comes back with the later
	 * ones; on a loose end, which the lay welds onto; or on a clip of another loose cable, which is rewound instead.
	 */
	private static @Nullable InteractionResult onCable(ServerPlayer player, ItemStack stack, PendingCables.Start start,
			BlockPos pos, Direction face, Vec3 hit) {
		if (PendingCables.of(player.level().getServer()).takeBack(player, start, pos, face, hit)) {
			return InteractionResult.SUCCESS_SERVER;
		}
		InteractionResult joined = LooseCableGesture.join(player, stack, start, pos, face, hit);
		return joined != null ? joined : LooseCableGesture.rewindOther(player, stack, pos, face, hit);
	}

	/** Why a clip cannot go there, as the end of a message key, or null when it can. */
	private static @Nullable String refusal(ServerPlayer player, ItemStack stack, PendingCables.Start start,
			BlockPos pos, Direction face) {
		ServerLevel level = player.level();
		if (!level.getBlockState(pos).isFaceSturdy(level, pos, face)) {
			return "no_hold";
		}
		if (start.clips().size() >= AcousticConfig.of(player.level().getServer()).get().cables().maxClips()) {
			return "too_many_clips";
		}
		return !player.hasInfiniteMaterials() && stack.getCount() < 2 ? "no_spare" : null;
	}

	/** Fixes {@code clip}, unless its span from the last point is too long. */
	private static InteractionResult place(ServerPlayer player, ItemStack stack, PendingCables.Start start,
			Clip clip) {
		Vec last = PendingCables.last(player.level(), start).orElse(clip.spot());
		if (!CableSpans.fits(List.of(last, clip.spot()), AcousticConfig.of(player.level().getServer()).get().cables().maxLength())) {
			return refuse(player, "too_far");
		}
		boolean paid = !player.hasInfiniteMaterials();
		if (paid) {
			stack.consume(1, player);
		}
		PendingCables.of(player.level().getServer()).addClip(player, clip, paid);
		return InteractionResult.SUCCESS_SERVER;
	}

	private static String key(ConnectResult why) {
		return switch (why) {
			case TOO_FAR -> "too_far";
			case ALREADY_LINKED -> "already_linked";
			case TWO_PLAYERS -> "two_players";
			case TOO_MANY -> "too_many";
			case TOO_MANY_CLIPS -> "too_many_clips";
			default -> "no_free_socket";
		};
	}

	/** The free socket a click takes: the one it lands on, or the first one. */
	private static OptionalInt free(CableGraph graph, Device device, BlockPos pos, Vec3 hit) {
		OptionalInt aimed = aimed(device, pos, hit);
		boolean aimedIsFree = aimed.isPresent()
				&& !taken(graph, new SocketRef(CableDevice.pos(pos), aimed.getAsInt()));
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
	 * Unplugs the cable a click lands on, laid or loose, and gives it back to the player.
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
