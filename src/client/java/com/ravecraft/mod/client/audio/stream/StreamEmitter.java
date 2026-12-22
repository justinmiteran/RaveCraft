package com.ravecraft.mod.client.audio.stream;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.audio.Pcm16;
import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.decode.Decoders;
import com.ravecraft.mod.core.audio.decode.PcmDecoder;
import com.ravecraft.mod.core.audio.decode.PcmFormat;
import com.ravecraft.mod.core.audio.decode.TrackDuration;
import com.ravecraft.mod.core.audio.opus.OpusEncoderN;
import com.ravecraft.mod.core.audio.stream.EmitterPacer;
import com.ravecraft.mod.core.audio.stream.FrameSkipper;
import com.ravecraft.mod.core.audio.stream.InterleavedResampler;
import com.ravecraft.mod.core.audio.stream.PcmFramer;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.network.payload.AudioChunkPayload;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * Streams one track of this player's PC into a session: decode, mono or stereo, 48 kHz, Opus, 100 ms chunks sent at most
 * {@link StreamFormat#LEAD_MS} ahead of real time. Runs on its own daemon thread; every network send and callback
 * happens on the client thread, and nothing is sent once {@link #cancel()} was called there.
 */
public final class StreamEmitter {
	/** PCM frames decoded per read. */
	private static final int READ_FRAMES = 4096;

	private final int sessionId;
	private final Path track;
	/** Where to start in the track: everything before is decoded and dropped. */
	private final long startMs;
	/** Called on the client thread with the track's duration in ms (-1 if unknown), once its header was read. */
	private final LongConsumer onStarted;
	private final Runnable onFinished;
	private final Consumer<Exception> onFailed;
	/** Called on the client thread with each chunk sent, its number and its channel count, so this player can hear it too. */
	private final Sent onSent;
	private final ChannelLayout layout;
	private volatile boolean cancelled;
	private Thread thread;

	/**
	 * What the emitter reports, on the client thread: the track's duration once its header was read (-1 if unknown),
	 * its natural end, the failure that stopped it, and each chunk sent with its number.
	 *
	 * @param onStarted told the track's duration
	 * @param onFinished told of the natural end
	 * @param onFailed told of the failure
	 * @param onSent told of each chunk sent
	 */
	public record Callbacks(LongConsumer onStarted, Runnable onFinished, Consumer<Exception> onFailed, Sent onSent) {
	}

	/** Told of each chunk sent. */
	@FunctionalInterface
	public interface Sent {
		/**
		 * A chunk was sent.
		 *
		 * @param frames its Opus frames
		 * @param seq its number
		 * @param channels its channel count
		 */
		void accept(List<byte[]> frames, int seq, int channels);
	}

	/**
	 * An emitter for {@code track} from {@code startMs}, played by speaker {@code speakerId}, not started yet.
	 *
	 * @param sessionId the session
	 * @param track the file to stream
	 * @param startMs where to start in the track, in milliseconds
	 * @param layout the channels to encode in
	 * @param callbacks told of the emitter's progress
	 */
	public StreamEmitter(int sessionId, Path track, long startMs, ChannelLayout layout, Callbacks callbacks) {
		this.layout = layout;
		this.sessionId = sessionId;
		this.track = track;
		this.startMs = startMs;
		this.onStarted = callbacks.onStarted();
		this.onFinished = callbacks.onFinished();
		this.onFailed = callbacks.onFailed();
		this.onSent = callbacks.onSent();
	}

	/** Starts streaming on a daemon thread. */
	public void start() {
		thread = new Thread(this::run, "RaveCraft emitter #" + sessionId);
		thread.setDaemon(true);
		thread.start();
	}

	/** Client thread. Stops sending immediately; the thread winds down on its own. */
	public void cancel() {
		cancelled = true;
		if (thread != null) {
			thread.interrupt();
		}
	}

	/** Decodes, encodes and sends the track, then reports how it ended. */
	private void run() {
		long durationMs = TrackDuration.of(track).orElse(-1);
		onClientThread(() -> onStarted.accept(durationMs));
		long start = System.nanoTime();
		try (PcmDecoder decoder = open(track)) {
			PcmFormat format = decoder.format();
			Pass pass = new Pass(format, start);
			byte[] buffer = new byte[format.frameBytes() * READ_FRAMES];
			for (int read = readUnlessCancelled(decoder, buffer); read >= 0; read = readUnlessCancelled(decoder, buffer)) {
				pass.push(buffer, read);
			}
			pass.finish();
			onClientThread(onFinished);
		} catch (InterruptedException e) {
			// Cancelled: the thread ends here, interrupted.
			Thread.currentThread().interrupt();
		} catch (IOException | RuntimeException e) {
			if (!cancelled) {
				RaveCraft.LOGGER.warn("Cannot play {}: {}", track.getFileName(), e.getMessage());
				onClientThread(() -> onFailed.accept(e));
			}
		}
	}

	/** The next PCM block into {@code buffer}: its length in bytes, or -1 at the end or once cancelled. */
	private int readUnlessCancelled(PcmDecoder decoder, byte[] buffer) throws IOException {
		return cancelled ? -1 : decoder.read(buffer);
	}

	/** One streaming of the track: the chain from decoded PCM to the Opus chunks sent. */
	private final class Pass {
		private final PcmFormat format;
		private final InterleavedResampler resampler;
		private final PcmFramer framer = new PcmFramer(layout.channels());
		private final OpusEncoderN encoder = new OpusEncoderN(layout);
		private final EmitterPacer pacer = new EmitterPacer(StreamFormat.LEAD_MS);
		private final FrameSkipper skipper = new FrameSkipper(startMs);
		private List<byte[]> chunk = new ArrayList<>(StreamFormat.FRAMES_PER_CHUNK);
		private int seq;
		/** When real time started, in {@link System#nanoTime()}. */
		private long start;

		Pass(PcmFormat format, long start) {
			this.format = format;
			this.resampler = new InterleavedResampler(format.sampleRate(), layout.channels());
			this.start = start;
		}

		/** Converts {@code read} bytes of decoded PCM and sends each chunk they complete. */
		void push(byte[] buffer, int read) throws InterruptedException {
			byte[] pcm = Pcm16.toLayout(buffer, read, format.channels(), layout);
			frame(resampler.process(Pcm16.toShorts(pcm, pcm.length), pcm.length / 2));
		}

		private void frame(short[] samples) throws InterruptedException {
			framer.push(samples, samples.length);
			for (short[] frame = framer.poll(); frame != null; frame = framer.poll()) {
				add(frame);
			}
		}

		/** Encodes {@code frame} unless it comes before the start position, and sends a full chunk. */
		private void add(short[] frame) throws InterruptedException {
			if (skipper.skip()) {
				// Real time starts with the first frame sent, not while the skipped part is decoded.
				start = System.nanoTime();
				return;
			}
			chunk.add(encoder.encode(frame));
			if (chunk.size() == StreamFormat.FRAMES_PER_CHUNK) {
				send(seq++, chunk, pacer, start);
				chunk = new ArrayList<>(StreamFormat.FRAMES_PER_CHUNK);
			}
		}

		/** Sends the last frames, then waits until real time caught up with what was sent. */
		void finish() throws InterruptedException {
			frame(resampler.flush());
			short[] tail = framer.flush();
			if (tail != null && !skipper.skip()) {
				chunk.add(encoder.encode(tail));
			}
			if (!chunk.isEmpty() && !cancelled) {
				send(seq++, chunk, pacer, start);
			}
			// Finish only once real time caught up, so the next track does not start over this one's lead.
			sleepUntil(start, (long) seq * StreamFormat.FRAMES_PER_CHUNK * StreamFormat.FRAME_MS);
		}
	}

	private static PcmDecoder open(Path track) throws IOException {
		Optional<PcmDecoder> decoder = Decoders.open(track);
		return decoder.isPresent() ? decoder.get() : new OggPcmDecoder(track);
	}

	/** Waits until chunk {@code seq} is due, then sends it on the client thread. */
	private void send(int seq, List<byte[]> frames, EmitterPacer pacer, long start) throws InterruptedException {
		long sentMillis = (long) (seq + 1) * StreamFormat.FRAMES_PER_CHUNK * StreamFormat.FRAME_MS;
		long delay = pacer.delayBeforeNextMillis(elapsedMillis(start), sentMillis);
		StreamPacing.sleep(delay);
		List<byte[]> copy = List.copyOf(frames);
		onClientThread(() -> {
			ClientPlayNetworking.send(new AudioChunkPayload(sessionId, seq, layout.channels(), copy));
			onSent.accept(copy, seq, layout.channels());
		});
	}

	private void sleepUntil(long start, long audioMillis) throws InterruptedException {
		long wait = audioMillis - elapsedMillis(start);
		StreamPacing.sleep(wait);
	}

	private static long elapsedMillis(long start) {
		return (System.nanoTime() - start) / 1_000_000;
	}

	private void onClientThread(Runnable action) {
		Minecraft.getInstance().execute(() -> {
			if (!cancelled) {
				action.run();
			}
		});
	}
}
