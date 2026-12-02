package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableCurve;
import com.ravecraft.mod.core.cable.CableGraph;
import com.ravecraft.mod.core.cable.CablePicks;
import com.ravecraft.mod.core.cable.CableUnits;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClipHit;
import com.ravecraft.mod.core.cable.ConnectResult;
import com.ravecraft.mod.core.cable.Cut;
import com.ravecraft.mod.core.cable.Lay;
import com.ravecraft.mod.core.cable.LooseAim;
import com.ravecraft.mod.core.cable.LooseCable;
import com.ravecraft.mod.core.cable.SocketRef;
import com.ravecraft.mod.item.AudioCableItem;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The clicks on the clips of a cable: resume a loose end, cut or rewind a cable, and weld a lay onto a loose end. */
public final class LooseCableGesture {
	private LooseCableGesture() {
	}

	/**
	 * A click on a clip while no cable is started: a loose end is resumed, any other clip takes its cable there.
	 *
	 * @param player the player
	 * @param stack the cable in hand
	 * @param pos the clicked block
	 * @param face the clicked face
	 * @param hit the clicked point
	 * @return what the click did; a pass when no clip is aimed
	 */
	public static InteractionResult grab(ServerPlayer player, ItemStack stack, BlockPos pos, Direction face,
			Vec3 hit) {
		CableNetwork network = CableNetwork.get(player.level());
		Optional<ClipHit> aimed = network.aimedClips().at(pos, face, hit).or(() -> looseEndNear(player, network, hit));
		Optional<Integer> color = aimed.flatMap(clip -> colorOf(network.graph(), clip));
		if (color.isEmpty()) {
			return InteractionResult.PASS;
		}
		if (color.get() != AudioCableItem.color(stack)) {
			return CableGesture.refuse(player, "other_color");
		}
		if (!startLoaded(player, network.graph(), aimed.get())) {
			return CableGesture.refuse(player, "start_unloaded");
		}
		boolean taken = isEnd(network.graph(), aimed.get()) ? resume(player, network, aimed.get())
				: pick(player, network, aimed.get());
		return taken ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
	}

	/**
	 * The free end of the loose cable a click lands near, on any block, when it aims no clip exactly. See
	 * {@link LooseAim}. Only the loose ends in loaded chunks count, and their tails never load a chunk either.
	 */
	static Optional<ClipHit> looseEndNear(ServerPlayer player, CableNetwork network, Vec3 hit) {
		ServerLevel level = player.level();
		CableCurve.Ground world = CableGround.of(level);
		CableCurve.Ground ground = (x, y, z) -> CableChanges.loaded(level, BlockPos.containing(x, y, z))
				? world.top(x, y, z) : Double.NaN;
		return LooseAim.nearest(network.graph(), ground, new Vec(hit.x, hit.y, hit.z),
				cable -> CableChanges.loaded(level, CableDevice.blockPos(cable.end().host())))
				.map(cable -> new ClipHit(cable.socket(), cable.clips().size() - 1, true));
	}

	/**
	 * Whether the device a lay taken at {@code hit} would start from is in a loaded chunk: such a lay could never be
	 * plugged nor left, so it is not taken. The chunk is never loaded for this.
	 */
	private static boolean startLoaded(ServerPlayer player, CableGraph graph, ClipHit hit) {
		return CablePicks.start(graph, hit)
				.map(socket -> CableChanges.loaded(player.level(), CableDevice.blockPos(socket.pos()))).orElse(true);
	}

	private static boolean resume(ServerPlayer player, CableNetwork network, ClipHit hit) {
		Optional<LooseCable> cable = network.resume(hit.owner());
		cable.ifPresent(loose -> PendingCables.of(player.level().getServer()).startFrom(player, CableDevice.blockPos(loose.socket().pos()),
				new Lay(loose.socket(), loose.color(), loose.clips())));
		return cable.isPresent();
	}

	private static boolean pick(ServerPlayer player, CableNetwork network, ClipHit hit) {
		Optional<Cut> cut = network.aimedClips().pick(hit);
		cut.ifPresent(taken -> {
			Lay lay = taken.hand();
			PendingCables.of(player.level().getServer()).startFrom(player, CableDevice.blockPos(lay.start().pos()), lay);
			if (taken.refund() > 0) {
				CableGesture.give(player, CableDrops.stack(lay.color(), taken.refund()));
			}
		});
		return cut.isPresent();
	}

