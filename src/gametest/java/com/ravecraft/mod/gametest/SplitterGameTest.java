package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.CableNetworkGameTest.core;
import static com.ravecraft.mod.gametest.CableNetworkGameTest.network;

import com.ravecraft.mod.block.SplitterBlock;
import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.speaker.HomeSpeakerWood;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.world.audio.SpeakerCommands;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import com.ravecraft.mod.world.cable.CableDevice;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The line splitter block: it copies the player's signal to four speakers, lights its LEDs, and leaves loose ends. */
public class SplitterGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos SPLITTER = new BlockPos(4, 2, 1);
	private static final List<BlockPos> SPEAKERS = List.of(new BlockPos(1, 2, 5), new BlockPos(3, 2, 5),
			new BlockPos(5, 2, 5), new BlockPos(7, 2, 5));
	private static final BlockPos HOST = new BlockPos(4, 4, 3);
	private static final int SETTLE = 2;

	/** A powered player's left output into the splitter, each splitter output on a bookshelf speaker. */
	private static UUID chain(GameTestHelper h) {
		UUID id = StreamOutputsGameTest.poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, AmpBlocks.LINE_SPLITTER, SPLITTER);
		CableNetworkGameTest.link(h, PLAYER, 0, SPLITTER, 0, Segment.NO_COLOR);
		for (int output = 0; output < SPEAKERS.size(); output++) {
			LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK),
					SPEAKERS.get(output));
			CableNetworkGameTest.link(h, SPLITTER, output + 1, SPEAKERS.get(output), 0, Segment.NO_COLOR);
		}
		return id;
	}

	private static void leds(GameTestHelper h, boolean input, boolean... outputs) {
		h.assertBlockProperty(SPLITTER, SplitterBlock.INPUT, input);
		for (int output = 0; output < outputs.length; output++) {
			h.assertBlockProperty(SPLITTER, SplitterBlock.OUTPUTS.get(output), outputs[output]);
		}
	}

	@GameTest(maxTicks = 40)
	public void splitterFeedsFourSpeakers(GameTestHelper h) {
		UUID id = chain(h);
		ServerPlayer owner = Clicks.player(h);
		h.runAfterDelay(SETTLE, () -> {
			leds(h, false, false, false, false, false);
			CarriedSpeakerGameTest.play(h, owner, id);
		});
		h.runAfterDelay(SETTLE * 2, () -> {
			h.assertValueEqual(Set.copyOf(StreamOutputsGameTest.outputs(h, StreamOutputsGameTest.session(h, id))),
					Set.copyOf(SPEAKERS.stream().map(h::absolutePos).toList()), "the four speakers sound");
			leds(h, true, true, true, true, true);
			network(h).unplug(h.absolutePos(SPEAKERS.get(2)), 0);
		});
		h.runAfterDelay(SETTLE * 3, () -> {
			leds(h, true, true, true, false, true);
			h.getLevel().destroyBlock(h.absolutePos(SPEAKERS.get(3)), false);
		});
		h.runAfterDelay(SETTLE * 4, () -> {
			leds(h, true, true, true, false, false);
			SpeakerCommands.command(owner, id, Command.CLEAR);
		});
		h.runAfterDelay(SETTLE * 5, () -> {
			leds(h, false, false, false, false, false);
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}

	@GameTest(maxTicks = 40)
	public void unpluggedInputDarkensTheLeds(GameTestHelper h) {
		UUID id = chain(h);
		ServerPlayer owner = Clicks.player(h);
		h.runAfterDelay(SETTLE, () -> CarriedSpeakerGameTest.play(h, owner, id));
		h.runAfterDelay(SETTLE * 2, () -> {
			leds(h, true, true, true, true, true);
			network(h).unplug(h.absolutePos(PLAYER), 0);
		});
		h.runAfterDelay(SETTLE * 3, () -> {
			leds(h, false, false, false, false, false);
			SharedQueueGameTest.finish(h, h.absolutePos(PLAYER), owner);
		});
	}

	@GameTest(maxTicks = 40)
	public void brokenSplitterLeavesLooseEnds(GameTestHelper h) {
		StreamOutputsGameTest.poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, AmpBlocks.LINE_SPLITTER, SPLITTER);
		h.getLevel().setBlock(h.absolutePos(HOST), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
		BlockPos at = h.absolutePos(HOST);
		Clip clip = new Clip(CableDevice.pos(at), ClipFace.UP, new Vec(at.getX() + 0.5, at.getY() + 1 + Pixels.ONE,
				at.getZ() + 0.5));
		ConnectResult result = network(h).connect(h.absolutePos(PLAYER), 0, h.absolutePos(SPLITTER), 0,
				CableNetworkGameTest.RED, List.of(clip));
		h.assertValueEqual(result, ConnectResult.CONNECTED, "cable held by a clip");
		h.getLevel().destroyBlock(h.absolutePos(SPLITTER), false);
		h.runAfterDelay(SETTLE, () -> {
			h.assertValueEqual(network(h).graph().loose().at(new SocketRef(core(h, PLAYER), 0)).map(c -> c.clips()),
					Optional.of(List.of(clip)), "loose end at the player");
			h.assertFalse(network(h).graph().devices().containsKey(core(h, SPLITTER)), "the splitter left the graph");
			h.succeed();
		});
	}
}
