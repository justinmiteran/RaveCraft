package com.ravecraft.mod.gametest;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.cable.network.NetworkSnapshot;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.NetworkNames;
import com.ravecraft.mod.world.cable.NetworkSelections;
import com.ravecraft.mod.world.cable.PendingCables;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The network tester: what a click selects, and how the selection follows the cables and the player. */
public class NetworkTesterGameTest {
	/** Along the tail that trails east of the floor clip: past the reach of the clip, within the wide aim. */
	private static final double TAIL_AIM = 0.35;
	private static final double CLIP_HEIGHT = Pixels.ONE;
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos TOP = new BlockPos(3, 2, 1);
	private static final BlockPos SUB = new BlockPos(5, 2, 1);
	private static final BlockPos OTHER_PLAYER = new BlockPos(1, 2, 4);
	private static final BlockPos OTHER_TOP = new BlockPos(3, 2, 4);
	private static final BlockPos AIR = new BlockPos(6, 3, 6);
	private static final BlockPos[] LOOSE_FLOOR = { new BlockPos(2, 1, 6), new BlockPos(3, 1, 6) };
	private static final int LATER = NetworkSelections.RESEND_TICKS + 1;

	private static ItemStack tester() {
		return new ItemStack(ModItems.NETWORK_TESTER);
	}

	private static DevicePos at(GameTestHelper h, BlockPos pos) {
		return CableDevice.pos(h.absolutePos(pos));
	}

	/** A cable from the media player to the top, through three clips on the floor blocks. */
	private static List<Clip> laid(GameTestHelper h) {
		CableGestureGameTest.devices(h);
		List<Clip> clips = LooseCableGameTest.threeClips(h);
		h.assertValueEqual(CableNetworkGameTest.network(h).connect(h.absolutePos(PLAYER), 0, h.absolutePos(TOP), 0,
				Segment.NO_COLOR, clips), ConnectResult.CONNECTED, "laid");
		return clips;
	}

	/** A loose cable at the top, through the first two clips on the floor blocks. */
	private static List<Clip> loose(GameTestHelper h) {
		CableGestureGameTest.devices(h);
		List<Clip> clips = LooseCableGameTest.threeClips(h).subList(0, 2);
		h.assertValueEqual(CableNetworkGameTest.network(h).leave(h.absolutePos(TOP), 0, Segment.NO_COLOR, clips),
				ConnectResult.CONNECTED, "loose cable");
		return clips;
	}

	private static void clickClip(GameTestHelper h, ServerPlayer player, Clip clip, boolean sneaking) {
		BlockPos block = CableDevice.blockPos(clip.host());
		Clicks.clickAt(h, player, block, new Vec3(clip.spot().x(), block.getY() + 1, clip.spot().z()), tester(),
				sneaking);
	}

	private static void clickTail(GameTestHelper h, ServerPlayer player, Clip end) {
		BlockPos block = CableDevice.blockPos(end.host());
		Clicks.clickAt(h, player, block, new Vec3(end.spot().x() + TAIL_AIM, block.getY() + 1, end.spot().z()),
				tester(), false);
	}

	private static Set<DevicePos> members(ServerPlayer player) {
		return NetworkSelections.of(player.level().getServer()).lastSent(player).map(NetworkSnapshot::members).orElse(Set.of());
	}

