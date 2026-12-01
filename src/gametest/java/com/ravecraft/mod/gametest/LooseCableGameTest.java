package com.ravecraft.mod.gametest;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableUnits;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClipFace;
import com.ravecraft.mod.core.cable.ConnectResult;
import com.ravecraft.mod.core.cable.Lay;
import com.ravecraft.mod.core.cable.LooseCable;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.cable.SocketRef;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.cable.PendingCables;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Pausing a cable: it stays plugged at its start, hanging from its last clip. */
public class LooseCableGameTest {
	/** Along the tail that trails east of the floor clip: past the reach of the clip, within the wide aim. */
	private static final double TAIL_AIM = 0.35;
	private static final BlockPos TOP = new BlockPos(3, 2, 1);
	private static final BlockPos FLOOR = new BlockPos(5, 1, 4);
	private static final int STACK = 5;
	private static final int FULL_STACK = 64;
	private static final int SPARE_SLOT = 5;

	static Optional<LooseCable> loose(GameTestHelper h) {
		var graph = CableNetworkGameTest.network(h).graph();
		var pos = CableDevice.pos(h.absolutePos(TOP));
		return graph.allLoose().stream().filter(cable -> cable.socket().pos().equals(pos)).findFirst();
	}

	static int carried(ServerPlayer player) {
		return player.getInventory().getNonEquipmentItems().stream()
				.filter(stack -> stack.is(ModItems.AUDIO_CABLE)).mapToInt(ItemStack::getCount).sum();
	}

