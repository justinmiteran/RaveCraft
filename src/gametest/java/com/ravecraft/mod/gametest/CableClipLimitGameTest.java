package com.ravecraft.mod.gametest;

import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.cable.graph.CableLimits;
import com.ravecraft.mod.world.ServerParts;
import com.ravecraft.mod.world.cable.PendingCables;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** The server's limit on how many clips one cable takes. */
public class CableClipLimitGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos FLOOR = new BlockPos(5, 1, 4);

	@GameTest
	public void theServerSetsHowManyClipsACableTakes(GameTestHelper h) {
		CableGestureGameTest.devices(h);
		h.setBlock(FLOOR.east(), Blocks.STONE);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = CableGestureGameTest.cables(3);
		AcousticSettings defaults = ServerParts.of(h.getLevel().getServer()).acoustics().get();
		try {
			ServerParts.of(h.getLevel().getServer()).acoustics().set(withMaxClips(defaults, 1));
			Clicks.click(h, player, PLAYER, stack, false);
			Clicks.click(h, player, FLOOR, stack, false);
			Clicks.click(h, player, FLOOR.east(), stack, false);
		} finally {
			ServerParts.of(h.getLevel().getServer()).acoustics().set(defaults);
		}
		h.assertValueEqual(stack.getCount(), 2, "cables after one clip and one refused");
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().size(), 1, "clips");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	private static AcousticSettings withMaxClips(AcousticSettings s, int maxClips) {
		return new AcousticSettings(s.rolloff(), s.fadeFraction(), s.audibilityThresholdDb(), s.maxRange(),
				s.referenceLevelDb(), s.profiles(), s.occlusion(), s.reverb(),
				new CableLimits(s.cables().maxLength(), s.cables().maxSpeakers(), maxClips), s.amps());
	}
}
