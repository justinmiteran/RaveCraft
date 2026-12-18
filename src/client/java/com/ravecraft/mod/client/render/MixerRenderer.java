package com.ravecraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.client.audio.render.MixerMeters;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.mixer.ScreenPixels.Pixel;
import com.ravecraft.mod.core.mixer.ScreenPixels;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws a mixer's cables and, on a digital one, the lit pixels of its screen: its real levels and equalizers. */
public final class MixerRenderer implements BlockEntityRenderer<MixerBlockEntity, MixerRenderer.State> {
	private final CableRenderer<MixerBlockEntity> cables = new CableRenderer<>();
	private final MixerMeters meters;

	/** What a mixer's renderer draws this frame. */
	public static final class State extends BlockEntityRenderState {
		private final CableRenderer.State cables;
		private List<Pixel> pixels = List.of();
		private Direction facing = Direction.NORTH;

		private State(CableRenderer.State cables) {
			this.cables = cables;
		}
	}

	/**
	 * A renderer of mixers.
	 *
	 * @param meters the client's mixer meters
	 */
	public MixerRenderer(MixerMeters meters) {
		this.meters = meters;
	}

	@Override
	public State createRenderState() {
		return new State(cables.createRenderState());
	}

	@Override
	public void extractRenderState(MixerBlockEntity mixer, State state, float partialTicks, Vec3 cameraPosition,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderState.extractBase(mixer, state, breakProgress);
		cables.extractRenderState(mixer, state.cables, partialTicks, cameraPosition, breakProgress);
		BlockState block = mixer.getBlockState();
		state.facing = block.getValue(MixerBlock.FACING);
		state.pixels = block.getBlock() instanceof MixerBlock at && at.model() == MixerModel.DIGITAL
				? pixels(mixer, block.getValue(MixerBlock.MASTER)) : List.of();
	}

	private List<Pixel> pixels(MixerBlockEntity mixer, boolean master) {
		BlockPos pos = mixer.getBlockPos();
		List<VoieSettings> voies = mixer.settings().voies();
		ScreenPixels.Half right = master
				? new ScreenPixels.Master(meters.peak(pos, MixerMeters.MASTER_L), meters.peak(pos, MixerMeters.MASTER_R))
				: new ScreenPixels.Voie(voies.get(1), meters.peak(pos, 1));
		return ScreenPixels.of(new ScreenPixels.Voie(voies.getFirst(), meters.peak(pos, 0)), right);
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		cables.submit(state.cables, poseStack, collector, camera);
		if (!state.pixels.isEmpty()) {
			ScreenLight.submit(poseStack, collector, state.pixels, state.facing);
		}
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return cables.shouldRenderOffScreen();
	}

	@Override
	public int getViewDistance() {
		return cables.getViewDistance();
	}

	@Override
	public boolean shouldRender(MixerBlockEntity mixer, Vec3 camera) {
		return cables.shouldRender(mixer, camera);
	}
}
