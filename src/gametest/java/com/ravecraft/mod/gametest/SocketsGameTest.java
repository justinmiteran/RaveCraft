package com.ravecraft.mod.gametest;

import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.sockets.Peer;
import com.ravecraft.mod.core.sockets.PeerKind;
import com.ravecraft.mod.core.sockets.SocketReport;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.world.cable.CableSockets;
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
	public void aPlainBlockHasNoSockets(GameTestHelper h) {
		h.assertValueEqual(Optional.empty(), CableSockets.report(h.getLevel(), h.absolutePos(AMP)), "no report");
		h.succeed();
	}
}
