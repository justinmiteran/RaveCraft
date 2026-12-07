package com.ravecraft.mod.core.audio.stream;

import com.ravecraft.mod.core.audio.Pcm16;
import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.opus.OpusDecoderN;
import com.ravecraft.mod.core.audio.stream.JitterBuffer.Audio;
import com.ravecraft.mod.core.audio.stream.JitterBuffer.Slot;
import com.ravecraft.mod.core.audio.stream.JitterBuffer.Waiting;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

/**
 * The receiving end of one stream: chunks go in from the network, 100 ms PCM blocks come out for the sound engine.
 * A block is never empty (silence while buffering), so the engine never runs dry and ends the sound. Thread-safe.
 */
public final class StreamPlayout {
	/** Blocks the sound engine may still hold queued when the buffer runs empty. */
	public static final int TAIL_BLOCKS = 4;
	/** Channels a chunk may carry. */
	private static final int MAX_CHANNELS = 2;
	/** Chunks whose channel count is remembered at most. */
	private static final int MAX_MARKS = 128;
	private final JitterBuffer buffer = new JitterBuffer(StreamFormat.JITTER_TARGET_FRAMES, StreamFormat.MAX_AHEAD_FRAMES);
	/** The channel count of the chunks starting at each frame, until their frames are played. */
	private final TreeMap<Long, Integer> chunkChannels = new TreeMap<>();
	private OpusDecoderN decoder = new OpusDecoderN(1);
	/** The channel count of the last chunk accepted, 1 before any. */
	private int channels = 1;
	/** A frame decoded for a block it did not fit in, because its channel count differs: it starts the next one. */
	private @Nullable Decoded pending;
	private long lastOfferMillis;
	private long receivedBytes;
	private boolean finished;
	/** Blocks served since a finished stream ran out of frames. */
	private int blocksAfterEmpty;

	/**
	 * Creates an empty playout.
	 *
	 * @param nowMillis the current time, from which idleness is measured
	 */
	public StreamPlayout(long nowMillis) {
		this.lastOfferMillis = nowMillis;
	}

	/**
	 * Adds chunk {@code seq}; its frames are numbered from {@code seq * FRAMES_PER_CHUNK}. A chunk that is not mono
	 * or stereo is ignored.
	 *
	 * @param seq the chunk's sequence number
	 * @param chunkChannels the channels of the chunk's frames, 1 or 2
	 * @param frames the chunk's encoded frames
	 * @param nowMillis the current time, in milliseconds
	 */
	public synchronized void offer(int seq, int chunkChannels, List<byte[]> frames, long nowMillis) {
		if (chunkChannels < 1 || chunkChannels > MAX_CHANNELS) {
			return;
		}
		long first = (long) seq * StreamFormat.FRAMES_PER_CHUNK;
		this.chunkChannels.put(first, chunkChannels);
		if (this.chunkChannels.size() > MAX_MARKS) {
			this.chunkChannels.pollFirstEntry();
		}
		channels = chunkChannels;
		buffer.offer(first, frames);
		lastOfferMillis = nowMillis;
		for (byte[] frame : frames) {
			receivedBytes += frame.length;
		}
	}

	/**
	 * Exactly {@link StreamFormat#CHUNK_SAMPLES} frames of PCM, all with the same channel count: when the stream
	 * switches between mono and stereo, the block ends in silence and the next one starts with the new count.
	 *
	 * @return the block; silence of the last channel count seen while buffering
	 */
	public synchronized PcmBlock nextBlock() {
		if (finished && buffer.bufferedFrames() == 0 && pending == null) {
			blocksAfterEmpty++;
			return silence();
		}
		byte[] out = null;
		int blockChannels = channels;
		for (int f = 0; f < StreamFormat.FRAMES_PER_CHUNK; f++) {
			Decoded frame = takeFrame();
			if (frame == null) {
				continue;
			}
			if (out == null) {
				blockChannels = frame.channels();
				out = new byte[StreamFormat.CHUNK_SAMPLES * blockChannels * Pcm16.SAMPLE_BYTES];
			} else if (frame.channels() != blockChannels) {
				pending = frame;
				break;
			}
			write(out, f * StreamFormat.FRAME_SAMPLES * blockChannels * Pcm16.SAMPLE_BYTES, frame.pcm());
		}
		return out == null ? silence() : new PcmBlock(blockChannels, out);
	}

	/** The frame held back from the last block, else the next one due; null while buffering. */
	private @Nullable Decoded takeFrame() {
		Decoded held = pending;
		pending = null;
		return held == null ? decodeNext() : held;
	}

	private static void write(byte[] out, int base, short[] pcm) {
		for (int i = 0; i < pcm.length; i++) {
			Pcm16.put(out, base + i * Pcm16.SAMPLE_BYTES, pcm[i]);
		}
	}

	private PcmBlock silence() {
		return new PcmBlock(channels, new byte[StreamFormat.CHUNK_SAMPLES * channels * Pcm16.SAMPLE_BYTES]);
	}

	/** The next frame due, decoded with the channel count of its chunk; null while buffering. */
	private @Nullable Decoded decodeNext() {
		Slot slot = buffer.poll();
		if (slot instanceof Waiting) {
			return null;
		}
		int frameChannels = channelsOf(buffer.cursor() - 1);
		if (decoder.channels() != frameChannels) {
			decoder = new OpusDecoderN(frameChannels);
		}
		return new Decoded(frameChannels, decoder.decode(slot instanceof Audio audio ? audio.frame() : null));
	}

	/** The channel count of frame {@code index}, forgetting the chunks before its own. */
	private int channelsOf(long index) {
		Map.Entry<Long, Integer> mark = chunkChannels.floorEntry(index);
		if (mark == null) {
			return channels;
		}
		chunkChannels.headMap(mark.getKey()).clear();
		return mark.getValue();
	}

	/** A decoded frame: {@code FRAME_SAMPLES * channels} interleaved samples. */
	private record Decoded(int channels, short[] pcm) {
	}

	/**
	 * How the stream is doing, for the debug screen.
	 *
	 * @return the stream's statistics
	 */
	public synchronized PlayoutStats stats() {
		return new PlayoutStats(buffer.bufferedFrames() * StreamFormat.FRAME_MS, buffer.underruns(),
				buffer.lostFrames(), receivedBytes);
	}

	/** The stream ended normally: play out the buffered tail, then report {@link #isDrained()}. */
	public synchronized void finish() {
		finished = true;
		buffer.drain();
	}

	/**
	 * True once {@link #finish()} was called and everything buffered has been played, including the
	 * {@link #TAIL_BLOCKS} blocks the sound engine may still have queued.
	 *
	 * @return true once everything has been played
	 */
	public synchronized boolean isDrained() {
		return finished && buffer.bufferedFrames() == 0 && pending == null && blocksAfterEmpty >= TAIL_BLOCKS;
	}

	/**
	 * True when nothing arrived during the last {@code millis}.
	 *
	 * @param millis the idle time, in milliseconds
	 * @param nowMillis the current time, in milliseconds
	 * @return true when nothing arrived meanwhile
	 */
	public synchronized boolean idleFor(long millis, long nowMillis) {
		return nowMillis - lastOfferMillis >= millis;
	}
}
