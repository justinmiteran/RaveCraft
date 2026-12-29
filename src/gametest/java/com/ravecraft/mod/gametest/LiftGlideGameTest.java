package com.ravecraft.mod.gametest;

import com.ravecraft.mod.block.LiftGlide;
import com.ravecraft.mod.block.TripodBlock;
import com.ravecraft.mod.block.TripodLift;
import com.ravecraft.mod.core.speaker.Glide;
import com.ravecraft.mod.network.payload.LiftPayload;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.LiftNotice;
import com.ravecraft.mod.world.LiftNotice.Piece;
import com.ravecraft.mod.world.LiftNotice.Role;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** What players are told of a tripod or a chain hoist that moves, and the pace of a held click. */
public class LiftGlideGameTest {
	private static final BlockPos HOIST = new BlockPos(3, 7, 4);
	private static final BlockPos BASE = new BlockPos(3, 2, 3);

	private static BlockState part(int height, int part) {
		return ModBlocks.SPEAKER_TRIPOD.defaultBlockState().setValue(TripodBlock.HEIGHT, height)
				.setValue(TripodBlock.PART, part);
	}

	private static Piece moves(GameTestHelper h, BlockPos pos) {
		return new Piece(h.absolutePos(pos), h.getBlockState(pos), Role.MOVES);
	}

	private static LiftNotice hoist(GameTestHelper h, int chain, boolean down) {
		return LiftGlide.hoist(h.getLevel(), h.absolutePos(HOIST), chain,
				List.of(h.absolutePos(HOIST.below(chain + 1)), h.absolutePos(HOIST.below(chain + 2))), down);
	}

	@GameTest
	public void theChainAndTheColumnGlide(GameTestHelper h) {
		ChainHoistGameTest.hoisted(h, HOIST, 1, 1);
		List<Piece> column = List.of(moves(h, HOIST.below(1)), moves(h, HOIST.below(2)), moves(h, HOIST.below(3)));
		h.assertValueEqual(hoist(h, 1, true), new LiftNotice(true, column), "lowered");
		Piece wound = new Piece(h.absolutePos(HOIST), LineArrayBlocks.HOIST_CHAIN.defaultBlockState(), Role.VANISHES);
		h.assertValueEqual(hoist(h, 1, false).pieces(),
				List.of(wound, column.get(0), column.get(1), column.get(2)), "raised");
		h.succeed();
	}

	@GameTest
	public void thePlateSlidesOutOfTheTripodAndBack(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.SPEAKER_TRIPOD, BASE);
		BlockPos base = h.absolutePos(BASE);
		TripodLift.raise(h.getLevel(), base);
		h.assertValueEqual(LiftGlide.tripod(h.getLevel(), base, 1, 2, false),
				new LiftNotice(false, List.of(new Piece(base.above(), part(2, 1), Role.MOVES))), "raised");
		TripodLift.lower(h.getLevel(), base);
		h.assertValueEqual(LiftGlide.tripod(h.getLevel(), base, 2, 1, false),
				new LiftNotice(true, List.of(new Piece(base, part(2, 0), Role.STAYS),
						new Piece(base, part(2, 1), Role.VANISHES))), "lowered");
		h.succeed();
	}

	@GameTest
	public void theNoticeCrossesTheNetwork(GameTestHelper h) {
		ChainHoistGameTest.hoisted(h, HOIST, 1, 1);
		LiftPayload sent = new LiftPayload(hoist(h, 1, false));
		ByteBuf buffer = Unpooled.buffer();
		LiftPayload.CODEC.encode(buffer, sent);
		h.assertValueEqual(LiftPayload.CODEC.decode(buffer), sent, "payload");
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void aHeldClickWaitsBetweenSteps(GameTestHelper h) {
		ChainHoistGameTest.hoisted(h, HOIST, 0, 1);
		LinkedSpeakerGameTest.place(h, ModBlocks.SPEAKER_TRIPOD, new BlockPos(5, 2, 1));
		ServerPlayer player = Clicks.player(h);
		both(h, player);
		both(h, player);
		assertSteps(h, 1);
		h.runAfterDelay(Glide.PACE_TICKS + 1, () -> {
			both(h, player);
			assertSteps(h, 2);
			SharedQueueGameTest.leave(h, player);
			h.succeed();
		});
	}

	private static void both(GameTestHelper h, ServerPlayer player) {
		Clicks.click(h, player, HOIST, ItemStack.EMPTY, true);
		Clicks.click(h, player, new BlockPos(5, 2, 1), ItemStack.EMPTY, false);
	}

	private static void assertSteps(GameTestHelper h, int steps) {
		h.assertBlockPresent(LineArrayBlocks.BUMPER, HOIST.below(steps + 1));
		h.assertBlockProperty(new BlockPos(5, 2, 1), TripodBlock.HEIGHT, steps + 1);
	}
}