	private static void end(GameTestHelper h, ServerPlayer player) {
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void clickingADeviceSelectsItsSystem(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		laid(h);
		Clicks.click(h, player, TOP, tester(), false);
		h.assertValueEqual(NetworkSelections.of(h.getLevel().getServer()).anchor(player), Optional.of(at(h, TOP)), "anchor");
		h.assertValueEqual(members(player), Set.of(at(h, PLAYER), at(h, TOP)), "members");
		end(h, player);
	}

	@GameTest
	public void clickingAClipSelectsTheCableSystem(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		Clip clip = laid(h).get(1);
		BlockPos block = CableDevice.blockPos(clip.host());
		DevicePos owner = CableNetworkGameTest.network(h).aimedClips()
				.at(block, Direction.UP, new Vec3(clip.spot().x(), block.getY() + 1, clip.spot().z()))
				.orElseThrow().owner().pos();
		clickClip(h, player, clip, false);
		h.assertValueEqual(NetworkSelections.of(h.getLevel().getServer()).anchor(player), Optional.of(owner), "anchor");
		h.assertValueEqual(members(player), Set.of(at(h, PLAYER), at(h, TOP)), "members");
		end(h, player);
	}

	@GameTest
	public void clickingNearALooseEndSelectsItsDevice(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		List<Clip> clips = loose(h);
		clickTail(h, player, clips.get(1));
		h.assertValueEqual(NetworkSelections.of(h.getLevel().getServer()).anchor(player), Optional.of(at(h, TOP)), "anchor");
		end(h, player);
	}

	@GameTest
	public void aLoneDeviceSelectsNothing(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		Clicks.click(h, player, TOP, tester(), false);
		h.assertTrue(NetworkSelections.of(h.getLevel().getServer()).anchor(player).isEmpty(), "no anchor");
		end(h, player);
	}

	@GameTest
	public void clickingTheAirClears(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		laid(h);
		Clicks.click(h, player, TOP, tester(), false);
		h.assertTrue(NetworkSelections.of(h.getLevel().getServer()).anchor(player).isPresent(), "selected");
		player.gameMode.useItem(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		h.assertTrue(NetworkSelections.of(h.getLevel().getServer()).anchor(player).isEmpty(), "no anchor");
		end(h, player);
	}

	@GameTest(maxTicks = 40)
	public void cuttingTheOnlyCableClears(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		Clicks.click(h, player, PLAYER, tester(), false);
		CableNetworkGameTest.network(h).unplug(h.absolutePos(TOP), 0);
		h.runAfterDelay(LATER, () -> {
			h.assertTrue(NetworkSelections.of(h.getLevel().getServer()).lastSent(player).isEmpty(), "nothing sent");
			h.assertTrue(NetworkSelections.of(h.getLevel().getServer()).anchor(player).isEmpty(), "no anchor");
			end(h, player);
		});
	}

	@GameTest(maxTicks = 40)
	public void cuttingTheCableShrinksTheView(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, TOP, 1, SUB, 0, Segment.NO_COLOR);
		Clicks.click(h, player, PLAYER, tester(), false);
		h.assertValueEqual(members(player), Set.of(at(h, PLAYER), at(h, TOP), at(h, SUB)), "members");
		CableNetworkGameTest.network(h).unplug(h.absolutePos(SUB), 0);
		h.runAfterDelay(2, () -> h.assertValueEqual(members(player).size(), 3, "not resent yet"));
		h.runAfterDelay(LATER, () -> {
			h.assertValueEqual(members(player), Set.of(at(h, PLAYER), at(h, TOP)), "members");
			end(h, player);
		});
	}

	@GameTest(maxTicks = 40)
	public void cuttingOffTheAnchorClears(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, TOP, 1, SUB, 0, Segment.NO_COLOR);
		Clicks.click(h, player, SUB, tester(), false);
		h.assertValueEqual(NetworkSelections.of(h.getLevel().getServer()).anchor(player), Optional.of(at(h, SUB)), "anchor");
		CableNetworkGameTest.network(h).unplug(h.absolutePos(SUB), 0);
		h.runAfterDelay(LATER, () -> {
			h.assertTrue(NetworkSelections.of(h.getLevel().getServer()).anchor(player).isEmpty(), "no anchor");
			end(h, player);
		});
	}

