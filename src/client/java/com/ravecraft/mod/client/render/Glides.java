package com.ravecraft.mod.client.render;

import com.ravecraft.mod.core.speaker.Glide;
import com.ravecraft.mod.world.LiftNotice;
import com.ravecraft.mod.world.LiftNotice.Piece;
import com.ravecraft.mod.world.LiftNotice.Role;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** The tripods and chain hoists that move on this client's screen, from the server's notice until they are at rest. */
public final class Glides {
	/** How long the blocks are still drawn at rest, in ticks: the time for the terrain to show them again. */
	private static final int REST_TICKS = 5;
	private final List<Moving> moving = new ArrayList<>();
	private final HiddenCells hidden;

	/** One movement on the screen. */
	static final class Moving {
		private final LiftNotice notice;
		private final Glide glide;
		private int age;

		private Moving(LiftNotice notice, Glide glide) {
			this.notice = notice;
			this.glide = glide;
		}

		List<Piece> pieces() {
			return notice.pieces();
		}

		boolean down() {
			return notice.down();
		}

		/** How far above its cell a piece is drawn, in blocks. */
		double shift(Piece piece, float partialTicks) {
			return piece.role() == Role.STAYS ? 0 : glide.shift(age + partialTicks);
		}

		private List<BlockPos> cells() {
			return pieces().stream().filter(piece -> piece.role() != Role.VANISHES).map(Piece::pos).toList();
		}

		/** Whether a block that glides in this movement glides on in the other one, which is then its next step. */
		private boolean meets(LiftNotice other) {
			return pieces().stream().anyMatch(piece -> piece.role() != Role.STAYS && glidesOn(piece, other));
		}

		private static boolean glidesOn(Piece piece, LiftNotice other) {
			BlockPos to = other.down() ? piece.pos().below() : piece.pos().above();
			return other.pieces().stream().anyMatch(next -> next.role() != Role.STAYS && next.pos().equals(to)
					&& next.state().is(piece.state().getBlock()));
		}
	}

	/**
	 * No movement yet.
	 *
	 * @param hidden the cells the terrain leaves out
	 */
	public Glides(HiddenCells hidden) {
		this.hidden = hidden;
	}

	/**
	 * Starts a movement, from where its blocks are drawn when they already move.
	 *
	 * @param notice what moved
	 */
	public void start(LiftNotice notice) {
		Optional<Moving> before = moving.stream().filter(old -> old.meets(notice)).findFirst();
		before.ifPresent(old -> {
			moving.remove(old);
			hidden.show(old.cells());
			redraw(Minecraft.getInstance().level, old);
		});
		Moving next = new Moving(notice, before.map(old -> old.glide.next(notice.down(), old.age))
				.orElseGet(() -> Glide.step(notice.down())));
		moving.add(next);
		next.cells().forEach(hidden::hide);
		redraw(Minecraft.getInstance().level, next);
	}

	/**
	 * Counts one tick of every movement.
	 *
	 * @param level the client level, or null
	 */
	public void tick(@Nullable ClientLevel level) {
		for (Moving each : List.copyOf(moving)) {
			each.age++;
			if (each.age == Glide.TICKS) {
				hidden.show(each.cells());
				redraw(level, each);
			} else if (each.age >= Glide.TICKS + REST_TICKS) {
				moving.remove(each);
				// Once more: an older image of the terrain, without the blocks, may have come last.
				redraw(level, each);
			}
		}
	}

	/** Forgets every movement, as the connection ends. */
	public void clear() {
		moving.forEach(each -> hidden.show(each.cells()));
		moving.clear();
	}

	/** The movements to draw. */
	List<Moving> all() {
		return moving;
	}

	/**
	 * How far above its cell the block at {@code pos} is drawn.
	 *
	 * @param pos the cell
	 * @param partialTicks how far the frame is into the tick
	 * @return the distance in blocks, 0 for a block at rest
	 */
	double shift(BlockPos pos, float partialTicks) {
		for (Moving each : moving) {
			for (Piece piece : each.pieces()) {
				if (piece.role() == Role.MOVES && piece.pos().equals(pos)) {
					return each.shift(piece, partialTicks);
				}
			}
		}
		return 0;
	}

	/** Has the terrain around the blocks of a movement built again. */
	private static void redraw(@Nullable ClientLevel level, Moving moving) {
		if (level != null) {
			for (BlockPos pos : moving.cells()) {
				BlockState state = level.getBlockState(pos);
				level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
			}
		}
	}
}