	static void sneakInTheAir(GameTestHelper h, ServerPlayer player) {
		player.setShiftKeyDown(true);
		player.gameMode.useItem(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		player.setShiftKeyDown(false);
	}

	/** Starts at the top and fixes {@code clips} clips on the floor and the block beside it. */
	static ItemStack startWithClips(GameTestHelper h, ServerPlayer player, int clips) {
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

	/** Puts the cables in hand away in another slot, and {@code held} in the hand instead. */
	private static void switchTo(ServerPlayer player, ItemStack held) {
		player.getInventory().setItem(SPARE_SLOT, player.getMainHandItem());
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
	}

	@GameTest
	public void switchingItemsPausesTheLay(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		startWithClips(h, player, 1);
		int before = units(h, player);
		switchTo(player, new ItemStack(Items.DIRT));
		PendingCables.tick(h.getLevel().getServer());
		h.assertFalse(PendingCables.of(player).isPresent(), "no lay is pending");
		h.assertValueEqual(loose(h).map(cable -> cable.clips().size()).orElse(0), 1, "clips of the loose cable");
		h.assertValueEqual(units(h, player), before, "units in the world and the inventory");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void switchingToAnotherColourPausesTheLay(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		startWithClips(h, player, 1);
		ItemStack red = CableGestureGameTest.cables(1);
		red.set(DataComponents.DYED_COLOR, new DyedItemColor(RED));
		switchTo(player, red);
		PendingCables.tick(h.getLevel().getServer());
		h.assertFalse(PendingCables.of(player).isPresent(), "no lay is pending");
		h.assertTrue(loose(h).isPresent(), "a loose cable");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void switchingItemsWithoutClipsCancelsTheLay(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		startWithClips(h, player, 0);
		switchTo(player, ItemStack.EMPTY);
		PendingCables.tick(h.getLevel().getServer());
		h.assertFalse(PendingCables.of(player).isPresent(), "no lay is pending");
		h.assertTrue(loose(h).isEmpty(), "no loose cable");
		h.assertValueEqual(carried(player), STACK, "cables");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void theCableInTheOtherHandKeepsTheLay(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		startWithClips(h, player, 1);
		player.setItemInHand(InteractionHand.OFF_HAND, player.getMainHandItem());
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		PendingCables.tick(h.getLevel().getServer());
		h.assertTrue(PendingCables.of(player).isPresent(), "the lay is still pending");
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

	private static final int RED = 0xB02E26;
	private static final int HAND_SLOT = 0;
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);

	/** Three stone blocks on the floor, a, b and c from the west, whose tops hold the clips. */
	static List<Clip> threeClips(GameTestHelper h) {
		BlockPos[] blocks = { FLOOR.west(), FLOOR, FLOOR.east() };
		List<Clip> clips = new ArrayList<>();
		for (BlockPos block : blocks) {
			h.setBlock(block, Blocks.STONE);
			BlockPos at = h.absolutePos(block);
			clips.add(new Clip(CableDevice.pos(at), ClipFace.UP,
					new Vec(at.getX() + 0.5, at.getY() + 1 + Pixels.ONE, at.getZ() + 0.5)));
		}
		return clips;
	}

	static ItemStack hand(ServerPlayer player, int count) {
		ItemStack stack = CableGestureGameTest.cables(count);
		player.getInventory().setItem(HAND_SLOT, stack);
		return stack;
	}

	static InteractionResult clickClip(GameTestHelper h, ServerPlayer player, Clip clip, ItemStack stack) {
		BlockPos at = CableDevice.blockPos(clip.host());
		return Clicks.clickAt(h, player, at, new Vec3(clip.spot().x(), at.getY() + 1, clip.spot().z()), stack, false);
	}

	static int world(GameTestHelper h) {
		var graph = CableNetworkGameTest.network(h).graph();
		return graph.all().stream().mapToInt(CableUnits::of).sum()
				+ graph.allLoose().stream().mapToInt(CableUnits::of).sum();
	}

	static int everything(GameTestHelper h, ServerPlayer player) {
		return world(h) + PendingCables.of(player).map(PendingCables.Start::paid).orElse(0) + carried(player);
	}

	private static ConnectResult laid(GameTestHelper h, List<Clip> clips) {
		return CableNetworkGameTest.network(h).connect(h.absolutePos(PLAYER), 0, h.absolutePos(TOP), 0,
				Segment.NO_COLOR, clips);
	}

	static Optional<LooseCable> looseAt(GameTestHelper h, BlockPos device) {
		return CableNetworkGameTest.network(h).graph()
				.loose(new SocketRef(CableDevice.pos(h.absolutePos(device)), 0));
	}

	@GameTest
	public void clickingALooseEndResumesTheLay(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = startWithClips(h, player, 2);
		sneakInTheAir(h, player);
		int before = everything(h, player);
		Clip end = loose(h).orElseThrow().end();
		clickClip(h, player, end, stack);
		var start = PendingCables.of(player).orElseThrow();
		h.assertValueEqual(start.clips().size(), 2, "clips of the lay");
		h.assertTrue(start.owned(), "the lay owns its piece");
		h.assertTrue(loose(h).isEmpty(), "no loose cable left");
		h.assertValueEqual(everything(h, player), before, "units");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void cuttingALaidCableAtAClip(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		List<Clip> clips = threeClips(h);
		h.assertValueEqual(laid(h, clips), ConnectResult.CONNECTED, "laid");
		ItemStack stack = hand(player, 2);
		int before = everything(h, player);
		clickClip(h, player, clips.get(2), stack);
		var start = PendingCables.of(player).orElseThrow();
		h.assertValueEqual(start.pos(), h.absolutePos(TOP), "the lay starts at the top");
		h.assertTrue(start.clips().isEmpty(), "no clip in the lay");
		h.assertValueEqual(looseAt(h, PLAYER).map(LooseCable::clips).orElseThrow(), clips.subList(0, 2),
				"clips of the loose cable");
		h.assertValueEqual(everything(h, player), before, "units");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void rejoiningMakesTheCableWholeAndGivesOneBack(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		List<Clip> clips = threeClips(h);
		laid(h, clips);
		ItemStack stack = hand(player, 2);
		int before = everything(h, player);
		clickClip(h, player, clips.get(2), stack);
		clickClip(h, player, clips.get(1), stack);
		var segment = CableNetworkGameTest.network(h).graph()
				.at(new SocketRef(CableDevice.pos(h.absolutePos(TOP)), 0)).orElseThrow();
		var from = new SocketRef(CableDevice.pos(h.absolutePos(PLAYER)), 0);
		h.assertValueEqual(segment.clipsFrom(from), clips.subList(0, 2), "clips of the cable");
		h.assertValueEqual(carried(player), 3, "one given back");
		h.assertFalse(PendingCables.of(player).isPresent(), "no lay is pending");
		h.assertValueEqual(everything(h, player), before, "units");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void rejoiningByTheTailOfTheLooseEnd(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		List<Clip> clips = threeClips(h);
		laid(h, clips);
		ItemStack stack = hand(player, 2);
		int before = everything(h, player);
		clickClip(h, player, clips.get(2), stack);
		Clip end = clips.get(1);
		BlockPos at = CableDevice.blockPos(end.host());
		Clicks.clickAt(h, player, at, new Vec3(end.spot().x() + TAIL_AIM, at.getY() + 1, end.spot().z()), stack,
				false);
		var segment = CableNetworkGameTest.network(h).graph()
				.at(new SocketRef(CableDevice.pos(h.absolutePos(TOP)), 0)).orElseThrow();
		var from = new SocketRef(CableDevice.pos(h.absolutePos(PLAYER)), 0);
		h.assertValueEqual(segment.clipsFrom(from), clips.subList(0, 2), "clips of the cable");
		h.assertValueEqual(carried(player), 3, "one given back");
		h.assertFalse(PendingCables.of(player).isPresent(), "no lay is pending");
		h.assertValueEqual(everything(h, player), before, "units");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void rewindingALooseCable(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		List<Clip> clips = threeClips(h);
		h.assertValueEqual(CableNetworkGameTest.network(h).leave(h.absolutePos(TOP), 0, Segment.NO_COLOR, clips),
				ConnectResult.CONNECTED, "loose cable");
		ItemStack stack = hand(player, 2);
		int before = everything(h, player);
		clickClip(h, player, clips.get(1), stack);
		var start = PendingCables.of(player).orElseThrow();
		h.assertValueEqual(start.clips(), clips.subList(0, 1), "clips of the lay");
		h.assertValueEqual(carried(player), 4, "two refunded");
		h.assertTrue(loose(h).isEmpty(), "no loose cable left");
		h.assertValueEqual(everything(h, player), before, "units");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aLooseEndOfAnotherColourIsRefused(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		List<Clip> clips = threeClips(h);
		CableNetworkGameTest.network(h).leave(h.absolutePos(PLAYER), 0, Segment.NO_COLOR, clips.subList(0, 1));
		BlockPos top = h.absolutePos(TOP);
		PendingCables.startFrom(player, top, new Lay(new SocketRef(CableDevice.pos(top), 0), RED, List.of()));
		ItemStack red = CableGestureGameTest.cables(1);
		red.set(DataComponents.DYED_COLOR, new DyedItemColor(RED));
		player.getInventory().setItem(HAND_SLOT, red);
		int before = everything(h, player);
		clickClip(h, player, clips.get(0), red);
		h.assertTrue(looseAt(h, PLAYER).isPresent(), "the loose cable stays");
		h.assertValueEqual(PendingCables.of(player).orElseThrow().paid(), 1, "the lay is unchanged");
		h.assertValueEqual(everything(h, player), before, "units");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aClickOffAnyClipStillFixesAClip(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = startWithClips(h, player, 1);
		BlockPos at = h.absolutePos(FLOOR);
		Clicks.clickAt(h, player, at, new Vec3(at.getX() + 0.5 + Pixels.of(5), at.getY() + 1, at.getZ() + 0.5), stack,
				false);
		h.assertValueEqual(PendingCables.of(player).orElseThrow().clips().size(), 2, "clips of the lay");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void anOwnedLayStillNeedsASpareCable(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		List<Clip> clips = threeClips(h);
		BlockPos top = h.absolutePos(TOP);
		PendingCables.startFrom(player, top,
				new Lay(new SocketRef(CableDevice.pos(top), 0), Segment.NO_COLOR, List.of()));
		ItemStack stack = hand(player, 1);
		clickClip(h, player, clips.get(1), stack);
		h.assertTrue(PendingCables.of(player).orElseThrow().clips().isEmpty(), "no clip is fixed");
		h.assertValueEqual(PendingCables.of(player).orElseThrow().paid(), 1, "units held");
		h.assertValueEqual(stack.getCount(), 1, "the cable in hand");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}
}
