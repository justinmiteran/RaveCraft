package com.ravecraft.mod.gametest;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClipFace;
import com.ravecraft.mod.core.cable.ConnectResult;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.cable.SocketRef;
import com.ravecraft.mod.core.cable.SocketSpots;
import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.cable.LocalCableStart;
import com.ravecraft.mod.world.cable.PendingCables;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Laying a cable with two clicks, cancelling it, and unplugging it. */
public class CableGestureGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos TOP = new BlockPos(3, 2, 1);
	private static final BlockPos SUB = new BlockPos(5, 2, 1);
	private static final BlockPos OTHER_PLAYER = new BlockPos(1, 2, 4);
	private static final BlockPos OTHER_TOP = new BlockPos(3, 2, 4);
	private static final BlockPos FLOOR = new BlockPos(5, 1, 4);
	private static final int TOO_FAR = 13;
	private static final int RED = 0xB02E26;
	private static final int FULL_STACK = 64;

	static void devices(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, TOP);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_SUB, SUB);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, OTHER_PLAYER);
		LinkedSpeakerGameTest.place(h, ModBlocks.MOLDED_TOP, OTHER_TOP);
		h.setBlock(FLOOR, Blocks.STONE);
	}

	static ItemStack cables(int count) {
		return new ItemStack(ModItems.AUDIO_CABLE, count);
	}

	private static ItemStack red(int count) {
		ItemStack stack = cables(count);
		stack.set(DataComponents.DYED_COLOR, new DyedItemColor(RED));
		return stack;
	}

	private static SocketRef socket(GameTestHelper h, BlockPos device, int socket) {
		return new SocketRef(CableDevice.pos(h.absolutePos(device)), socket);
	}

	private static Optional<Segment> at(GameTestHelper h, BlockPos device, int socket) {
		return CableNetworkGameTest.network(h).graph().at(socket(h, device, socket));
	}

	private static int cablesOf(GameTestHelper h, BlockPos device) {
		return CableNetworkGameTest.network(h).graph().segments(CableDevice.pos(h.absolutePos(device))).size();
	}

	/** Clicks the middle of a socket. */
	private static InteractionResult clickSocket(GameTestHelper h, ServerPlayer player, BlockPos device, int socket,
			ItemStack stack) {
		BlockPos pos = h.absolutePos(device);
		CableDevice entity = (CableDevice) h.getLevel().getBlockEntity(pos);
		Vec spot = SocketSpots.of(entity.device().orElseThrow(), CableDevice.pos(pos), socket);
		return Clicks.clickAt(h, player, pos, new Vec3(spot.x(), spot.y(), spot.z()), stack, false);
	}

	private static void pending(GameTestHelper h, ServerPlayer player, boolean expected, String when) {
		h.assertValueEqual(PendingCables.of(player).isPresent(), expected, "cable started " + when);
	}

	@GameTest
	public void twoClicksLayOneCable(GameTestHelper h) {
		devices(h);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(2);
		Clicks.click(h, player, PLAYER, stack, false);
		pending(h, player, true, "after one click");
		h.assertValueEqual(stack.getCount(), 2, "cables after one click");
		Clicks.click(h, player, TOP, stack, false);
		pending(h, player, false, "after two clicks");
		h.assertValueEqual(stack.getCount(), 1, "cables after two clicks");
		h.assertValueEqual(cablesOf(h, TOP), 1, "cables of the top");
		Clicks.click(h, player, TOP, stack, true);
		Clicks.click(h, player, SUB, stack, true);
		h.assertTrue(stack.isEmpty(), "sneaking lays a cable too");
		h.assertValueEqual(cablesOf(h, TOP), 2, "cables of the top");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void creativeUsesNoCable(GameTestHelper h) {
		devices(h);
		ServerPlayer player = Clicks.player(h);
		player.setGameMode(GameType.CREATIVE);
		ItemStack stack = cables(2);
		Clicks.click(h, player, PLAYER, stack, false);
		Clicks.click(h, player, TOP, stack, false);
		h.assertValueEqual(cablesOf(h, TOP), 1, "cables of the top");
		h.assertValueEqual(stack.getCount(), 2, "cables left");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void eitherHandHoldsTheCable(GameTestHelper h) {
		devices(h);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(2);
		player.setItemInHand(InteractionHand.OFF_HAND, stack);
		InteractionResult main = Clicks.click(h, player, PLAYER, ItemStack.EMPTY, false);
		h.assertFalse(main.consumesAction(), "the empty main hand leaves the click to the cable");
		for (BlockPos device : new BlockPos[] {PLAYER, TOP}) {
			Clicks.clickWith(h, player, device, InteractionHand.OFF_HAND);
		}
		h.assertValueEqual(cablesOf(h, TOP), 1, "cables of the top");
		h.assertValueEqual(stack.getCount(), 1, "cables left");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void theAimedSocketIsTaken(GameTestHelper h) {
		devices(h);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(2);
		clickSocket(h, player, PLAYER, 1, stack);
		clickSocket(h, player, TOP, 1, stack);
		h.assertValueEqual(at(h, PLAYER, 1).map(s -> s.other(socket(h, PLAYER, 1))), Optional.of(socket(h, TOP, 1)),
				"other end of the cable");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aTakenAimedSocketFallsBackToTheFreeOne(GameTestHelper h) {
		devices(h);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(1);
		clickSocket(h, player, SUB, 0, stack);
		clickSocket(h, player, TOP, 0, stack);
		h.assertValueEqual(at(h, TOP, 1).map(s -> s.other(socket(h, TOP, 1))), Optional.of(socket(h, SUB, 0)),
				"other end of the cable");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void refusalsSayWhyAndKeepTheStart(GameTestHelper h) {
		devices(h);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, TOP, 1, SUB, 0, Segment.NO_COLOR);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(2);
		BlockPos far = SUB.above(TOO_FAR);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, far);
		Clicks.click(h, player, SUB, stack, false);
		for (BlockPos refused : new BlockPos[] {far, TOP, SUB, PLAYER, OTHER_PLAYER}) {
			InteractionResult result = Clicks.click(h, player, refused, stack, false);
			h.assertTrue(result.consumesAction(), "the click stops there");
			pending(h, player, true, "after a refusal at " + refused);
		}
		h.assertValueEqual(stack.getCount(), 2, "cables left");
		h.assertValueEqual(cablesOf(h, SUB) + cablesOf(h, OTHER_PLAYER) + cablesOf(h, far), 1, "cables laid");
		h.setBlock(far, Blocks.AIR);
		h.setBlock(far.below(), Blocks.AIR);
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aFullDeviceStartsNothing(GameTestHelper h) {
		devices(h);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, TOP, 1, SUB, 0, Segment.NO_COLOR);
		ServerPlayer player = Clicks.player(h);
		Clicks.click(h, player, TOP, cables(1), false);
		pending(h, player, false, "on a full device");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void secondPlayerLosesTheSocketNotTheCable(GameTestHelper h) {
		devices(h);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		ServerPlayer first = Clicks.player(h);
		ServerPlayer second = Clicks.player(h);
		ItemStack of1 = cables(1);
		ItemStack of2 = cables(1);
		Clicks.click(h, first, TOP, of1, false);
		Clicks.click(h, second, TOP, of2, false);
		Clicks.click(h, first, SUB, of1, false);
		Clicks.click(h, second, OTHER_TOP, of2, false);
		h.assertTrue(of1.isEmpty(), "the first player laid a cable");
		h.assertValueEqual(of2.getCount(), 1, "cables of the second player");
		h.assertValueEqual(cablesOf(h, OTHER_TOP), 0, "cables of the other top");
		SharedQueueGameTest.leave(h, first);
		SharedQueueGameTest.leave(h, second);
		h.succeed();
	}

	@GameTest
	public void aTakenStartLetsTheCableGo(GameTestHelper h) {
		devices(h);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(1);
		Clicks.click(h, player, TOP, stack, false);
		CableNetworkGameTest.link(h, TOP, 1, SUB, 0, Segment.NO_COLOR);
		Clicks.click(h, player, OTHER_TOP, stack, false);
		pending(h, player, false, "after the start was taken");
		h.assertValueEqual(stack.getCount(), 1, "cables");
		h.assertValueEqual(cablesOf(h, OTHER_TOP), 0, "cables of the other top");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	/** Starts a cable, lets {@code event} happen, and expects the start to be gone without using a cable. */
	private static void cancelled(GameTestHelper h, String by, Consumer<ServerPlayer> event) {
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = red(2);
		Clicks.click(h, player, TOP, stack, false);
		PendingCables.tick(h.getLevel().getServer());
		pending(h, player, true, "before " + by);
		event.accept(player);
		PendingCables.tick(h.getLevel().getServer());
		pending(h, player, false, "after " + by);
		h.assertValueEqual(stack.getCount(), 2, "cables after " + by);
		SharedQueueGameTest.leave(h, player);
	}

	@GameTest
	public void cancelledBy(GameTestHelper h) {
		devices(h);
		cancelled(h, "a sneaking click in the air", player -> {
			player.setShiftKeyDown(true);
			player.gameMode.useItem(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
			player.setShiftKeyDown(false);
		});
		cancelled(h, "putting the cable away", player -> player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		cancelled(h, "a cable of another colour",
				player -> player.setItemInHand(InteractionHand.MAIN_HAND, cables(1)));
		cancelled(h, "walking away", player -> player.setPos(player.position().add(0, TOO_FAR, 0)));
		cancelled(h, "death", player -> player.setHealth(0));
		cancelled(h, "leaving", player -> SharedQueueGameTest.leave(h, player));
		cancelled(h, "the device breaking", player -> h.destroyBlock(TOP));
		h.succeed();
	}

	@GameTest
	public void aClickInTheAirKeepsTheStart(GameTestHelper h) {
		devices(h);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(1);
		Clicks.click(h, player, TOP, stack, false);
		player.gameMode.useItem(player, h.getLevel(), stack, InteractionHand.MAIN_HAND);
		pending(h, player, true, "after a click in the air");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void sneakingOnAPlainBlockKeepsTheStart(GameTestHelper h) {
		devices(h);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(1);
		Clicks.click(h, player, TOP, stack, false);
		InteractionResult result = Clicks.click(h, player, FLOOR, stack, true);
		h.assertTrue(result.consumesAction(), "the click stops at the block");
		PendingCables.tick(h.getLevel().getServer());
		pending(h, player, true, "after sneaking on a block");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	private static int carried(ServerPlayer player, int color) {
		return player.getInventory().getNonEquipmentItems().stream()
				.filter(stack -> stack.is(ModItems.AUDIO_CABLE) && AudioCableItem.color(stack) == color)
				.mapToInt(ItemStack::getCount).sum();
	}

	@GameTest
	public void emptyHandUnplugs(GameTestHelper h) {
		devices(h);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, RED);
		CableNetworkGameTest.link(h, TOP, 1, SUB, 0, Segment.NO_COLOR);
		ServerPlayer player = Clicks.player(h);
		clickSocket(h, player, PLAYER, 1, ItemStack.EMPTY);
		Clicks.click(h, player, TOP, ItemStack.EMPTY, false);
		h.assertValueEqual(cablesOf(h, TOP), 2, "cables after clicks beside the sockets");
		clickSocket(h, player, TOP, 1, new ItemStack(Items.STICK));
		h.assertValueEqual(cablesOf(h, TOP), 2, "cables after a click with a stick");
		clickSocket(h, player, PLAYER, 0, ItemStack.EMPTY);
		h.assertValueEqual(carried(player, RED), 1, "red cables carried");
		for (int slot = 0; slot < player.getInventory().getNonEquipmentItems().size(); slot++) {
			player.getInventory().setItem(slot, new ItemStack(Items.DIRT, FULL_STACK));
		}
		clickSocket(h, player, SUB, 0, ItemStack.EMPTY);
		h.assertValueEqual(carried(player, Segment.NO_COLOR), 1, "cables carried, in the hand left empty");
		h.assertValueEqual(cablesOf(h, TOP), 0, "cables left");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void creativeUnplugsWithoutFillingTheInventory(GameTestHelper h) {
		devices(h);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, RED);
		CableNetworkGameTest.link(h, TOP, 1, SUB, 0, RED);
		ServerPlayer player = Clicks.player(h);
		player.setGameMode(GameType.CREATIVE);
		clickSocket(h, player, SUB, 0, ItemStack.EMPTY);
		clickSocket(h, player, TOP, 0, ItemStack.EMPTY);
		h.assertValueEqual(cablesOf(h, TOP), 0, "cables left");
		h.assertValueEqual(carried(player, RED), 1, "red cables carried");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void dyedCableComesBackDyed(GameTestHelper h) {
		devices(h);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = red(1);
		Clicks.click(h, player, PLAYER, stack, false);
		Clicks.click(h, player, TOP, stack, false);
		h.assertValueEqual(at(h, TOP, 0).map(Segment::color), Optional.of(RED), "colour of the segment");
		clickSocket(h, player, TOP, 0, ItemStack.EMPTY);
		h.assertValueEqual(carried(player, RED), 1, "red cables carried");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	private static Clip clipOn(GameTestHelper h, BlockPos block) {
		BlockPos at = h.absolutePos(block);
		return new Clip(CableDevice.pos(at), ClipFace.UP, new Vec(at.getX() + 0.5, at.getY() + 1 + 1.0 / 16, at.getZ() + 0.5));
	}

	private static void layClips(GameTestHelper h, int color, int count) {
		List<Clip> clips = Collections.nCopies(count, clipOn(h, FLOOR));
		ConnectResult result = CableNetworkGameTest.network(h).connect(h.absolutePos(PLAYER), 0, h.absolutePos(TOP), 0,
				color, clips);
		h.assertValueEqual(result, ConnectResult.CONNECTED, "cable with clips");
	}

	@GameTest
	public void aClipIsFixedToAWallAndUsesOneCable(GameTestHelper h) {
		devices(h);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(3);
		Clicks.click(h, player, PLAYER, stack, false);
		Clicks.click(h, player, FLOOR, stack, false);
		h.assertValueEqual(stack.getCount(), 2, "cables after a clip");
		Clicks.click(h, player, TOP, stack, false);
		h.assertValueEqual(stack.getCount(), 1, "cables after laying");
		List<Clip> clips = at(h, TOP, 0).orElseThrow().clips();
		h.assertValueEqual(clips.size(), 1, "clips");
		h.assertValueEqual(clips.get(0).host(), CableDevice.pos(h.absolutePos(FLOOR)), "host of the clip");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void cancellingGivesBackTheClips(GameTestHelper h) {
		devices(h);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(3);
		Clicks.click(h, player, PLAYER, stack, false);
		h.setBlock(FLOOR.east(), Blocks.STONE);
		Clicks.click(h, player, FLOOR, stack, false);
		Clicks.click(h, player, FLOOR.east(), stack, false);
		h.assertValueEqual(stack.getCount(), 1, "cables after two clips");
		player.setShiftKeyDown(true);
		player.gameMode.useItem(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		player.setShiftKeyDown(false);
		pending(h, player, false, "after cancelling");
		h.assertValueEqual(carried(player, Segment.NO_COLOR), 3, "cables back");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aClipOnGlassPaneIsRefused(GameTestHelper h) {
		devices(h);
		h.setBlock(FLOOR.east(), Blocks.GLASS_PANE);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(3);
		Clicks.click(h, player, PLAYER, stack, false);
		Clicks.click(h, player, FLOOR.east(), stack, false);
		h.assertValueEqual(stack.getCount(), 3, "cables after a refused clip");
		h.assertValueEqual(PendingCables.of(player).orElseThrow().clips().size(), 0, "clips");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aClipTooFarFromTheLastPointIsRefused(GameTestHelper h) {
		devices(h);
		BlockPos far = SUB.above(TOO_FAR);
		h.setBlock(far, Blocks.STONE);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(3);
		Clicks.click(h, player, PLAYER, stack, false);
		Clicks.click(h, player, far, stack, false);
		h.assertValueEqual(stack.getCount(), 3, "cables after a refused clip");
		h.assertValueEqual(PendingCables.of(player).orElseThrow().clips().size(), 0, "clips");
		h.setBlock(far, Blocks.AIR);
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void unplugGivesBackOneItemPerClipAndOne(GameTestHelper h) {
		devices(h);
		layClips(h, RED, 2);
		ServerPlayer player = Clicks.player(h);
		clickSocket(h, player, PLAYER, 0, ItemStack.EMPTY);
		h.assertValueEqual(carried(player, RED), 3, "red cables carried");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void breakingADeviceLeavesItsClipsHanging(GameTestHelper h) {
		devices(h);
		layClips(h, RED, 2);
		h.getLevel().destroyBlock(h.absolutePos(TOP), false);
		h.runAfterDelay(3, () -> {
			h.assertValueEqual(CableNetworkGameTest.dropped(h, RED), 0, "red cables dropped");
			var hanging = CableNetworkGameTest.network(h).graph().loose(socket(h, PLAYER, 0));
			h.assertValueEqual(hanging.map(cable -> cable.clips().size()).orElse(0), 2, "clips left hanging");
			h.succeed();
		});
	}

	@GameTest
	public void aVanishedStartGivesBackTheClips(GameTestHelper h) {
		devices(h);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = cables(3);
		Clicks.click(h, player, PLAYER, stack, false);
		Clicks.click(h, player, FLOOR, stack, false);
		h.destroyBlock(PLAYER);
		PendingCables.tick(h.getLevel().getServer());
		pending(h, player, false, "after the start device broke");
		h.assertValueEqual(carried(player, Segment.NO_COLOR), 3, "cables back");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	/**
	 * On the client, a click on a block while a cable is started is the cable's: the other hand must not run too.
	 *
	 * @param h the test
	 */
	@GameTest
	public void aClientClipClickLeavesTheOtherHandAlone(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		Player player = h.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, cables(3));
		BlockPos at = h.absolutePos(FLOOR);
		UseOnContext click = new UseOnContext(player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false));
		try {
			h.assertValueEqual(ModItems.AUDIO_CABLE.useOn(click), InteractionResult.PASS, "with no cable started");
			LocalCableStart.set((clicking, color) -> clicking == player && color == Segment.NO_COLOR);
			h.assertValueEqual(ModItems.AUDIO_CABLE.useOn(click), InteractionResult.SUCCESS, "with a cable started");
		} finally {
			LocalCableStart.reset();
		}
		h.succeed();
	}
}
