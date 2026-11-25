package com.ravecraft.mod.item;

import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.world.cable.CableGesture;
import com.ravecraft.mod.world.cable.PendingCables;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** A cable between two devices: one click on each lays it. It takes a dye. */
public class AudioCableItem extends Item {
	private static final int RGB = 0xFFFFFF;

	/**
	 * An audio cable.
	 *
	 * @param properties the item's properties
	 */
	public AudioCableItem(Properties properties) {
		super(properties);
	}

	/**
	 * The colour of a cable.
	 *
	 * @param stack the cable
	 * @return its colour as 0xRRGGBB, or {@link Segment#NO_COLOR} when it was never dyed
	 */
	public static int color(ItemStack stack) {
		DyedItemColor dye = stack.get(DataComponents.DYED_COLOR);
		return dye == null ? Segment.NO_COLOR : dye.rgb() & RGB;
	}

	/** Devices take the cable of a sneaking player too. Another block stops the click, which would cancel the cable. */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null || !player.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}
		InteractionResult result = CableGesture.use(player, context.getItemInHand(), context.getClickedPos(),
				context.getClickLocation());
		return result == InteractionResult.PASS ? InteractionResult.FAIL : result;
	}

	/** A sneaking click in the air cancels the cable the player started. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!player.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server) {
			PendingCables.cancel(server);
		}
		return InteractionResult.SUCCESS;
	}
}
