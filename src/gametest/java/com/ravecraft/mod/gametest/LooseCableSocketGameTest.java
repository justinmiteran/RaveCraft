package com.ravecraft.mod.gametest;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.device.SocketSpots;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.speaker.HomeSpeakerWood;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.cable.PendingCables;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Clicks on a socket that holds a loose cable, and the refresh of both ends of a cable cut at its only clip. */
public class LooseCableSocketGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos TOP = new BlockPos(3, 2, 1);
	private static final BlockPos FLOOR = new BlockPos(5, 1, 4);
	private static final int RED = 0xB02E26;
	private static final int STACK = 5;

	private static SocketRef socket(GameTestHelper h, BlockPos device, int socket) {
		return new SocketRef(CableDevice.pos(h.absolutePos(device)), socket);
	}

	/** A clip on top of the floor block. */
	private static Clip floorClip(GameTestHelper h) {
		BlockPos at = h.absolutePos(FLOOR);
		return new Clip(CableDevice.pos(at), ClipFace.UP,
				new Vec(at.getX() + 0.5, at.getY() + 1 + Pixels.ONE, at.getZ() + 0.5));
	}

	/** A loose cable at socket 0 of the top, hanging from one clip on the floor. */
	private static Clip leaveAtTop(GameTestHelper h, int color) {
		Clip clip = floorClip(h);
		h.assertValueEqual(CableNetworkGameTest.network(h).leave(h.absolutePos(TOP), 0, color, List.of(clip)),
				ConnectResult.CONNECTED, "loose cable");
		return clip;
	}

	private static InteractionResult clickSocket(GameTestHelper h, ServerPlayer player, BlockPos device, int socket,
			ItemStack stack) {
		BlockPos pos = h.absolutePos(device);
		CableDevice entity = (CableDevice) h.getLevel().getBlockEntity(pos);
		Vec spot = SocketSpots.of(entity.device().orElseThrow(), CableDevice.pos(pos), socket);
		return Clicks.clickAt(h, player, pos, new Vec3(spot.x(), spot.y(), spot.z()), stack, false);
	}

	private static InteractionResult clickClip(GameTestHelper h, ServerPlayer player, Clip clip, ItemStack stack) {
		BlockPos at = CableDevice.blockPos(clip.host());
		return Clicks.clickAt(h, player, at, new Vec3(clip.spot().x(), at.getY() + 1, clip.spot().z()), stack, false);
	}

	private static int carried(ServerPlayer player, int color) {
		return player.getInventory().getNonEquipmentItems().stream()
				.filter(stack -> stack.is(ModItems.AUDIO_CABLE) && AudioCableItem.color(stack) == color)
				.mapToInt(ItemStack::getCount).sum();
	}

	private static int world(GameTestHelper h) {
		var graph = CableNetworkGameTest.network(h).graph();
		return graph.all().stream().mapToInt(Segment::units).sum()
				+ graph.loose().all().stream().mapToInt(LooseCable::units).sum();
	}

	@GameTest
	public void aSocketHoldingALooseCableIsNotAStart(GameTestHelper h) {
		CableGestureGameTest.devices(h);
		leaveAtTop(h, Segment.NO_COLOR);
		ServerPlayer player = Clicks.player(h);
		clickSocket(h, player, TOP, 0, CableGestureGameTest.cables(STACK));
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).map(PendingCables.Start::socket), Optional.of(1),
				"the lay starts at the free socket");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aPlugOnALooseCableFallsBackToTheFreeSocket(GameTestHelper h) {
		CableGestureGameTest.devices(h);
		leaveAtTop(h, Segment.NO_COLOR);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = CableGestureGameTest.cables(STACK);
		Clicks.click(h, player, PLAYER, stack, false);
		clickSocket(h, player, TOP, 0, stack);
		var graph = CableNetworkGameTest.network(h).graph();
		h.assertTrue(graph.at(socket(h, TOP, 1)).isPresent(), "the cable plugs into the free socket");
		h.assertTrue(graph.loose().at(socket(h, TOP, 0)).isPresent(), "the loose cable stays");
		h.assertFalse(PendingCables.of(h.getLevel().getServer()).held(player).isPresent(), "no lay is pending");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void unpluggingALooseCableGivesItBack(GameTestHelper h) {
		CableGestureGameTest.devices(h);
		leaveAtTop(h, RED);
		ServerPlayer player = Clicks.player(h);
		int before = world(h) + carried(player, RED);
		clickSocket(h, player, TOP, 0, ItemStack.EMPTY);
		h.assertTrue(CableNetworkGameTest.network(h).graph().loose().at(socket(h, TOP, 0)).isEmpty(), "loose cable gone");
		h.assertValueEqual(carried(player, RED), 2, "red cables carried: one clip and one piece");
		h.assertValueEqual(world(h) + carried(player, RED), before, "units");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void cuttingAtTheOnlyClipRefreshesBothEnds(GameTestHelper h) {
		CableGestureGameTest.devices(h);
		// An active speaker: a passive top on the player alone stays dark.
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), TOP);
		Clip clip = floorClip(h);
		h.assertValueEqual(CableNetworkGameTest.network(h).connect(h.absolutePos(PLAYER), 0, h.absolutePos(TOP), 0,
				Segment.NO_COLOR, List.of(clip)), ConnectResult.CONNECTED, "laid");
		h.getBlockEntity(PLAYER, SpeakerBlockEntity.class).togglePower();
		ServerPlayer player = Clicks.player(h);
		h.runAfterDelay(2, () -> {
			h.assertBlockProperty(TOP, LinkedSpeakerBlock.LIT, true);
			clickClip(h, player, clip, CableGestureGameTest.cables(STACK));
			h.assertTrue(PendingCables.of(h.getLevel().getServer()).held(player).isPresent(), "the cable is in hand");
		});
		h.runAfterDelay(4, () -> {
			h.assertBlockProperty(TOP, LinkedSpeakerBlock.LIT, false);
			SharedQueueGameTest.leave(h, player);
			h.succeed();
		});
	}
}
