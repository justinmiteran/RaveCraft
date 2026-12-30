package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.clip.CableSpans;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.shape.ClippedCurve;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.world.ServerParts;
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

/**
 * The click that fixes a started cable to a block with a clip, at the cost of one cable, and the clips that still
 * hold when the cable is laid. Stateless.
 */
public final class CableClipGesture {
	private CableClipGesture() {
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
		int color = CableDrops.color(stack);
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
			return CableRefusals.refuse(player, refusal);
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
		if (start.clips().size() >= ServerParts.of(player.level().getServer()).acoustics().get().cables().maxClips()) {
			return "too_many_clips";
		}
		return !player.hasInfiniteMaterials() && stack.getCount() < 2 ? "no_spare" : null;
	}

	/** Whether the cable finds a way from the last of {@code clips}, if any, to {@code next}. */
	static boolean passes(ServerLevel level, List<Clip> clips, Clip next) {
		return clips.isEmpty() || ClippedCurve.passes(clips.getLast(), next, CableGround.of(level));
	}

	/** Fixes {@code clip}, unless its span from the last point is too long or has no way around the blocks between. */
	private static InteractionResult place(ServerPlayer player, ItemStack stack, PendingCables.Start start,
			Clip clip) {
		Vec last = PendingCables.last(player.level(), start).orElse(clip.spot());
		if (!CableSpans.fits(List.of(last, clip.spot()), ServerParts.of(player.level().getServer()).acoustics().get().cables().maxLength())) {
			return CableRefusals.refuse(player, "too_far");
		}
		if (!passes(player.level(), start.clips(), clip)) {
			return CableRefusals.refuse(player, "no_way");
		}
		boolean paid = !player.hasInfiniteMaterials();
		if (paid) {
			stack.consume(1, player);
		}
		PendingCables.of(player.level().getServer()).addClip(player, clip, paid);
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
}
