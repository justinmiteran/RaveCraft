package com.ravecraft.mod.core.audio.stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.audio.Pcm16;
import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.opus.OpusEncoderN;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class StreamPlayoutTest {
	private static double rms(byte[] pcm) {
		short[] samples = Pcm16.toShorts(pcm, pcm.length);
		double sum = 0;
		for (short s : samples) {
			sum += (double) s * s;
		}
		return Math.sqrt(sum / samples.length);
	}

	@Test
	void playoutAlwaysReturnsFullBlock() {
		PcmBlock block = new StreamPlayout(0).nextBlock();
		assertEquals(1, block.channels());
		assertEquals(9_600, block.pcm().length);
		for (byte b : block.pcm()) {
			assertEquals(0, b);
		}
	}

	@Test
	void playsEncodedToneAfterPrebuffer() {
		StreamPlayout playout = new StreamPlayout(0);
		OpusEncoderN encoder = new OpusEncoderN(ChannelLayout.MONO);
		int frame = 0;
		for (int seq = 0; seq < 12; seq++) {
			List<byte[]> frames = new ArrayList<>();
			for (int i = 0; i < StreamFormat.FRAMES_PER_CHUNK; i++) {
				frames.add(encoder.encode(tone(frame)));
				frame++;
			}
			playout.offer(seq, 1, frames, 0);
		}
		playout.nextBlock(); // first block includes the codec warm-up
		for (int i = 0; i < 5; i++) {
			assertTrue(rms(playout.nextBlock().pcm()) > 3_000);
		}
	}

	@Test
	void idleDetection() {
		StreamPlayout playout = new StreamPlayout(1_000);
		assertFalse(playout.idleFor(5_000, 5_999));
		assertTrue(playout.idleFor(5_000, 6_000));
		playout.offer(0, 1, List.of(new byte[]{1}), 7_000);
		assertFalse(playout.idleFor(5_000, 11_999));
		assertTrue(playout.idleFor(5_000, 12_000));
	}

	@Test
	void finishPlaysTailThenDrains() {
		StreamPlayout playout = new StreamPlayout(0);
		OpusEncoderN encoder = new OpusEncoderN(ChannelLayout.MONO);
		List<byte[]> frames = new ArrayList<>();
		for (int i = 0; i < StreamFormat.FRAMES_PER_CHUNK; i++) {
			short[] pcm = new short[StreamFormat.FRAME_SAMPLES];
			for (int s = 0; s < pcm.length; s++) {
				pcm[s] = (short) Math.round(10_000 * Math.sin(2 * Math.PI * 1000 * (i * pcm.length + s) / StreamFormat.SAMPLE_RATE));
			}
			frames.add(encoder.encode(pcm));
		}
		playout.offer(0, 1, frames, 0);
		assertFalse(playout.isDrained());
		playout.finish();
		assertFalse(playout.isDrained());
		assertTrue(rms(playout.nextBlock().pcm()) > 1_000);
		for (int i = 0; i < StreamPlayout.TAIL_BLOCKS; i++) {
			assertFalse(playout.isDrained(), "engine still holds queued blocks");
			playout.nextBlock();
		}
		assertTrue(playout.isDrained());
	}

	@Test
	void statsCountBytesBufferAndLosses() {
		StreamPlayout playout = new StreamPlayout(0);
		assertEquals(new PlayoutStats(0, 0, 0, 0), playout.stats());
		playout.offer(0, 1, List.of(new byte[10], new byte[20]), 0);
		PlayoutStats stats = playout.stats();
		assertEquals(30, stats.receivedBytes());
		assertEquals(2 * StreamFormat.FRAME_MS, stats.bufferedMs());
		assertEquals(0, stats.lostFrames());
		assertEquals(0, stats.underruns());
	}

	private static final int STEREO_BLOCK_BYTES = StreamFormat.CHUNK_SAMPLES * 2 * Pcm16.SAMPLE_BYTES;

	/** {@code count} frames of a stereo tone (right channel half as loud) starting at frame {@code first}. */
	private static List<byte[]> stereoFrames(OpusEncoderN encoder, int first, int count) {
		List<byte[]> frames = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			short[] mono = tone(first + i);
			short[] pcm = new short[mono.length * 2];
			for (int s = 0; s < mono.length; s++) {
				pcm[s * 2] = mono[s];
				pcm[s * 2 + 1] = (short) (mono[s] / 2);
			}
			frames.add(encoder.encode(pcm));
		}
		return frames;
	}

	private static List<byte[]> monoFrames(OpusEncoderN encoder, int first, int count) {
		List<byte[]> frames = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			frames.add(encoder.encode(tone(first + i)));
		}
		return frames;
	}

	@Test
	void stereoChunkGivesStereoBlock() {
		StreamPlayout playout = new StreamPlayout(0);
		OpusEncoderN encoder = new OpusEncoderN(ChannelLayout.STEREO);
		for (int seq = 0; seq < 12; seq++) {
			playout.offer(seq, 2, stereoFrames(encoder, seq * 5, 5), 0);
		}
		playout.nextBlock();
		for (int i = 0; i < 4; i++) {
			PcmBlock block = playout.nextBlock();
			assertEquals(2, block.channels());
			assertEquals(STEREO_BLOCK_BYTES, block.pcm().length);
			assertTrue(rms(block.pcm()) > 3_000);
		}
	}

	@Test
	void silenceWhileBufferingKeepsTheLastChannelCount() {
		StreamPlayout playout = new StreamPlayout(0);
		assertEquals(1, playout.nextBlock().channels());
		playout.offer(0, 2, stereoFrames(new OpusEncoderN(ChannelLayout.STEREO), 0, 5), 0);
		PcmBlock block = playout.nextBlock();
		assertEquals(2, block.channels());
		assertEquals(STEREO_BLOCK_BYTES, block.pcm().length);
		assertEquals(0, rms(block.pcm()));
	}

	@Test
	void aBlockNeverMixesChannelCounts() {
		StreamPlayout playout = new StreamPlayout(0);
		OpusEncoderN mono = new OpusEncoderN(ChannelLayout.MONO);
		OpusEncoderN stereo = new OpusEncoderN(ChannelLayout.STEREO);
		for (int seq = 0; seq < 12; seq++) {
			playout.offer(seq, 1, monoFrames(mono, seq * 5, 5), 0);
		}
		for (int i = 0; i < 13; i++) {
			playout.nextBlock(); // plays everything, then runs dry
		}
		// After a stall playback resumes 50 frames before the newest one, in the middle of a chunk.
		for (int seq = 12; seq < 25; seq++) {
			playout.offer(seq, seq < 16 ? 1 : 2, seq < 16 ? monoFrames(mono, seq * 5, 5) : stereoFrames(stereo, seq * 5, 5), 0);
		}
		PcmBlock first = playout.nextBlock();
		assertEquals(1, first.channels());
		assertEquals(StreamFormat.CHUNK_SAMPLES * Pcm16.SAMPLE_BYTES, first.pcm().length);
		PcmBlock second = playout.nextBlock();
		assertEquals(1, second.channels());
		assertEquals(StreamFormat.CHUNK_SAMPLES * Pcm16.SAMPLE_BYTES, second.pcm().length);
		for (int i = StreamFormat.FRAME_SAMPLES * Pcm16.SAMPLE_BYTES; i < second.pcm().length; i++) {
			assertEquals(0, second.pcm()[i], "padded with silence");
		}
		PcmBlock third = playout.nextBlock();
		assertEquals(2, third.channels());
		assertEquals(STEREO_BLOCK_BYTES, third.pcm().length);
		assertTrue(rms(third.pcm()) > 1_000);
	}

	@Test
	void lostStereoFrameConcealsIntoFullStereoFrame() {
		StreamPlayout playout = new StreamPlayout(0);
		OpusEncoderN encoder = new OpusEncoderN(ChannelLayout.STEREO);
		for (int seq = 0; seq < 14; seq++) {
			if (seq != 5) {
				playout.offer(seq, 2, stereoFrames(encoder, seq * 5, 5), 0);
			}
		}
		for (int i = 0; i < 8; i++) {
			PcmBlock block = playout.nextBlock();
			assertEquals(2, block.channels());
			assertEquals(STEREO_BLOCK_BYTES, block.pcm().length);
		}
		assertEquals(5, playout.stats().lostFrames());
	}

	@Test
	void chunksWithUnsupportedChannelCountsAreDropped() {
		StreamPlayout playout = new StreamPlayout(1_000);
		playout.offer(0, 3, List.of(new byte[10]), 5_000);
		playout.offer(1, 0, List.of(new byte[10]), 5_000);
		assertEquals(0, playout.stats().receivedBytes());
		assertEquals(0, playout.stats().bufferedMs());
		assertTrue(playout.idleFor(5_000, 6_000));
		assertEquals(1, playout.nextBlock().channels());
	}

	/** Frame {@code frame} of a 1 kHz tone. */
	private static short[] tone(int frame) {
		short[] pcm = new short[StreamFormat.FRAME_SAMPLES];
		for (int s = 0; s < pcm.length; s++) {
			long n = (long) frame * StreamFormat.FRAME_SAMPLES + s;
			pcm[s] = (short) Math.round(10_000 * Math.sin(2 * Math.PI * 1000 * n / StreamFormat.SAMPLE_RATE));
		}
		return pcm;
	}
}
