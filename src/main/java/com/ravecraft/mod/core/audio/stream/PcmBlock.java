package com.ravecraft.mod.core.audio.stream;

/**
 * One block of a session's audio: {@link com.ravecraft.mod.core.audio.StreamFormat#CHUNK_SAMPLES} frames of
 * interleaved 16-bit little-endian PCM.
 *
 * @param channels the channels per frame, 1 or 2
 * @param pcm the samples
 */
public record PcmBlock(int channels, byte[] pcm) {
}
