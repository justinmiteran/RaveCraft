package com.ravecraft.mod.gametest;

import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.sockets.Peer;
import com.ravecraft.mod.core.sockets.PeerKind;
import com.ravecraft.mod.core.sockets.SocketReport;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.world.cable.CableSockets;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

/** The sockets popup's report, read from a real level. */
public class SocketsGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos AMP = new BlockPos(4, 2, 1);

	@GameTest
	public void ampInputShowsThePlayer(GameTestHelper h) {
		StreamOutputsGameTest.poweredPlayer(h);
		LinkedSpeakerGameTest.place(h, AmpBlocks.COMPACT, AMP);
		CableNetworkGameTest.link(h, PLAYER, 0, AMP, 0, Segment.NO_COLOR);
		SocketReport report = CableSockets.report(h.getLevel(), h.absolutePos(AMP)).orElseThrow();
		h.assertValueEqual(4, report.lines().size(), "amp sockets");
		h.assertTrue(report.lines().get(0).peer() instanceof Peer.Linked linked && linked.kind() == PeerKind.PLAYER,
				"input A leads to the player");
		h.assertTrue(report.lines().get(1).peer() instanceof Peer.Free, "input B is free");
		h.succeed();
	}

	@GameTest
	public void aMixerBlockReportsItsWholeTable(GameTestHelper h) {
		BlockPos voies = new BlockPos(5, 2, 4);
		BlockPos master = new BlockPos(4, 2, 4);
		MixerBlockGameTest.mixer(h, voies);
		MixerBlockGameTest.mixer(h, master);
		StreamOutputsGameTest.poweredPlayer(h);
		CableNetworkGameTest.link(h, PLAYER, 0, voies, 0, Segment.NO_COLOR);
		List<SocketReport> reports = CableSockets.reports(h.getLevel(), h.absolutePos(master));
		h.assertValueEqual(2, reports.size(), "a report per block, whichever was asked for");
		h.assertTrue(reports.getFirst().lines().getFirst().peer() instanceof Peer.Linked linked
				&& linked.kind() == PeerKind.PLAYER, "voie 1, on the left block, leads to the player");
		h.assertTrue(reports.getLast().lines().stream().anyMatch(line -> line.socket() == MixerModel.ANALOG.plan().socket(Port.MASTER_OUT, 0, Side.LEFT)),
				"the Master outputs are on the last block");
		h.succeed();
	}

	@GameTest
	public void anAmpReportsItselfAlone(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, AmpBlocks.COMPACT, AMP);
		h.assertValueEqual(1, CableSockets.reports(h.getLevel(), h.absolutePos(AMP)).size(), "one block");
		h.succeed();
	}

	@GameTest
	public void aPlainBlockHasNoSockets(GameTestHelper h) {
		h.assertValueEqual(Optional.empty(), CableSockets.report(h.getLevel(), h.absolutePos(AMP)), "no report");
		h.succeed();
	}
}
