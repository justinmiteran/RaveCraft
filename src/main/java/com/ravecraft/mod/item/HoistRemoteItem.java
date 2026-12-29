package com.ravecraft.mod.item;

import com.ravecraft.mod.block.HoistLift;
import com.ravecraft.mod.core.speaker.Glide;
import com.ravecraft.mod.core.speaker.HoistLinks;
import com.ravecraft.mod.core.speaker.HoistRules;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The hoist remote: a click on a chain hoist links it, a click elsewhere moves all the linked ones together. */
public class HoistRemoteItem extends Item {
	/** Ticks a click that links waits before the next one, so that a held one does not unlink at once. */
	private static final int WAIT = 10;

	/**
	 * A hoist remote.
	 *
	 * @param properties the item's properties
	 */
	public HoistRemoteItem(Properties properties) {
		super(properties);
	}

	/** Links the clicked hoist, or unlinks it. Any other block is ignored, so that the game goes on to {@link #use}. */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		Player player = context.getPlayer();
		if (player == null || !level.getBlockState(pos).is(LineArrayBlocks.HOIST)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			toggle(player, context.getItemInHand(), GlobalPos.of(level.dimension(), pos));
		}
		return InteractionResult.SUCCESS;
	}

	/** Raises the linked hoists by one block; sneaking, lowers them. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel server) {
			ItemStack remote = player.getItemInHand(hand);
			List<GlobalPos> links = links(remote);
			if (links.isEmpty()) {
				tell(player, "none");
			} else {
				player.getCooldowns().addCooldown(remote, Glide.PACE_TICKS);
				move(server, player, remote, links);
			}
		}
		return InteractionResult.SUCCESS;
	}

	private static List<GlobalPos> links(ItemStack remote) {
		return remote.getOrDefault(ModDataComponents.HOISTS, List.of());
	}

	private static void toggle(Player player, ItemStack remote, GlobalPos hoist) {
		Optional<List<GlobalPos>> links = HoistLinks.toggle(links(remote), hoist);
		if (links.isEmpty()) {
			tell(player, "full", HoistLinks.MAX);
			return;
		}
		player.getCooldowns().addCooldown(remote, WAIT);
		remote.set(ModDataComponents.HOISTS, links.get());
		tell(player, "linked", links.get().size(), HoistLinks.MAX);
	}

	/**
	 * Checks every link before anything moves: still there, in reach, allowed. The broken ones go first, or two of them
	 * too far apart to be both in reach would stay linked for good.
	 */
	private static void move(ServerLevel level, Player player, ItemStack remote, List<GlobalPos> links) {
		List<GlobalPos> left = links.stream().filter(link -> !inReach(level, player, link)
				|| level.getBlockState(link.pos()).is(LineArrayBlocks.HOIST)).toList();
		if (left.size() < links.size()) {
			remote.set(ModDataComponents.HOISTS, left);
			tell(player, "gone");
			return;
		}
		if (!links.stream().allMatch(link -> inReach(level, player, link))) {
			tell(player, "out_of_reach");
			return;
		}
		List<BlockPos> hoists = links.stream().map(GlobalPos::pos).toList();
		if (!player.mayBuild() || !hoists.stream().allMatch(hoist -> level.mayInteract(player, hoist))) {
			tell(player, "forbidden");
			return;
		}
		HoistRules.Move move = HoistLift.step(level, hoists, player.isSecondaryUseActive());
		if (move != HoistRules.Move.OK) {
			HoistLift.tell(player, move);
		}
	}

	/** Whether a hoist can be looked at: in this dimension, near the player and in a loaded chunk. */
	private static boolean inReach(ServerLevel level, Player player, GlobalPos link) {
		return link.dimension().equals(level.dimension())
				&& player.position().distanceTo(Vec3.atCenterOf(link.pos())) <= HoistLinks.RANGE
				&& level.isLoaded(link.pos());
	}

	private static void tell(Player player, String message, Object... args) {
		player.sendOverlayMessage(Component.translatable("message.ravecraft.hoist_remote." + message, args));
	}
}
