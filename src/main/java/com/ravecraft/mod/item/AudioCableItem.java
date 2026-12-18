package com.ravecraft.mod.item;

import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.world.ClientSide;
import com.ravecraft.mod.world.cable.CableClipGesture;
import com.ravecraft.mod.world.cable.CableGesture;
import com.ravecraft.mod.world.cable.LocalCables;
import com.ravecraft.mod.world.cable.LooseCableGesture;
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

	/**
	 * Devices take the cable of a sneaking player. Another block takes a clip while a cable is started, on the client
	 * too so that the other hand's item does not run after it; otherwise it stops a sneaking click, which would cancel
	 * the cable.
	 */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null) {
			return InteractionResult.PASS;
		}
		if (player.isSecondaryUseActive()) {
			InteractionResult result = CableGesture.use(player, context.getItemInHand(), context.getClickedPos(),
					context.getClickLocation());
			if (result != InteractionResult.PASS) {
				return result;
			}
		}
		if (player instanceof ServerPlayer server) {
			InteractionResult result = onServer(server, context);
			if (result != InteractionResult.PASS) {
				return result;
			}
		}
		return clientClick(player, context, ClientSide.of(context.getLevel()).localCables());
	}

	/** The server's side of a click on a block: a clip while a cable is started, else a clip aimed at. */
	private static InteractionResult onServer(ServerPlayer player, UseOnContext context) {
		if (PendingCables.of(player.level().getServer()).held(player).isPresent()) {
			return CableClipGesture.clip(player, context.getItemInHand(), context.getClickedPos(),
					context.getClickedFace(), context.getClickLocation());
		}
		return LooseCableGesture.grab(player, context.getItemInHand(), context.getClickedPos(),
				context.getClickedFace(), context.getClickLocation());
	}

	/**
	 * A click that neither takes a device nor fixes a clip on the server: a sneaking one stops there; on the client,
	 * one the server takes for a clip succeeds, so that the other hand is not tried after it.
	 *
	 * @param player the clicking player
	 * @param context the click
	 * @param cables the cables the client knows
	 * @return what the click does
	 */
	public static InteractionResult clientClick(Player player, UseOnContext context, LocalCables cables) {
		if (player.isSecondaryUseActive()) {
			return InteractionResult.FAIL;
		}
		boolean clipsOnClient = !(player instanceof ServerPlayer)
				&& (cables.started(player, color(context.getItemInHand())) || aimsAClip(context, cables));
		return clipsOnClient ? InteractionResult.SUCCESS : InteractionResult.PASS;
	}

	/** Whether a click aims a clip this client knows, or near a loose end, which the server takes as it does. */
	private static boolean aimsAClip(UseOnContext context, LocalCables cables) {
		return cables.near(context.getClickedPos(), context.getClickedFace(), context.getClickLocation())
				|| cables.nearLooseEnd(context.getLevel(), context.getClickLocation());
	}

	/** A sneaking click in the air leaves the cable the player started hanging, or cancels it when it has no clip. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!player.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server) {
			PendingCables.of(server.level().getServer()).pause(server);
		}
		return InteractionResult.SUCCESS;
	}
}
