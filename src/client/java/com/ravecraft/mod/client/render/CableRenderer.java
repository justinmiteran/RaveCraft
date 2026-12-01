package com.ravecraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableCurve;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClippedCurve;
import com.ravecraft.mod.core.cable.LooseTail;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.world.cable.CableGround;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws the cables a device hangs: each cable is drawn by one of its two ends only ({@link CableView#draws()}), with
 * a plug at both sockets. A cable's points, lying on the ground where they would cross it, are computed again
 * when the device's cables change and once a second for the ground under them; their light is sampled every frame.
 * Drawn off screen too, since a cable leaves its block, and while the camera is within {@value #VIEW_DISTANCE} blocks
 * of any part of a cable, not only of the device.
 *
 * @param <T> the device's block entity
 */
public final class CableRenderer<T extends BlockEntity & CableDevice>
		implements BlockEntityRenderer<T, CableRenderer.State> {
	private static final int VIEW_DISTANCE = 64;
	/** How often, in ticks, the cables look again at the ground under them. */
	private static final long GROUND_TICKS = 20;
	/** The cables last computed for each device; render states are made afresh every frame. */
	private final Map<BlockEntity, Computed> computed = new WeakHashMap<>();

	/** The views a device's cables were computed from, when, and those cables. */
	private record Computed(List<CableView> views, long time, List<Hanging> cables) {
	}

	/**
	 * One cable as it hangs.
	 *
	 * @param points its points, in the world
	 * @param color its colour as 0xRRGGBB
	 * @param from its socket on the drawing device
	 * @param to its socket on the other device
	 * @param otherEnd the other device's block
	 * @param held its clips and how they sit
	 * @param tail where a loose cable's tail ends and its plug starts, or null when the cable is plugged at both ends
	 */
	private record Hanging(List<Vec> points, int color, Vec from, Vec to, BlockPos otherEnd,
			ClippedCable.Held held, @Nullable LooseTail tail) {
	}

	/**
	 * One cable ready to submit.
	 *
	 * @param cable the cable
	 * @param lights the light at each of its points
	 * @param clipLights the light at each of its clips
	 * @param fromOut the way out of the drawing device's back, if known
	 * @param toOut the way out of the other device's back, if known
	 */
	record Drawn(Hanging cable, int[] lights, int[] clipLights, Optional<Direction> fromOut,
			Optional<Direction> toOut) {
	}

	/** What a device's renderer draws this frame. */
	public static final class State extends BlockEntityRenderState {
		final List<Drawn> cables = new ArrayList<>();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(T device, State state, float partialTicks, Vec3 cameraPosition,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderState.extractBase(device, state, breakProgress);
		Level level = device.getLevel();
		if (level == null) {
			return;
		}
		for (Hanging cable : hanging(device, level)) {
			state.cables.add(new Drawn(cable, CableMesh.lights(cable.points(), level),
					ClippedCable.lights(cable.held().clips(), level), back(level, device.getBlockPos()),
						cable.tail() == null ? back(level, cable.otherEnd()) : Optional.empty()));
		}
	}

	/** The cables {@code device} draws, computed again when its views changed or the ground may have. */
	private List<Hanging> hanging(T device, Level level) {
		List<CableView> views = device.cables();
		long time = level.getGameTime();
		Computed known = computed.get(device);
		if (known == null || !known.views().equals(views) || Math.abs(time - known.time()) >= GROUND_TICKS) {
			known = new Computed(views, time, compute(views, level, device.getBlockPos()));
			computed.put(device, known);
		}
		return known.cables();
	}

	/** Each cable this device draws, shaped from the tip of one plug to the tip of the other, lying on the ground. */
	private static List<Hanging> compute(List<CableView> views, Level level, BlockPos self) {
		CableCurve.Ground ground = CableGround.of(level);
		Optional<Direction> selfOut = back(level, self);
		List<Hanging> cables = new ArrayList<>();
		for (CableView view : views) {
			if (view.draws()) {
				int color = view.color() == Segment.NO_COLOR ? CableMesh.UNDYED : view.color();
				cables.add(hang(view, color, selfOut, ground, level));
			}
		}
		return cables;
	}

	/** One cable as it hangs; a loose one ends at its last clip, then falls in a tail with a plug. */
	private static Hanging hang(CableView view, int color, Optional<Direction> selfOut, CableCurve.Ground ground,
			Level level) {
		BlockPos otherEnd = CableDevice.blockPos(view.otherEnd());
		Optional<Direction> otherOut = view.loose() ? Optional.empty() : back(level, otherEnd);
		Vec start = CableMesh.plugTip(view.from(), selfOut);
		Vec end = CableMesh.plugTip(view.to(), otherOut);
		List<Vec> curve = ClippedCurve.points(start, view.clips(), end, ground);
		List<Vec> points = CableMesh.throughPlugs(view.from(), selfOut, curve, view.to(), otherOut);
		LooseTail tail = null;
		if (view.loose()) {
			tail = LooseTail.of(points.size() > 1 ? points.get(points.size() - 2) : start, view.to(), ground);
			points.addAll(tail.points());
		}
		ClippedCable.Held held = new ClippedCable.Held(view.clips(), ClippedCable.poses(start, view.clips(), end));
		return new Hanging(points, color, view.from(), view.to(), otherEnd, held, tail);
	}

	/** The way out of the back of the device at {@code pos}, when it has a facing. */
	private static Optional<Direction> back(Level level, BlockPos pos) {
		return level.getBlockState(pos).getOptionalValue(HorizontalDirectionalBlock.FACING).map(Direction::getOpposite);
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		BlockPos pos = state.blockPos;
		Vec origin = new Vec(pos.getX(), pos.getY(), pos.getZ());
		for (Drawn drawn : state.cables) {
			Hanging cable = drawn.cable();
			int[] lights = drawn.lights();
			CableMesh.submit(poseStack, collector, cable.points(), lights, cable.color(), origin);
			ClippedCable.submit(poseStack, collector, cable.held(), drawn.clipLights(), origin);
			drawn.fromOut().ifPresent(out -> CableMesh.submitPlug(poseStack, collector, cable.from(), out,
					CableMesh.plugPaint(lights[0], cable.color()), origin));
			drawn.toOut().ifPresent(out -> CableMesh.submitPlug(poseStack, collector, cable.to(), out,
					CableMesh.plugPaint(lights[lights.length - 1], cable.color()), origin));
			if (cable.tail() != null) {
				CableMesh.submitPlug(poseStack, collector, cable.tail().plug(), way(cable.tail().out()),
						CableMesh.plugPaint(lights[lights.length - 1], cable.color()), origin);
			}
		}
	}

	/** The block face a unit way along an axis points to. */
	private static Direction way(Vec out) {
		return Direction.getApproximateNearest(out.x(), out.y(), out.z());
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	public int getViewDistance() {
		return VIEW_DISTANCE;
	}

	/**
	 * Draws the device while the camera is near any part of a cable it draws, not only near the device itself: a
	 * clipped cable may run far from its drawing end. Allocates nothing.
	 *
	 * @param device the device
	 * @param camera where the camera is
	 * @return true when the device or one of its cables is in view distance
	 */
	@Override
	public boolean shouldRender(T device, Vec3 camera) {
		return BlockEntityRenderer.super.shouldRender(device, camera) || anchorsNear(device.cables(), camera)
				|| curvesNear(computed.get(device), camera);
	}

	/** Whether a plug or a clip of a cable this device draws is in view distance. */
	private static boolean anchorsNear(List<CableView> views, Vec3 camera) {
		for (int i = 0; i < views.size(); i++) {
			if (views.get(i).draws() && anchorsNear(views.get(i), camera)) {
				return true;
			}
		}
		return false;
	}

	private static boolean anchorsNear(CableView view, Vec3 camera) {
		return near(view.from(), camera) || near(view.to(), camera) || clipsNear(view.clips(), camera);
	}

	private static boolean clipsNear(List<Clip> clips, Vec3 camera) {
		for (int i = 0; i < clips.size(); i++) {
			if (near(clips.get(i).spot(), camera)) {
				return true;
			}
		}
		return false;
	}

	/** Whether a point of the cables last computed for the device is in view distance. */
	private static boolean curvesNear(@Nullable Computed known, Vec3 camera) {
		if (known == null) {
			return false;
		}
		Vec eye = new Vec(camera.x, camera.y, camera.z);
		for (int i = 0; i < known.cables().size(); i++) {
			if (anyInView(known.cables().get(i).points(), eye)) {
				return true;
			}
		}
		return false;
	}

	/** Whether any point of a cable, not only its ends, is in view distance. Allocates nothing. */
	private static boolean anyInView(List<Vec> points, Vec eye) {
		for (int i = 0; i < points.size(); i++) {
			if (points.get(i).closerThan(eye, VIEW_DISTANCE)) {
				return true;
			}
		}
		return false;
	}

	private static boolean near(Vec point, Vec3 camera) {
		return point.closerThan(new Vec(camera.x, camera.y, camera.z), VIEW_DISTANCE);
	}
}
