package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.LooseCableGameTest.FLOOR;
import static com.ravecraft.mod.gametest.LooseCableGameTest.HAND_SLOT;
import static com.ravecraft.mod.gametest.LooseCableGameTest.RED;
import static com.ravecraft.mod.gametest.LooseCableGameTest.TOP;
import static com.ravecraft.mod.gametest.LooseCableGameTest.carried;
import static com.ravecraft.mod.gametest.LooseCableGameTest.clickClip;
import static com.ravecraft.mod.gametest.LooseCableGameTest.everything;
import static com.ravecraft.mod.gametest.LooseCableGameTest.hand;
import static com.ravecraft.mod.gametest.LooseCableGameTest.loose;
import static com.ravecraft.mod.gametest.LooseCableGameTest.looseAt;
import static com.ravecraft.mod.gametest.LooseCableGameTest.sneakInTheAir;
import static com.ravecraft.mod.gametest.LooseCableGameTest.startWithClips;
import static com.ravecraft.mod.gametest.LooseCableGameTest.threeClips;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.Lay;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.world.cable.PendingCables;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.Vec3;

/** Resuming, cutting, rejoining and rewinding a loose cable. */
public class LooseCableResumeGameTest {
	/** Along the tail that trails east of the floor clip: past the reach of the clip, within the wide aim. */
	private static final double TAIL_AIM = 0.35;

	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);

	private static ConnectResult laid(GameTestHelper h, List<Clip> clips) {
		return CableNetworkGameTest.network(h).connect(h.absolutePos(PLAYER), 0, h.absolutePos(TOP), 0,
				Segment.NO_COLOR, clips);
	}

	@GameTest
	public void clickingALooseEndResumesTheLay(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = startWithClips(h, player, 2);
		sneakInTheAir(h, player);
		int before = everything(h, player);
		Clip end = loose(h).orElseThrow().end();
		clickClip(h, player, end, stack);
		var start = PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow();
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
		var start = PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow();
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
		h.assertFalse(PendingCables.of(h.getLevel().getServer()).held(player).isPresent(), "no lay is pending");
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
		h.assertFalse(PendingCables.of(h.getLevel().getServer()).held(player).isPresent(), "no lay is pending");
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
		var start = PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow();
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
		PendingCables.of(h.getLevel().getServer()).startFrom(player, top, new Lay(new SocketRef(CableDevice.pos(top), 0), RED, List.of()));
		ItemStack red = CableGestureGameTest.cables(1);
		red.set(DataComponents.DYED_COLOR, new DyedItemColor(RED));
		player.getInventory().setItem(HAND_SLOT, red);
		int before = everything(h, player);
		clickClip(h, player, clips.get(0), red);
		h.assertTrue(looseAt(h, PLAYER).isPresent(), "the loose cable stays");
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().paid(), 1, "the lay is unchanged");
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
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().size(), 2, "clips of the lay");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void anOwnedLayStillNeedsASpareCable(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		List<Clip> clips = threeClips(h);
		BlockPos top = h.absolutePos(TOP);
		PendingCables.of(h.getLevel().getServer()).startFrom(player, top,
				new Lay(new SocketRef(CableDevice.pos(top), 0), Segment.NO_COLOR, List.of()));
		ItemStack stack = hand(player, 1);
		clickClip(h, player, clips.get(1), stack);
		h.assertTrue(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().clips().isEmpty(), "no clip is fixed");
		h.assertValueEqual(PendingCables.of(h.getLevel().getServer()).held(player).orElseThrow().paid(), 1, "units held");
		h.assertValueEqual(stack.getCount(), 1, "the cable in hand");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}
}
