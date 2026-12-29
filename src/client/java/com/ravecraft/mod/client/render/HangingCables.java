package com.ravecraft.mod.client.render;

import com.ravecraft.mod.client.SessionParts;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.shape.CableCurve;
import com.ravecraft.mod.core.cable.shape.ClippedCurve;
import com.ravecraft.mod.core.cable.shape.LooseTail;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.CableGround;
import com.ravecraft.mod.world.cable.CableView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

/**
 * The cables each device draws, as they hang: computed again when the device's cables change and once a second for
 * the ground under them, and kept between frames.
 *
 * @param <T> the device's block entity
 */
final class HangingCables<T extends BlockEntity & CableDevice> {
	/** How often, in ticks, the cables look again at the ground under them. */
	private static final long GROUND_TICKS = 20;
	/** The cables last computed for each device; render states are made afresh every frame. */
	private final Map<BlockEntity, Computed> computed = new WeakHashMap<>();

	/** The views a device's cables were computed from, when, and those cables. */
	private record Computed(List<CableView> views, long time, List<HangingCable> cables) {
	}

	/**
	 * The cables {@code device} draws, computed again when its views changed or the ground may have.
	 *
	 * @param device the device
	 * @param level its level
	 * @param partialTicks how far the frame is into the tick, for the cables of a speaker that glides
	 * @return its cables as they hang
	 */
	List<HangingCable> of(T device, Level level, float partialTicks) {
		List<CableView> views = device.cables();
		List<CableView> drawn = gliding(views, device.getBlockPos(), partialTicks);
		if (!drawn.equals(views)) {
			return compute(drawn, level, device.getBlockPos());
		}
		long time = level.getGameTime();
		Computed known = computed.get(device);
		if (known == null || !known.views().equals(views) || Math.abs(time - known.time()) >= GROUND_TICKS) {
			known = new Computed(views, time, compute(views, level, device.getBlockPos()));
			computed.put(device, known);
		}
		return known.cables();
	}

	/**
	 * The cables last computed for {@code device}, without computing them.
	 *
	 * @param device the device
	 * @return its cables, or null when none were computed yet
	 */
	@Nullable List<HangingCable> known(T device) {
		Computed known = computed.get(device);
		return known == null ? null : known.cables();
	}

	/**
	 * The way out of the back of the device at {@code pos}, when it has a facing.
	 *
	 * @param level the level
	 * @param pos the device's block
	 * @return the way out of its back
	 */
	static Optional<Direction> back(Level level, BlockPos pos) {
		return level.getBlockState(pos).getOptionalValue(HorizontalDirectionalBlock.FACING).map(Direction::getOpposite);
	}

	/** The same cables, their ends following the speakers that a tripod or a chain hoist moves. */
	private static List<CableView> gliding(List<CableView> views, BlockPos self, float partialTicks) {
		Glides glides = SessionParts.current(Minecraft.getInstance()).map(SessionParts::glides).orElse(null);
		if (glides == null || glides.all().isEmpty()) {
			return views;
		}
		double from = glides.shift(self, partialTicks);
		return views.stream().map(view -> {
			double to = view.loose() ? 0 : glides.shift(CableDevice.blockPos(view.otherEnd()), partialTicks);
			return new CableView(view.socket(), view.otherEnd(), raised(view.from(), from), raised(view.to(), to),
					view.color(), view.draws(), view.clips(), view.loose());
		}).toList();
	}

	private static Vec raised(Vec point, double by) {
		return new Vec(point.x(), point.y() + by, point.z());
	}

	/** Each cable this device draws, shaped from the tip of one plug to the tip of the other, lying on the ground. */
	private static List<HangingCable> compute(List<CableView> views, Level level, BlockPos self) {
		CableCurve.Ground ground = CableGround.of(level);
		@Nullable Direction selfOut = back(level, self).orElse(null);
		List<HangingCable> cables = new ArrayList<>();
		for (CableView view : views) {
			if (view.draws()) {
				int color = view.color() == Segment.NO_COLOR ? CableMesh.UNDYED : view.color();
				cables.add(hang(view, color, selfOut, ground, level));
			}
		}
		return cables;
	}

	/** One cable as it hangs; a loose one ends at its last clip, then falls in a tail with a plug. */
	private static HangingCable hang(CableView view, int color, @Nullable Direction selfOut, CableCurve.Ground ground,
			Level level) {
		BlockPos otherEnd = CableDevice.blockPos(view.otherEnd());
		@Nullable Direction otherOut = view.loose() ? null : back(level, otherEnd).orElse(null);
		Vec start = CablePlug.tip(view.from(), selfOut);
		Vec end = CablePlug.tip(view.to(), otherOut);
		List<Vec> curve = ClippedCurve.points(start, view.clips(), end, ground);
		List<Vec> points = CablePlug.throughPlugs(view.from(), selfOut, curve, view.to(), otherOut);
		LooseTail tail = null;
		if (view.loose()) {
			tail = LooseTail.of(points.size() > 1 ? points.get(points.size() - 2) : start, view.to(), ground);
			points.addAll(tail.points());
		}
		ClippedCable.Held held = new ClippedCable.Held(view.clips(), ClippedCable.poses(start, view.clips(), end));
		return new HangingCable(points, color, view.from(), view.to(), otherEnd, held, tail);
	}
}
