package com.ravecraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ravecraft.mod.client.SessionParts;
import com.ravecraft.mod.core.speaker.Glide;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.LiftNotice.Piece;
import com.ravecraft.mod.world.LiftNotice.Role;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Draws the blocks that tripods and chain hoists move, on their way to their new cells, as the game draws a piston's. */
public final class GlideRenderer {
	/** What this frame draws: filled at extraction, submitted with the frame's other features. */
	private final List<Drawn> frame = new ArrayList<>();

	/**
	 * One block ready to submit.
	 *
	 * @param block the block
	 * @param shift how far above its cell its bottom is, in blocks
	 * @param height how tall it is drawn, 1 for its own height
	 */
	private record Drawn(GlidingBlock block, double shift, double height) {
	}

	/** Takes the moving blocks at the end of each extraction and submits them with the frame. */
	public void register() {
		LevelExtractionEvents.END_EXTRACTION.register(this::extract);
		LevelRenderEvents.COLLECT_SUBMITS.register(this::submit);
	}

	private void extract(LevelExtractionContext context) {
		frame.clear();
		float partialTicks = context.deltaTracker().getGameTimeDeltaPartialTick(false);
		SessionParts.current(Minecraft.getInstance()).ifPresent(session -> session.glides().all()
				.forEach(moving -> moving.pieces().stream().filter(piece -> there(context.level(), piece))
						.forEach(piece -> frame.add(drawn(context.level(), moving, piece, partialTicks)))));
	}

	/** Whether the block of a piece is in its cell: not yet when its notice comes first, no more once it is broken. */
	private static boolean there(ClientLevel level, Piece piece) {
		return piece.role() == Role.VANISHES || level.getBlockState(piece.pos()).is(piece.state().getBlock());
	}

	/** How a piece is drawn now: how far from its cell, and how tall for the chain that comes out of the hoist. */
	private static Drawn drawn(ClientLevel level, Glides.Moving moving, Piece piece, float partialTicks) {
		double shift = moving.shift(piece, partialTicks);
		GlidingBlock block = new GlidingBlock(level, piece, shift,
				piece.role() != Role.STAYS && piece.state().is(ModBlocks.SPEAKER_TRIPOD));
		if (!piece.state().is(LineArrayBlocks.HOIST_CHAIN)) {
			return new Drawn(block, shift, 1);
		}
		if (piece.role() == Role.VANISHES) {
			return new Drawn(block, shift, Glide.chainHeight(shift + 1));
		}
		boolean highest = moving.down() && level.getBlockState(piece.pos().above()).is(LineArrayBlocks.HOIST);
		return new Drawn(block, shift, highest ? Glide.chainHeight(shift) : 1);
	}

	private void submit(LevelRenderContext context) {
		Vec3 camera = context.levelState().cameraRenderState.pos;
		PoseStack pose = context.poseStack();
		for (Drawn drawn : frame) {
			BlockPos pos = drawn.block().blockPos;
			pose.pushPose();
			pose.translate(pos.getX() - camera.x, pos.getY() + drawn.shift() - camera.y, pos.getZ() - camera.z);
			pose.scale(1, (float) drawn.height(), 1);
			context.submitNodeCollector().submitMovingBlock(pose, drawn.block(), 0);
			pose.popPose();
		}
	}
}
