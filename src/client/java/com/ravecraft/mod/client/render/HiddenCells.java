package com.ravecraft.mod.client.render;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.client.ClientParts;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import java.util.Collection;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The cells whose block the terrain leaves out, since it is drawn gliding ({@link GlideRenderer}). Read by the threads
 * that build the terrain.
 */
public final class HiddenCells {
	private final Set<BlockPos> cells = ConcurrentHashMap.newKeySet();

	/** Lets the terrain leave out the blocks that tripods and chain hoists move. */
	public static void register() {
		ModelLoadingPlugin.register(plugin -> plugin.modifyBlockModelAfterBake().register(ModelModifier.WRAP_PHASE,
				(model, context) -> glides(context.state()) ? new Hideable(model) : model));
	}

	private static boolean glides(BlockState state) {
		return state.getBlock() instanceof LinkedSpeakerBlock || state.is(ModBlocks.SPEAKER_TRIPOD)
				|| state.is(LineArrayBlocks.BUMPER) || state.is(LineArrayBlocks.HOIST_CHAIN);
	}

	/**
	 * Leaves out the block of a cell, from the next time its terrain is built.
	 *
	 * @param pos the cell
	 */
	void hide(BlockPos pos) {
		cells.add(pos.immutable());
	}

	/**
	 * Draws the blocks of these cells with the terrain again, from the next time it is built.
	 *
	 * @param shown the cells
	 */
	void show(Collection<BlockPos> shown) {
		shown.forEach(cells::remove);
	}

	private boolean contains(BlockPos pos) {
		return !cells.isEmpty() && cells.contains(pos);
	}

	/** A block's model, empty in the terrain while its cell is hidden. */
	private static final class Hideable extends WrapperBlockStateModel {
		private Hideable(BlockStateModel model) {
			super(model);
		}

		@Override
		public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state,
				RandomSource random, Predicate<@Nullable Direction> cullTest) {
			if (level instanceof GlidingBlock block) {
				block.emit(emitter, () -> super.emitQuads(emitter, level, pos, state, random, cullTest));
			} else if (level instanceof MovingBlockRenderState
					|| !ClientParts.of(Minecraft.getInstance()).hiddenCells().contains(pos)) {
				super.emitQuads(emitter, level, pos, state, random, cullTest);
			}
		}
	}
}