	@GameTest(maxTicks = 40)
	public void breakingTheAnchorMovesIt(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, PLAYER, 1, SUB, 0, Segment.NO_COLOR);
		Clicks.click(h, player, TOP, tester(), false);
		h.getLevel().destroyBlock(h.absolutePos(TOP), false);
		h.runAfterDelay(LATER, () -> {
			h.assertValueEqual(NetworkSelections.of(h.getLevel().getServer()).anchor(player), Optional.of(at(h, PLAYER)), "anchor");
			h.assertValueEqual(members(player), Set.of(at(h, PLAYER), at(h, SUB)), "members");
			end(h, player);
		});
	}

	@GameTest(maxTicks = 40)
	public void breakingTheAnchorOfALastCableClears(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		Clicks.click(h, player, TOP, tester(), false);
		h.getLevel().destroyBlock(h.absolutePos(TOP), false);
		h.runAfterDelay(LATER, () -> {
			h.assertTrue(NetworkSelections.of(h.getLevel().getServer()).anchor(player).isEmpty(), "no anchor");
			end(h, player);
		});
	}

	@GameTest
	public void puttingTheTesterAwayClears(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		laid(h);
		Clicks.click(h, player, TOP, tester(), false);
		h.assertTrue(NetworkSelections.of(h.getLevel().getServer()).anchor(player).isPresent(), "selected");
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		h.runAfterDelay(1, () -> {
			h.assertTrue(NetworkSelections.of(h.getLevel().getServer()).anchor(player).isEmpty(), "no anchor");
			end(h, player);
		});
	}

	@GameTest
	public void dyingClears(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		laid(h);
		Clicks.click(h, player, TOP, tester(), false);
		h.assertTrue(NetworkSelections.of(h.getLevel().getServer()).anchor(player).isPresent(), "selected");
		// A mock player is invulnerable until its client says it loaded.
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		player.kill(h.getLevel());
		h.assertFalse(player.isAlive(), "dead");
		h.runAfterDelay(1, () -> {
			h.assertTrue(NetworkSelections.of(h.getLevel().getServer()).anchor(player).isEmpty(), "no anchor");
			end(h, player);
		});
	}

	@GameTest
	public void unloadedDevicesAreNamedFromTheirKind(GameTestHelper h) {
		DevicePos air = at(h, AIR);
		h.assertValueEqual(NetworkNames.key(h.getLevel(), air,
				Device.speaker(SpeakerKind.MOLDED_SUB, Facing4.NORTH)), "block.ravecraft.molded_sub",
				"a sub");
		h.assertValueEqual(NetworkNames.key(h.getLevel(), air, Device.player(Facing4.NORTH, false)),
				"block.ravecraft.media_player", "a player");
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, TOP);
		h.assertValueEqual(NetworkNames.key(h.getLevel(), at(h, TOP),
				Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH)),
				ModBlocks.RUBBER_TOP.getDescriptionId(), "a loaded top");
		h.succeed();
	}

	@GameTest
	public void onlyATiltedSpeakerTellsItsAngle(GameTestHelper h) {
		BlockPos bumper = LineArrayGameTest.BUMPER;
		LineArrayGameTest.column(h, bumper, ColumnRules.MAX_BLOCKS, Direction.NORTH);
		h.assertValueEqual(aim(h, bumper.below(ColumnRules.MAX_BLOCKS)),
				Optional.of(Component.translatable("hud.ravecraft.network.aim", 16)), "place 8");
		h.assertValueEqual(aim(h, bumper.below()), Optional.empty(), "place 1 is level");
		LineArrayGameTest.clear(h, bumper);
		LinkedSpeakerGameTest.place(h, ModBlocks.MOLDED_TOP, TOP);
		h.assertValueEqual(aim(h, TOP), Optional.empty(), "a molded top");
		h.succeed();
	}

	private static Optional<Component> aim(GameTestHelper h, BlockPos pos) {
		return NetworkNames.aim(h.getLevel(), h.absolutePos(pos));
	}

	/** A loose cable at the sub, through two clips on floor blocks of its own. */
	private static List<Clip> looseAtSub(GameTestHelper h) {
		List<Clip> clips = new ArrayList<>();
		for (BlockPos block : LOOSE_FLOOR) {
			h.setBlock(block, Blocks.STONE);
			BlockPos abs = h.absolutePos(block);
			clips.add(new Clip(CableDevice.pos(abs), ClipFace.UP,
					new Vec(abs.getX() + 0.5, abs.getY() + 1 + CLIP_HEIGHT, abs.getZ() + 0.5)));
		}
		h.assertValueEqual(CableNetworkGameTest.network(h).leave(h.absolutePos(SUB), 0, Segment.NO_COLOR, clips),
				ConnectResult.CONNECTED, "loose cable");
		return clips;
	}

	@GameTest(maxTicks = 40)
	public void repeatedClicksAreThrottled(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		CableGestureGameTest.devices(h);
		CableNetworkGameTest.link(h, PLAYER, 0, TOP, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, OTHER_PLAYER, 0, OTHER_TOP, 0, Segment.NO_COLOR);
		Clicks.click(h, player, PLAYER, tester(), false);
		h.assertValueEqual(members(player), Set.of(at(h, PLAYER), at(h, TOP)), "the first click sends at once");
		h.runAfterDelay(1, () -> {
			Clicks.click(h, player, OTHER_PLAYER, tester(), false);
			h.assertValueEqual(NetworkSelections.of(h.getLevel().getServer()).anchor(player), Optional.of(at(h, OTHER_PLAYER)), "selects at once");
			h.assertValueEqual(members(player), Set.of(at(h, PLAYER), at(h, TOP)), "the second send waits");
		});
		h.runAfterDelay(LATER, () -> {
			h.assertValueEqual(members(player), Set.of(at(h, OTHER_PLAYER), at(h, OTHER_TOP)), "sent once the window opens");
			end(h, player);
		});
	}

	@GameTest
	public void theTesterChangesNoCable(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		List<Clip> laid = laid(h);
		List<Clip> loose = looseAtSub(h);
		int before = LooseCableGameTest.world(h) + LooseCableGameTest.carried(player);
		for (Clip clip : laid) {
			clickClip(h, player, clip, false);
			clickClip(h, player, clip, true);
		}
		for (Clip clip : loose) {
			clickClip(h, player, clip, false);
			clickClip(h, player, clip, true);
		}
		clickTail(h, player, loose.get(1));
		h.assertValueEqual(LooseCableGameTest.world(h) + LooseCableGameTest.carried(player), before, "units");
		h.assertValueEqual(CableNetworkGameTest.network(h).graph().segments(at(h, TOP)).size(), 1, "the laid cable");
		h.assertTrue(CableNetworkGameTest.network(h).graph().loose().at(
				new SocketRef(at(h, SUB), 0)).isPresent(), "the loose cable");
		h.assertFalse(PendingCables.of(h.getLevel().getServer()).held(player).isPresent(), "no lay is pending");
		h.assertValueEqual(NetworkSelections.of(h.getLevel().getServer()).anchor(player), Optional.of(at(h, SUB)), "the last click selects");
		end(h, player);
	}
}
