package com.ravecraft.mod.client.render;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableCurve;
import com.ravecraft.mod.core.cable.ClippedCurve;
import com.ravecraft.mod.core.cable.LooseTail;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.cable.SocketSpots;
import com.ravecraft.mod.world.cable.CableGround;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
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
	/** The width of a plug whose socket is not known, such as a loose cable's: the common 3-pixel socket. */
	static final int WIDE_PLUG = 3;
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
	 * @return its cables as they hang
	 */
	List<HangingCable> of(T device, Level level) {
		List<CableView> views = device.cables();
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

	/**
	 * How wide the sockets of the device at {@code pos} are, so that its plugs fill them.
	 *
	 * @param level the level
	 * @param pos the device's block
	 * @return their width, in pixels
	 */
	static int plugWidth(Level level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof CableDevice device
				? device.device().map(SocketSpots::width).orElse(WIDE_PLUG) : WIDE_PLUG;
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
