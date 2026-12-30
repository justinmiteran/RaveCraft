package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.clip.CableSettle;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipHit;
import com.ravecraft.mod.core.cable.clip.Cut;
import com.ravecraft.mod.core.cable.clip.Lay;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.cable.graph.LayEdits;
import com.ravecraft.mod.core.cable.graph.LooseAim;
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
		Optional<ClipHit> aimed = network.aimedClips().at(pos, face, hit).or(() -> LooseEnds.looseEndNear(player, network, hit));
		Optional<Integer> color = aimed.flatMap(clip -> LooseEnds.colorOf(network.graph(), clip));
		if (color.isEmpty()) {
			return InteractionResult.PASS;
		}
		if (color.get() != CableDrops.color(stack)) {
			return CableRefusals.refuse(player, "other_color");
		}
		if (!startLoaded(player, network.graph(), aimed.get())) {
			return CableRefusals.refuse(player, "start_unloaded");
		}
		boolean taken = LooseEnds.isEnd(network.graph(), aimed.get()) ? resume(player, network, aimed.get())
				: pick(player, network, aimed.get());
		return taken ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
	}

	/**
	 * Whether the device a lay taken at {@code hit} would start from is in a loaded chunk: such a lay could never be
	 * plugged nor left, so it is not taken. The chunk is never loaded for this.
	 */
	private static boolean startLoaded(ServerPlayer player, CableGraph graph, ClipHit hit) {
		return LayEdits.start(graph, hit)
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
		Optional<ClipHit> aimed = exact.isPresent() ? exact.filter(clip -> LooseEnds.isEnd(network.graph(), clip))
				: LooseEnds.looseEndNear(player, network, hit);
		Optional<LooseCable> cable = aimed.flatMap(clip -> network.graph().loose().at(clip.owner()));
		if (cable.isEmpty()) {
			return null;
		}
		String refusal = refusal(player.level(), start, cable.get());
		return refusal != null ? CableRefusals.refuse(player, refusal) : weld(player, stack, start, cable.get());
	}

	/** Why a started cable cannot be welded onto {@code cable}, as the end of a message key, or null when it can. */
	private static @Nullable String refusal(ServerLevel level, PendingCables.Start start, LooseCable cable) {
		if (cable.color() != start.color()) {
			return "other_color";
		}
		if (!CableChanges.loaded(level, start.pos())) {
			return "start_unloaded";
		}
		return CableClipGesture.passes(level, start.clips(), cable.end()) ? null : "no_way";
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
				.filter(clip -> clip.loose() && !LooseEnds.isEnd(network.graph(), clip))
				.isPresent();
		return aimed ? grab(player, stack, pos, face, hit) : null;
	}

	/** Welds the lay onto the loose cable, then settles the items the lay held against what the cable is worth. */
	private static InteractionResult weld(ServerPlayer player, ItemStack stack, PendingCables.Start start,
			LooseCable cable) {
		List<Clip> kept = CableClipGesture.keepHeld(player, start);
		int paid = PendingCables.of(player.level().getServer()).held(player).map(PendingCables.Start::paid).orElse(start.paid());
		Lay lay = new Lay(new SocketRef(CableDevice.pos(start.pos()), start.socket()), start.color(), kept);
		CableSettle settle = CableSettle.of(paid + cable.units(),
				kept.size() + cable.clips().size() + 1);
		if (!player.hasInfiniteMaterials() && settle.consume() > stack.getCount()) {
			return CableRefusals.refuse(player, "no_spare");
		}
		ConnectResult result = CableNetwork.get(player.level()).join(start.pos(), start.socket(), lay, cable.socket());
		if (result != ConnectResult.CONNECTED) {
			return CableRefusals.refuse(player, result);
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
