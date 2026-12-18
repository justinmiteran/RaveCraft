package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.mix.MixSignal.Feed;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the paths give one by one, added: how the game played them before they shared a bus. */
final class AirSum {
	private final MixRig rig;
	private final Map<Integer, List<AirHop>> air = new HashMap<>();

	AirSum(MixRig rig) {
		this.rig = rig;
	}

	float[] of(List<Feed> feeds) {
		float[] sum = new float[MixRig.N];
		for (int path = 0; path < feeds.size(); path++) {
			Feed feed = feeds.get(path);
			float[] samples = new float[MixRig.N];
			rig.now.get(feed.session()).take(feed.path().start(), samples);
			List<AirHop> hops = air.computeIfAbsent(path,
					added -> feed.path().hops().stream().map(AirHop::new).toList());
			hops.forEach(hop -> hop.process(samples, rig.settings.getOrDefault(hop.hop, HopSettings.DEFAULT)));
			for (int i = 0; i < MixRig.N; i++) {
				sum[i] += samples[i];
			}
		}
		return sum;
	}
}