	/** The colour of the cable a clip belongs to. */
	private static Optional<Integer> colorOf(CableGraph graph, ClipHit hit) {
		return hit.loose() ? graph.loose().at(hit.owner()).map(LooseCable::color)
				: graph.at(hit.owner()).map(segment -> segment.color());
	}

	/** Whether a clip is the free end of a loose cable. */
	private static boolean isEnd(CableGraph graph, ClipHit hit) {
		return hit.loose() && graph.loose().at(hit.owner()).filter(cable -> cable.clips().size() - 1 == hit.index())
				.isPresent();
	}

	/**
	 * A click with a cable started: when it aims the free end of a loose cable, welds the two into one cable. A clip
	 * aimed exactly comes first; off any clip, the end is aimed as widely as to resume it (see {@link LooseAim}).
	 *
	 * @param player the player
	 * @param stack the cable in hand
	 * @param start the cable the player started
	 * @param pos the clicked block
	 * @param face the clicked face
	 * @param hit the clicked point
	 * @return what the click did, or null when it aims no loose end, so that it keeps its other meaning
	 */
	static @Nullable InteractionResult join(ServerPlayer player, ItemStack stack, PendingCables.Start start,
			BlockPos pos, Direction face, Vec3 hit) {
		CableNetwork network = CableNetwork.get(player.level());
		Optional<ClipHit> exact = network.aimedClips().at(pos, face, hit);
		Optional<ClipHit> aimed = exact.isPresent() ? exact.filter(clip -> isEnd(network.graph(), clip))
				: looseEndNear(player, network, hit);
		Optional<LooseCable> cable = aimed.flatMap(clip -> network.graph().loose().at(clip.owner()));
		if (cable.isEmpty()) {
			return null;
		}
		if (cable.get().color() != start.color()) {
			return CableGesture.refuse(player, "other_color");
		}
		if (!CableChanges.loaded(player.level(), start.pos())) {
			return CableGesture.refuse(player, "start_unloaded");
		}
		return weld(player, stack, start, cable.get());
	}

	/**
	 * A click with a cable started that aims, exactly, a clip of a loose cable other than its free end: that cable is
	 * rewound there as if no cable were started, and the lay in hand is paused first. Without this the click would fix
	 * a new clip over the aimed one, and the rewind would seem to do nothing.
	 *
	 * @param player the player
	 * @param stack the cable in hand
	 * @param pos the clicked block
	 * @param face the clicked face
	 * @param hit the clicked point
	 * @return what the click did, or null when it aims no such clip, so that it keeps its other meaning
	 */
	static @Nullable InteractionResult rewindOther(ServerPlayer player, ItemStack stack, BlockPos pos, Direction face,
			Vec3 hit) {
		CableNetwork network = CableNetwork.get(player.level());
		boolean aimed = network.aimedClips().at(pos, face, hit)
				.filter(clip -> clip.loose() && !isEnd(network.graph(), clip))
				.isPresent();
		return aimed ? grab(player, stack, pos, face, hit) : null;
	}

	/** Welds the lay onto the loose cable, then settles the items the lay held against what the cable is worth. */
	private static InteractionResult weld(ServerPlayer player, ItemStack stack, PendingCables.Start start,
			LooseCable cable) {
		List<Clip> kept = CableGesture.keepHeld(player, start);
		int paid = PendingCables.of(player.level().getServer()).held(player).map(PendingCables.Start::paid).orElse(start.paid());
		Lay lay = new Lay(new SocketRef(CableDevice.pos(start.pos()), start.socket()), start.color(), kept);
		CableUnits.Settle settle = CableUnits.settle(paid + CableUnits.of(cable),
				kept.size() + cable.clips().size() + 1);
		if (!player.hasInfiniteMaterials() && settle.consume() > stack.getCount()) {
			return CableGesture.refuse(player, "no_spare");
		}
		ConnectResult result = CableNetwork.get(player.level()).join(start.pos(), start.socket(), lay, cable.socket());
		if (result != ConnectResult.CONNECTED) {
			return CableGesture.refuse(player, result);
		}
		PendingCables.of(player.level().getServer()).laid(player);
		if (settle.consume() > 0 && !player.hasInfiniteMaterials()) {
			stack.consume(settle.consume(), player);
		}
		if (settle.refund() > 0) {
			CableGesture.give(player, CableDrops.stack(start.color(), settle.refund()));
		}
		return InteractionResult.SUCCESS_SERVER;
	}
}
