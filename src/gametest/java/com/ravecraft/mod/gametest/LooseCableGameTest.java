package com.ravecraft.mod.gametest;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.cable.Lay;
import com.ravecraft.mod.core.cable.LooseCable;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.cable.SocketRef;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.cable.PendingCables;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** Pausing a cable: it stays plugged at its start, hanging from its last clip. */
public class LooseCableGameTest {
	private static final BlockPos TOP = new BlockPos(3, 2, 1);
	private static final BlockPos FLOOR = new BlockPos(5, 1, 4);
	private static final int STACK = 5;
	private static final int FULL_STACK = 64;
	private static final int SPARE_SLOT = 5;

	private static Optional<LooseCable> loose(GameTestHelper h) {
		var graph = CableNetworkGameTest.network(h).graph();
		var pos = CableDevice.pos(h.absolutePos(TOP));
		return graph.allLoose().stream().filter(cable -> cable.socket().pos().equals(pos)).findFirst();
	}

	private static int carried(ServerPlayer player) {
		return player.getInventory().getNonEquipmentItems().stream()
				.filter(stack -> stack.is(ModItems.AUDIO_CABLE)).mapToInt(ItemStack::getCount).sum();
	}

	private static void sneakInTheAir(GameTestHelper h, ServerPlayer player) {
		player.setShiftKeyDown(true);
		player.gameMode.useItem(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		player.setShiftKeyDown(false);
	}

	/** Starts at the top and fixes {@code clips} clips on the floor and the block beside it. */
	private static ItemStack startWithClips(GameTestHelper h, ServerPlayer player, int clips) {
		CableGestureGameTest.devices(h);
		h.setBlock(FLOOR.east(), Blocks.STONE);
		ItemStack stack = CableGestureGameTest.cables(STACK);
		Clicks.click(h, player, TOP, stack, false);
		for (int i = 0; i < clips; i++) {
			Clicks.click(h, player, i == 0 ? FLOOR : FLOOR.east(), stack, false);
		}
		return stack;
	}

	@GameTest
	public void sneakingInTheAirLeavesALooseEnd(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = startWithClips(h, player, 2);
		sneakInTheAir(h, player);
		h.assertValueEqual(loose(h).map(cable -> cable.clips().size()).orElse(0), 2, "clips of the loose cable");
		h.assertFalse(PendingCables.of(player).isPresent(), "no lay is pending");
		h.assertValueEqual(STACK - stack.getCount(), 3, "cables used: 2 clips and 1 piece");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void pausingWithoutClipsCancels(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = startWithClips(h, player, 0);
		sneakInTheAir(h, player);
		h.assertTrue(loose(h).isEmpty(), "no loose cable");
		h.assertFalse(PendingCables.of(player).isPresent(), "no lay is pending");
		h.assertValueEqual(stack.getCount(), STACK, "cables");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void pausingWithoutASpareCancels(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		startWithClips(h, player, 1);
		for (int slot = 0; slot < player.getInventory().getNonEquipmentItems().size(); slot++) {
			player.getInventory().setItem(slot, ItemStack.EMPTY);
		}
		h.assertFalse(PendingCables.pause(player), "nothing to pause with");
		h.assertTrue(loose(h).isEmpty(), "no loose cable");
		h.assertFalse(PendingCables.of(player).isPresent(), "no lay is pending");
		h.assertValueEqual(carried(player), 1, "the clip is refunded");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void pausingWithAFullInventoryTakesFromTheSpare(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = startWithClips(h, player, 1);
		int slots = player.getInventory().getNonEquipmentItems().size();
		for (int slot = 0; slot < slots; slot++) {
			if (player.getInventory().getItem(slot) != stack) {
				player.getInventory().setItem(slot, new ItemStack(Items.DIRT, FULL_STACK));
			}
		}
		h.assertTrue(PendingCables.pause(player), "paused");
		h.assertValueEqual(loose(h).map(cable -> cable.units()).orElse(0), 2, "value of the loose cable");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void switchingItemsKeepsTheLay(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		startWithClips(h, player, 1);
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		PendingCables.tick(h.getLevel().getServer());
		h.assertTrue(PendingCables.of(player).isPresent(), "the lay is still pending");
		player.setItemInHand(InteractionHand.MAIN_HAND, CableGestureGameTest.cables(1));
		PendingCables.tick(h.getLevel().getServer());
		h.assertTrue(PendingCables.of(player).isPresent(), "the lay survives another colour in hand");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void leavingTheGameLeavesALooseEnd(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		startWithClips(h, player, 1);
		var server = h.getLevel().getServer();
		ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(player.connection, server);
		h.assertTrue(loose(h).isPresent(), "a loose cable");
		h.assertFalse(PendingCables.of(player).isPresent(), "no lay is pending");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aLayThatOwnsItsPieceHoldsItsUnits(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		BlockPos top = h.absolutePos(TOP);
		PendingCables.startFrom(player, top, new Lay(new SocketRef(CableDevice.pos(top), 0), Segment.NO_COLOR, List.of()));
		h.assertValueEqual(PendingCables.of(player).orElseThrow().paid(), 1, "units held");
		h.assertTrue(PendingCables.of(player).orElseThrow().owned(), "owned");
		PendingCables.cancel(player);
		h.assertValueEqual(carried(player), 1, "refunded");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	private static int units(GameTestHelper h, ServerPlayer player) {
		int world = loose(h).map(LooseCable::units).orElse(0);
		int held = PendingCables.of(player).map(PendingCables.Start::paid).orElse(0);
		return world + held + carried(player);
	}

	@GameTest
	public void startingAnotherColourKeepsTheFirstLay(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		startWithClips(h, player, 1);
		ItemStack red = CableGestureGameTest.cables(1);
		red.set(net.minecraft.core.component.DataComponents.DYED_COLOR,
				new net.minecraft.world.item.component.DyedItemColor(0xB02E26));
		player.getInventory().setItem(SPARE_SLOT, player.getMainHandItem());
		player.setItemInHand(InteractionHand.MAIN_HAND, red);
		int before = units(h, player);
		Clicks.click(h, player, new BlockPos(3, 2, 4), red, false);
		h.assertTrue(loose(h).isPresent(), "the first lay became a loose cable");
		h.assertValueEqual(units(h, player), before, "units in the world and the inventory");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void dyingLeavesALooseEnd(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		startWithClips(h, player, 1);
		player.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
		player.hurtServer(h.getLevel(), h.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
		h.assertFalse(player.isAlive(), "dead");
		h.assertValueEqual(loose(h).map(cable -> cable.clips().size()).orElse(0), 1, "clips of the loose cable");
		h.assertFalse(PendingCables.of(player).isPresent(), "no lay is pending");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void pausingDropsTheClipsWhoseHostIsGone(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = startWithClips(h, player, 2);
		h.setBlock(FLOOR.east(), Blocks.AIR);
		int before = stack.getCount();
		h.assertTrue(PendingCables.pause(player), "paused");
		h.assertValueEqual(loose(h).map(cable -> cable.clips().size()).orElse(0), 1, "clips of the loose cable");
		h.assertValueEqual(before - stack.getCount(), 0, "one refunded, one taken for the piece");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}
}
