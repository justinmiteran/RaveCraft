package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.audio.mix.MixSignal.Feed;
import com.ravecraft.mod.core.audio.mix.OutputTwins;
import com.ravecraft.mod.core.audio.stream.OutputKey;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which voice plays what in a mix: the outputs of several sessions that are the same speakers behind a table share one
 * voice, carried by one of them and fed by the paths of all. Audio thread only.
 */
final class MixWiring {
	private MixWiring() {
	}

	/**
	 * Wires {@code mix} to the outputs its sessions have now.
	 *
	 * @param mix the mix
	 * @param pool where a voice changes hands
	 * @param now the time, in milliseconds
	 */
	static void wire(RenderMix mix, SourcePool pool, long now) {
		List<RenderOutput> outputs = new ArrayList<>();
		Map<OutputKey, RenderSession> sessions = new HashMap<>();
		Map<OutputKey, RenderOutput> onTable = new HashMap<>();
		for (RenderSession session : mix.sessions.all()) {
			for (RenderOutput output : session.outputs()) {
				outputs.add(output);
				if (session.here && output.crossesTable()) {
					sessions.put(output.key, session);
					onTable.put(output.key, output);
				}
			}
		}
		onTable.values().forEach(output -> takeOver(output, onTable, pool, now));
		for (RenderOutput output : outputs) {
			output.mix = mix;
			output.carrier = null;
			output.voice.fedBy = List.of();
		}
		Map<OutputVoice, List<Feed>> feeds = new HashMap<>();
		for (List<OutputKey> twins : OutputTwins.of(onTable.values().stream().map(RenderOutput::described).toList())) {
			RenderOutput carrier = onTable.get(twins.getFirst());
			carrier.voice.fedBy = twins.stream().map(sessions::get).toList();
			List<Feed> paths = new ArrayList<>();
			for (OutputKey key : twins) {
				RenderOutput twin = onTable.get(key);
				twin.carrier = twin == carrier ? null : carrier;
				twin.paths().forEach(path -> paths.add(new Feed(key.session(), path)));
			}
			feeds.put(carrier.voice, paths);
		}
		mix.wire(outputs, feeds);
	}

	/** {@code twin} takes the voice of its carrier when the carrier went away, or fades out without it. */
	private static void takeOver(RenderOutput twin, Map<OutputKey, RenderOutput> onTable, SourcePool pool,
			long now) {
		RenderOutput carrier = twin.carrier;
		if (carrier == null || carrier.voice.source == null) {
			return;
		}
		boolean stays = onTable.get(carrier.key) == carrier;
		if (OutputTwins.takesOver(twin.leaving, stays, carrier.leaving, carrier.gone)) {
			// A twin that fades out too goes on from where the carrier was.
			twin.leave = twin.leaving ? carrier.leave : 1;
			pool.hand(carrier, twin, now);
		}
	}
}
