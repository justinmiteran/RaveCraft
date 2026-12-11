package com.ravecraft.mod.block;

import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.world.ClientSide;
import com.ravecraft.mod.world.audio.SpeakerHosts;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** What a speaker block does once placed, and on a click with an empty hand. */
final class SpeakerPlacement {
	private SpeakerPlacement() {
	}

	/**
	 * Gives a speaker placed in creative a fresh identity, since the stack is not consumed and copies would share one,
	 * then registers the speaker where it lives.
	 */
	static void placed(Level level, BlockPos pos, @Nullable LivingEntity by) {
		if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof SpeakerBlockEntity speaker)) {
			return;
		}
		if (by instanceof Player player && player.hasInfiniteMaterials()) {
			speaker.setData(SpeakerData.create().withSettings(speaker.data().settings()));
		}
		// The id is final here (from the item, or refreshed above): register where it lives.
		SpeakerHosts.of(level.getServer()).placed(speaker);
	}

	/**
	 * Sneaking toggles the speaker's power; otherwise the client opens its screen, titled with the item's custom name
	 * when it has one, or with {@code name}.
	 */
	static void clicked(Level level, BlockPos pos, Player player, Component name) {
		if (!(level.getBlockEntity(pos) instanceof SpeakerBlockEntity speaker)) {
			return;
		}
		if (player.isSecondaryUseActive()) {
			if (!level.isClientSide()) {
				speaker.togglePower();
			}
		} else if (level.isClientSide()) {
			ClientSide.of(level).speakerScreens().open(speaker.data().id(),
					speaker.customName() != null ? speaker.customName() : name,
					level.getBlockState(pos).getBlock() instanceof MediaPlayerBlock ? pos : null);
		}
	}
}
