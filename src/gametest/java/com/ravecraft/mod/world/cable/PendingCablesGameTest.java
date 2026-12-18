package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.CableLimits;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModItems;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * A cable started at a device whose chunk is no longer loaded. It sits in the package of {@link PendingCables} to
 * start a cable where no player could click: in a chunk far from every test.
 */
public class PendingCablesGameTest {
	private static final BlockPos FLOOR = new BlockPos(1, 1, 1);
	private static final BlockPos DEVICE = new BlockPos(3, 2, 1);
	/** How far away the start is: far from every loaded chunk. */
	private static final int FAR = 100_000;
	/** Limits that let a cable reach the far start, which the graph itself is given. */
	private static final CableLimits UNBOUNDED = new CableLimits(Double.POSITIVE_INFINITY, Integer.MAX_VALUE,
			Segment.MAX_CLIPS);
	private static final Device FAR_SPEAKER = Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH);

	/** A player standing on the floor, a stack of cables in hand. */
	private static ServerPlayer player(GameTestHelper h) {
		ServerPlayer player = h.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		Vec3 feet = Vec3.atBottomCenterOf(h.absolutePos(FLOOR.above()));
		player.setPos(feet.x, feet.y, feet.z);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.AUDIO_CABLE, 8));
		return player;
	}

	/** A start far away, in a chunk that is not loaded. */
	private static BlockPos farStart(GameTestHelper h) {
		BlockPos far = h.absolutePos(FLOOR).offset(FAR, 0, 0);
		h.assertFalse(CableChanges.loaded(h.getLevel(), far), "the far start should not be loaded");
		return far;
	}

	/** A clip on top of the floor block, under the player. */
	private static Clip clipOnFloor(GameTestHelper h) {
		BlockPos floor = h.absolutePos(FLOOR);
		return Clip.on(CableDevice.pos(floor), ClipFace.UP, new Vec(floor.getX() + 0.5, floor.getY() + 1,
				floor.getZ() + 0.5));
	}

	private static void leave(GameTestHelper h, ServerPlayer player) {
		PendingCables.of(h.getLevel().getServer()).cancel(player);
		h.getLevel().getServer().getPlayerList().remove(player);
	}

	@GameTest
	public void aStartWhoseChunkUnloadedIsKept(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		ServerPlayer player = player(h);
		PendingCables.of(h.getLevel().getServer()).start(player, farStart(h), 0, Segment.NO_COLOR);
		PendingCables.of(h.getLevel().getServer()).addClip(player, clipOnFloor(h), true);
		PendingCables.of(h.getLevel().getServer()).tick();
		h.assertTrue(PendingCables.of(h.getLevel().getServer()).held(player).isPresent(), "the cable should still be started");
		leave(h, player);
		h.succeed();
	}

	@GameTest
	public void anUnloadedStartIsStillTooFarWithoutClips(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		ServerPlayer player = player(h);
		PendingCables.of(h.getLevel().getServer()).start(player, farStart(h), 0, Segment.NO_COLOR);
		PendingCables.of(h.getLevel().getServer()).tick();
		h.assertFalse(PendingCables.of(h.getLevel().getServer()).held(player).isPresent(), "a start that far should be let go");
		leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aCableIsNotLaidFromAnUnloadedStart(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		h.setBlock(DEVICE.below(), Blocks.STONE);
		h.setBlock(DEVICE, ModBlocks.RUBBER_TOP);
		ServerPlayer player = player(h);
		PendingCables.of(h.getLevel().getServer()).start(player, farStart(h), 0, Segment.NO_COLOR);
		PendingCables.of(h.getLevel().getServer()).addClip(player, clipOnFloor(h), true);
		BlockPos device = h.absolutePos(DEVICE);
		InteractionResult result = CableGesture.click(player, player.getMainHandItem(), device,
				Vec3.atCenterOf(device));
		h.assertValueEqual(result, InteractionResult.CONSUME, "the click");
		h.assertTrue(PendingCables.of(h.getLevel().getServer()).held(player).isPresent(), "the cable should still be started");
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().size(), 1, "clips kept");
		h.assertTrue(CableNetwork.get(h.getLevel()).graph().segments(CableDevice.pos(device)).isEmpty(),
				"no cable laid");
		leave(h, player);
		h.succeed();
	}

	private static int carried(ServerPlayer player) {
		return player.getInventory().getNonEquipmentItems().stream()
				.filter(stack -> stack.is(ModItems.AUDIO_CABLE)).mapToInt(ItemStack::getCount).sum();
	}

	@GameTest
	public void stoppingGivesBackTheClipsOfAnUnloadedStart(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		ServerPlayer player = player(h);
		PendingCables.of(h.getLevel().getServer()).start(player, farStart(h), 0, Segment.NO_COLOR);
		PendingCables.of(h.getLevel().getServer()).addClip(player, clipOnFloor(h), true);
		int before = carried(player);
		PendingCables.of(h.getLevel().getServer()).stopping(List.of(player));
		h.assertFalse(PendingCables.of(h.getLevel().getServer()).held(player).isPresent(), "the lay is gone");
		h.assertValueEqual(carried(player), before + 1, "the clip is refunded");
		leave(h, player);
		h.succeed();
	}

	@GameTest
	public void stoppingLeavesALooseEndAtALoadedStart(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		h.setBlock(DEVICE.below(), Blocks.STONE);
		h.setBlock(DEVICE, ModBlocks.RUBBER_TOP);
		ServerPlayer player = player(h);
		BlockPos device = h.absolutePos(DEVICE);
		PendingCables.of(h.getLevel().getServer()).start(player, device, 0, Segment.NO_COLOR);
		PendingCables.of(h.getLevel().getServer()).addClip(player, clipOnFloor(h), true);
		PendingCables.of(h.getLevel().getServer()).stopping(List.of(player));
		h.assertFalse(PendingCables.of(h.getLevel().getServer()).held(player).isPresent(), "the lay is gone");
		h.assertTrue(CableNetwork.get(h.getLevel()).graph().loose().all().stream()
				.anyMatch(cable -> cable.socket().pos().equals(CableDevice.pos(device))), "a loose cable");
		leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aClipInAnUnloadedChunkIsKeptWithoutLoadingIt(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		ServerPlayer player = player(h);
		BlockPos far = farStart(h);
		PendingCables.of(h.getLevel().getServer()).start(player, h.absolutePos(FLOOR), 0, Segment.NO_COLOR);
		Clip farClip = Clip.on(CableDevice.pos(far), ClipFace.UP, new Vec(far.getX() + 0.5, far.getY() + 1, far.getZ() + 0.5));
		PendingCables.of(h.getLevel().getServer()).addClip(player, farClip, true);
		var kept = CableClipGesture.keepHeld(player, PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow());
		h.assertValueEqual(kept.size(), 1, "clips kept");
		h.assertFalse(CableChanges.loaded(h.getLevel(), far), "the chunk was not loaded for it");
		leave(h, player);
		h.succeed();
	}

	/** Two clips, on top of the floor and of the block east of it. */
	private static List<Clip> twoClips(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		h.setBlock(FLOOR.east(), Blocks.STONE);
		BlockPos east = h.absolutePos(FLOOR.east());
		return List.of(clipOnFloor(h), Clip.on(CableDevice.pos(east), ClipFace.UP,
				new Vec(east.getX() + 0.5, east.getY() + 1, east.getZ() + 0.5)));
	}

	private static CableGraph graph(GameTestHelper h) {
		return CableNetwork.get(h.getLevel()).graph();
	}

	/** Clicks a clip with the cable in hand, and checks that the click is refused and changes nothing. */
	private static void refusedTowards(GameTestHelper h, ServerPlayer player, Clip clip, BlockPos far) {
		int before = carried(player);
		BlockPos at = CableDevice.blockPos(clip.host());
		InteractionResult result = LooseCableGesture.grab(player, player.getMainHandItem(), at, Direction.UP,
				new Vec3(clip.spot().x(), at.getY() + 1, clip.spot().z()));
		h.assertValueEqual(result, InteractionResult.CONSUME, "the click");
		h.assertFalse(PendingCables.of(h.getLevel().getServer()).held(player).isPresent(), "no lay is pending");
		h.assertValueEqual(carried(player), before, "nothing given back");
		h.assertFalse(CableChanges.loaded(h.getLevel(), far), "the chunk was not loaded for it");
	}

	@GameTest
	public void aLooseCableOfAnUnloadedDeviceIsNeitherResumedNorRewound(GameTestHelper h) {
		List<Clip> clips = twoClips(h);
		ServerPlayer player = player(h);
		BlockPos far = farStart(h);
		SocketRef socket = new SocketRef(CableDevice.pos(far), 0);
		h.assertValueEqual(graph(h).loose().leave(new CableEnd(socket, FAR_SPEAKER), Segment.NO_COLOR, clips, UNBOUNDED),
				ConnectResult.CONNECTED, "loose cable");
		refusedTowards(h, player, clips.get(1), far);
		refusedTowards(h, player, clips.get(0), far);
		h.assertValueEqual(graph(h).loose().at(socket).map(LooseCable::clips), Optional.of(clips), "the loose cable stays");
		graph(h).loose().resume(socket);
		leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aLooseEndInAnUnloadedChunkIsNeitherAimedNorLoaded(GameTestHelper h) {
		h.setBlock(FLOOR, Blocks.STONE);
		ServerPlayer player = player(h);
		BlockPos far = farStart(h);
		SocketRef socket = new SocketRef(CableDevice.pos(far), 0);
		Clip farClip = Clip.on(CableDevice.pos(far), ClipFace.UP,
				new Vec(far.getX() + 0.5, far.getY() + 1, far.getZ() + 0.5));
		h.assertValueEqual(graph(h).loose().leave(new CableEnd(socket, FAR_SPEAKER), Segment.NO_COLOR, List.of(farClip),
				UNBOUNDED), ConnectResult.CONNECTED, "loose cable");
		InteractionResult result = LooseCableGesture.grab(player, player.getMainHandItem(), h.absolutePos(FLOOR),
				Direction.UP, new Vec3(farClip.spot().x(), far.getY() + 1, farClip.spot().z() + 0.3));
		h.assertValueEqual(result, InteractionResult.PASS, "the click");
		h.assertFalse(CableChanges.loaded(h.getLevel(), far), "the chunk was not loaded for it");
		graph(h).loose().resume(socket);
		leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aCableIsNotCutTowardsAnUnloadedDevice(GameTestHelper h) {
		List<Clip> clips = twoClips(h);
		h.setBlock(DEVICE.below(), Blocks.STONE);
		h.setBlock(DEVICE, ModBlocks.RUBBER_TOP);
		ServerPlayer player = player(h);
		BlockPos far = farStart(h);
		BlockPos device = h.absolutePos(DEVICE);
		SocketRef farSocket = new SocketRef(CableDevice.pos(far), 0);
		Device near = CableChanges.device(h.getLevel(), device).orElseThrow();
		h.assertValueEqual(graph(h).connect(new CableEnd(farSocket, FAR_SPEAKER),
				new CableEnd(new SocketRef(CableDevice.pos(device), 0), near), Segment.NO_COLOR, clips, UNBOUNDED),
				ConnectResult.CONNECTED, "cable");
		refusedTowards(h, player, clips.get(0), far);
		h.assertValueEqual(graph(h).at(farSocket).map(Segment::clips), Optional.of(clips), "the cable stays");
		graph(h).disconnect(farSocket);
		leave(h, player);
		h.succeed();
	}
}
