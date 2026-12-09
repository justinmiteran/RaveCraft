package com.ravecraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.core.acoustics.Vec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws the cables a device hangs: each cable is drawn by one of its two ends only ({@link CableView#draws()}), with
 * a plug at both sockets. A cable's points, lying on the ground where they would cross it, are computed again
 * when the device's cables change and once a second for the ground under them; their light is sampled every frame.
 * Drawn off screen too, since a cable leaves its block, and while the camera is within {@value CableVisibility#VIEW_DISTANCE} blocks
 * of any part of a cable, not only of the device.
 *
 * @param <T> the device's block entity
 */
public final class CableRenderer<T extends BlockEntity & CableDevice>
		implements BlockEntityRenderer<T, CableRenderer.State> {
	private final HangingCables<T> hanging = new HangingCables<>();

	/**
	 * One cable ready to submit.
	 *
	 * @param cable the cable
	 * @param lights the light at each of its points
	 * @param clipLights the light at each of its clips
	 * @param fromOut the way out of the drawing device's back, if known
	 * @param toOut the way out of the other device's back, if known
	 * @param widths the width of the drawing device's sockets, then of the other device's
	 */
	record Drawn(HangingCable cable, int[] lights, int[] clipLights, Optional<Direction> fromOut,
			Optional<Direction> toOut, int[] widths) {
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
		for (HangingCable cable : hanging.of(device, level)) {
			state.cables.add(new Drawn(cable, CableMesh.lights(cable.points(), level),
					ClippedCable.lights(cable.held().clips(), level), HangingCables.back(level, device.getBlockPos()),
						cable.tail() == null ? HangingCables.back(level, cable.otherEnd()) : Optional.empty(),
					new int[] {HangingCables.plugWidth(level, device.getBlockPos()),
						HangingCables.plugWidth(level, cable.otherEnd())}));
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		BlockPos pos = state.blockPos;
		Vec origin = new Vec(pos.getX(), pos.getY(), pos.getZ());
		for (Drawn drawn : state.cables) {
			HangingCable cable = drawn.cable();
			int[] lights = drawn.lights();
			CableMesh.submit(poseStack, collector, cable.points(), lights, cable.color(), origin);
			ClippedCable.submit(poseStack, collector, cable.held(), drawn.clipLights(), origin);
			drawn.fromOut().ifPresent(out -> CablePlug.submit(poseStack, collector, cable.from(), new CablePlug.Back(out, drawn.widths()[0]),
					CablePlug.paint(lights[0], cable.color()), origin));
			drawn.toOut().ifPresent(out -> CablePlug.submit(poseStack, collector, cable.to(), new CablePlug.Back(out, drawn.widths()[1]),
					CablePlug.paint(lights[lights.length - 1], cable.color()), origin));
			if (cable.tail() != null) {
				CablePlug.submit(poseStack, collector, cable.tail().plug(), new CablePlug.Back(way(cable.tail().out()),
						HangingCables.WIDE_PLUG), CablePlug.paint(lights[lights.length - 1], cable.color()), origin);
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
		return CableVisibility.VIEW_DISTANCE;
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
		return BlockEntityRenderer.super.shouldRender(device, camera)
				|| CableVisibility.near(device.cables(), hanging.known(device), camera);
	}
}
