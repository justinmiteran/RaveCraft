package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.speaker.OutputChannel;
import java.util.Arrays;

/**
 * A channel of a stream, silent while the stream has no block.
 *
 * @param session the stream's session
 * @param start the channel
 */
record StreamRender(int session, OutputChannel start) implements SignalRender {
	@Override
	public void read(long block, TableMix.Input input, float[] out) {
		MixBus stream = input.block(session);
		int frames = 0;
		if (stream != null) {
			stream.take(start, out);
			frames = stream.frames();
		}
		Arrays.fill(out, frames, out.length, 0f);
	}
}
