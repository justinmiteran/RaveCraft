package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.CableNetworkGameTest.link;

import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.device.SocketSpots;
import com.ravecraft.mod.core.cable.signal.Flow;
import com.ravecraft.mod.core.cable.signal.Mute;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.cable.CableDevice;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The cables of a line array column: plugged from behind, loose after a fall, and fed by a festival amplifier. */
public class LineArrayCableGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos PROCESSOR = new BlockPos(3, 2, 1);
	private static final BlockPos AMP = new BlockPos(5, 2, 1);
	private static final BlockPos TOP = new BlockPos(6, 2, 6);
	/** A bumper whose fifth speaker is two blocks above the floor. */
	private static final BlockPos BUMPER = new BlockPos(3, 7, 4);
	private static final BlockPos STONE = new BlockPos(5, 3, 4);
	static final int FIRST_AMP_OUTPUT = 4;
	private static final int FIRST_PROCESSOR_OUTPUT = 2;
	private static final double SPEAKER_WATTS = 2000;
	private static final double BEHIND = 2;
	private static final int SETTLE = 2;

	private static BlockPos place(int place) {
		return BUMPER.below(place);
	}

	private static Vec3 socket(GameTestHelper h, BlockPos pos, int socket) {
		Device device = ((CableDevice) h.getLevel().getBlockEntity(h.absolutePos(pos))).device().orElseThrow();
		Vec spot = SocketSpots.of(device, CableDevice.pos(h.absolutePos(pos)), socket);
		return new Vec3(spot.x(), spot.y(), spot.z());
	}

	/** Clicks right on a socket with a cable. */
	private static void plug(GameTestHelper h, ServerPlayer player, BlockPos pos, int socket, ItemStack cables) {
		Clicks.clickAt(h, player, h.absolutePos(pos), socket(h, pos, socket), cables, false);
	}

	/** Whether the powered player at (1, 2, 1) feeds the speaker. */
	static boolean fed(GameTestHelper h, BlockPos speaker) {
		Flow flow = new Signals(CableNetworkGameTest.network(h).graph()).flow(CableNetworkGameTest.core(h, PLAYER));
		return flow.speakers().contains(CableNetworkGameTest.core(h, speaker))
				&& flow.mute(CableNetworkGameTest.core(h, speaker)) == Mute.NONE;
	}

	/**
	 * The cable from 3 to 4 has a clip, so it stays hanging from 3; the one from 4 to 5 has none, so it drops.
	 *
	 * @param h the test
	 */
	@GameTest(maxTicks = 40)
	public void middleBreakLoosensCables(GameTestHelper h) {
		StreamOutputsGameTest.poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, AmpBlocks.FESTIVAL, AMP);
		h.setBlock(STONE, Blocks.STONE);
		LineArrayGameTest.column(h, BUMPER, 5, Direction.NORTH);
		link(h, PLAYER, 0, AMP, 0, Segment.NO_COLOR);
		link(h, AMP, FIRST_AMP_OUTPUT, place(3), 0, Segment.NO_COLOR);
		ServerPlayer player = Clicks.player(h);
		ItemStack cables = CableGestureGameTest.cables(3);
		plug(h, player, place(3), 1, cables);
		Clicks.click(h, player, STONE, cables, false);
		plug(h, player, place(4), 0, cables);
		plug(h, player, place(4), 1, cables);
		plug(h, player, place(5), 0, cables);
		h.assertTrue(cables.isEmpty(), "two cables and a clip laid");
		h.assertTrue(fed(h, place(3)) && fed(h, place(4)) && fed(h, place(5)), "three speakers fed");
		h.getLevel().destroyBlock(h.absolutePos(place(4)), true);
		h.runAfterDelay(SETTLE, () -> {
			var graph = CableNetworkGameTest.network(h).graph();
			h.assertTrue(fed(h, place(3)), "place 3 still fed");
			for (int gone : new int[] {4, 5}) {
				h.assertBlockPresent(Blocks.AIR, place(gone));
				for (int socket = 0; socket < 2; socket++) {
					SocketRef ref = new SocketRef(CableNetworkGameTest.core(h, place(gone)), socket);
					h.assertTrue(graph.at(ref).isEmpty() && graph.loose().at(ref).isEmpty(), "no cable at " + gone);
				}
			}
			int loose = graph.loose().at(new SocketRef(CableNetworkGameTest.core(h, place(3)), 1))
					.map(LooseCable::units).orElse(0);
			h.assertTrue(loose > 0, "a loose end hangs from place 3");
			h.assertValueEqual(loose + CableNetworkGameTest.dropped(h, Segment.NO_COLOR), 3, "cables loose or dropped");
			SharedQueueGameTest.leave(h, player);
			h.succeed();
		});
	}

	/**
	 * On each facing: the click goes through the packet, whose hit point the server checks against the block.
	 *
	 * @param h the test
	 */
	@GameTest
	public void lowestSocketClicksFromBehind(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		joined(player);
		LinkedSpeakerGameTest.place(h, ModBlocks.MOLDED_TOP, TOP);
		BlockPos last = LineArrayGameTest.BUMPER.below(ColumnRules.MAX_BLOCKS);
		SocketRef right = new SocketRef(CableNetworkGameTest.core(h, last), 1);
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			LineArrayGameTest.column(h, LineArrayGameTest.BUMPER, ColumnRules.MAX_BLOCKS, facing);
			var graph = CableNetworkGameTest.network(h).graph();
			ItemStack cable = CableGestureGameTest.cables(1);
			plug(h, player, TOP, 0, cable);
			clickFromBehind(h, player, last, facing, cable);
			h.assertTrue(graph.at(right).isPresent(), "plugged into the aimed socket, facing " + facing);
			clickFromBehind(h, player, last, facing, ItemStack.EMPTY);
			h.assertTrue(graph.at(right).isEmpty(), "unplugged by hand, facing " + facing);
		}
		SharedQueueGameTest.leave(h, player);
		LineArrayGameTest.clear(h, LineArrayGameTest.BUMPER);
		h.succeed();
	}

	/** Answers the join as a client does: until then the server ignores the clicks. */
	private static void joined(ServerPlayer player) {
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		// The join is the first teleport, this one the second: accepting it where the player stands moves nothing.
		player.connection.resetPosition();
		player.connection.teleport(player.getX(), player.getY(), player.getZ(), 0, 0);
		player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(2, player.getX(),
				player.getY(), player.getZ(), 0, 0));
	}

	/** Looks straight at socket 1 of {@code pos} from two blocks behind it, and clicks what is under the crosshair. */
	private static void clickFromBehind(GameTestHelper h, ServerPlayer player, BlockPos pos, Direction facing,
			ItemStack stack) {
		Vec3 socket = socket(h, pos, 1);
		Vec3 forward = facing.getUnitVec3();
		Vec3 eye = socket.subtract(forward.scale(BEHIND));
		player.setPos(eye.subtract(0, player.getEyeHeight(), 0));
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockHitResult hit = h.getLevel().clip(new ClipContext(eye, eye.add(forward.scale(player.blockInteractionRange())),
				ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		h.assertValueEqual(hit.getBlockPos(), h.absolutePos(pos), "block under the crosshair");
		ByteBuf wire = Unpooled.buffer();
		BlockHitResult.STREAM_CODEC.encode(wire, hit);
		player.connection.handleUseItemOn(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND,
				BlockHitResult.STREAM_CODEC.decode(wire), 0));
	}

	@GameTest(maxTicks = 40)
	public void playerToColumn(GameTestHelper h) {
		UUID id = StreamOutputsGameTest.poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, AmpBlocks.SYSTEM_PROCESSOR, PROCESSOR);
		LinkedSpeakerGameTest.place(h, AmpBlocks.FESTIVAL, AMP);
		LineArrayGameTest.column(h, BUMPER, 4, Direction.NORTH);
		link(h, PLAYER, 0, PROCESSOR, 0, Segment.NO_COLOR);
		link(h, PLAYER, 1, PROCESSOR, 1, Segment.NO_COLOR);
		for (int channel = 0; channel < 4; channel++) {
			link(h, PROCESSOR, FIRST_PROCESSOR_OUTPUT + channel, AMP, channel, Segment.NO_COLOR);
			link(h, AMP, FIRST_AMP_OUTPUT + channel, place(channel + 1), 0, Segment.NO_COLOR);
		}
		ServerPlayer owner = Clicks.player(h);
		CarriedSpeakerGameTest.play(h, owner, id);
		h.runAfterDelay(SETTLE, () -> {
			List<BlockPos> outputs = StreamOutputsGameTest.outputs(h, StreamOutputsGameTest.session(h, id));
			for (int channel = 0; channel < 4; channel++) {
				h.assertTrue(outputs.contains(h.absolutePos(place(channel + 1))), "place " + (channel + 1) + " sounds");
				double demand = h.getBlockEntity(AMP, AmplifierBlockEntity.class).load(channel).demandWatts();
				h.assertTrue(Math.abs(demand - SPEAKER_WATTS) < 1, "output " + channel + " asked for " + demand + " W");
			}
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}
}
