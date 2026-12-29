package com.ravecraft.mod.client.render;

import com.ravecraft.mod.core.speaker.Glide;
import com.ravecraft.mod.world.LiftNotice.Piece;
import com.ravecraft.mod.world.LiftNotice.Role;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

/**
 * A moving block that still knows its block entity, which holds the dye of a speaker. The plate of a tripod slides like
 * a real one: its mast stays in the part below, and the collar at the joint does not move.
 */
final class GlidingBlock extends MovingBlockRenderState {
	private static final int CORNERS = 4;
	/** Tells the foot of the mast, at the bottom of its cell, from the top of the collar. */
	private static final double FOOT = Glide.COLLAR / 2;
	private final @Nullable BlockEntity entity;
	private final boolean plate;
	/** How far the plate is above the place where it is fully raised. */
	private final double raised;

	/**
	 * The block of a piece.
	 *
	 * @param level the level
	 * @param piece the piece
	 * @param shift how far above its cell it is drawn, in blocks
	 * @param plate whether it is the plate of a tripod
	 */
	GlidingBlock(ClientLevel level, Piece piece, double shift, boolean plate) {
		entity = level.getBlockEntity(piece.pos());
		this.plate = plate;
		raised = piece.role() == Role.VANISHES ? shift - 1 : shift;
		randomSeedPos = piece.pos();
		blockPos = piece.pos();
		blockState = piece.state();
		biome = level.getBiome(piece.pos());
		cardinalLighting = level.cardinalLighting();
		lightEngine = level.getLightEngine();
	}

	@Override
	public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
		return pos.equals(blockPos) ? entity : null;
	}

	/** Draws the block's faces, those of a plate shaped to its height. */
	void emit(QuadEmitter emitter, Runnable faces) {
		if (!plate) {
			faces.run();
			return;
		}
		emitter.pushTransform(this::slide);
		faces.run();
		emitter.popTransform();
	}

	/** Keeps the collar at the joint and the foot of the mast in the part below; false hides a collar under the plate. */
	private boolean slide(MutableQuadView quad) {
		boolean collar = true;
		for (int i = 0; i < CORNERS; i++) {
			collar &= quad.y(i) < Glide.COLLAR + FOOT;
		}
		for (int i = 0; i < CORNERS; i++) {
			if (collar) {
				quad.pos(i, quad.x(i), (float) (quad.y(i) - raised), quad.z(i));
			} else if (quad.y(i) < FOOT) {
				quad.pos(i, quad.x(i), (float) Glide.mastBottom(raised), quad.z(i));
			}
		}
		// Moved past its cell, a face would be darkened as if it were inside the next block.
		quad.ambientOcclusion(TriState.FALSE);
		return !collar || Glide.collarShown(raised);
	}
}
