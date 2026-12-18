package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.mix.MixSignal.Feed;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.speaker.OutputChannel;
import java.util.List;
import java.util.Random;
import java.util.function.IntSupplier;

/** Two tables, the ways through them and the streams that take them, for the tests of a mix. */
final class MixFeeds {
	static final DevicePos T1 = new DevicePos(0, 0, 0);
	static final DevicePos T2 = new DevicePos(9, 0, 0);

	private MixFeeds() {
	}

	static Hop master(DevicePos table, int voie) {
		return new Hop(table, voie, 0, false, HopOut.MASTER_L, table, 0, -1, List.of());
	}

	static Hop aux(DevicePos table, int voie) {
		return new Hop(table, voie, 0, false, HopOut.AUX, table, 0, 0, List.of());
	}

	/** A crossing to the left side of the table's own Matrix. */
	static Hop matrix(DevicePos table, int voie) {
		return new Hop(table, voie, 0, false, HopOut.MATRIX_L, table, 0, -1, List.of(table));
	}

	/** A block of {@code count} samples of some value, as a stream carries it. */
	static byte[] constant(float value, int count) {
		return pcm(() -> (int) (value * 32768), count);
	}

	/** Block {@code block} of the noise of a session: the same each time it is asked for. */
	static byte[] noise(int session, int block, int count) {
		Random random = new Random(session * 1_000L + block);
		return pcm(() -> random.nextInt(8_000) - 4_000, count);
	}

	private static byte[] pcm(IntSupplier samples, int count) {
		byte[] pcm = new byte[count * 2];
		for (int i = 0; i < count; i++) {
			int sample = samples.getAsInt();
			pcm[2 * i] = (byte) sample;
			pcm[2 * i + 1] = (byte) (sample >> 8);
		}
		return pcm;
	}

	static Feed feed(int session, Hop... hops) {
		return new Feed(session, new RoutedPath(OutputChannel.LEFT, List.of(hops)));
	}
}
