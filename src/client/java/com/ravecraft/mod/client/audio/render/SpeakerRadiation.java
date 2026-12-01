package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.acoustics.radiation.Cabinet;
import com.ravecraft.mod.core.acoustics.radiation.Cabinets;
import com.ravecraft.mod.core.acoustics.radiation.GroupPatterns;
import com.ravecraft.mod.core.acoustics.radiation.GroupShape;
import com.ravecraft.mod.core.acoustics.radiation.RadiationPattern;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.jspecify.annotations.Nullable;

/**
 * How every kind of speaker radiates, computed once when the client starts, on a thread of its own. Until then, or if
 * that fails, the speakers radiate the same in every direction. A group of speakers radiates as one bigger cabinet,
 * computed once per shape on another thread; until then it radiates as one of its speakers.
 */
public final class SpeakerRadiation {
	private static volatile Map<SpeakerKind, RadiationPattern> computed = Map.of();
	private static final GroupPatterns GROUPS = new GroupPatterns(groupExecutor(), SpeakerRadiation::computeGroup,
			e -> RaveCraft.LOGGER.error("Could not compute how a group of speakers radiates: it plays as one speaker",
					e));

	private SpeakerRadiation() {
	}

	/** Starts computing the patterns. */
	public static void start() {
		Thread thread = new Thread(SpeakerRadiation::compute, "RaveCraft radiation");
		thread.setDaemon(true);
		thread.start();
	}

	private static void compute() {
		try {
			Map<SpeakerKind, RadiationPattern> all = new EnumMap<>(SpeakerKind.class);
			for (SpeakerKind kind : SpeakerKind.values()) {
				all.put(kind, RadiationPattern.of(Cabinets.of(kind)));
			}
			computed = Map.copyOf(all);
		} catch (RuntimeException | Error e) {
			RaveCraft.LOGGER.error("Could not compute how the speakers radiate: they play without direction", e);
		}
	}

	/** One daemon thread for the group patterns; an error that escapes a computation is logged, not printed. */
	private static ExecutorService groupExecutor() {
		return Executors.newSingleThreadExecutor(task -> {
			Thread thread = new Thread(task, "RaveCraft group radiation");
			thread.setDaemon(true);
			thread.setUncaughtExceptionHandler((t, e) -> RaveCraft.LOGGER.error(
					"Could not compute how a group of speakers radiates: it plays as one speaker", e));
			return thread;
		});
	}

	/** The pattern of a group of {@code shape}: its bass from the whole group, its mids and highs from each speaker. */
	private static RadiationPattern computeGroup(GroupShape shape) {
		Cabinet single = Cabinets.of(shape.kind());
		return RadiationPattern.ofGroup(shape.cabinet(single), shape.members(single), single);
	}

	/**
	 * How a kind of speaker radiates.
	 *
	 * @param kind the kind of speaker
	 * @return its pattern, flat until it is computed
	 */
	public static RadiationPattern pattern(SpeakerKind kind) {
		return computed.getOrDefault(kind, RadiationPattern.FLAT);
	}

	/**
	 * How a group of speakers radiates.
	 *
	 * @param kind the kind of every speaker
	 * @param shape the shape of the group, or null for a speaker alone
	 * @return the group's pattern, or the pattern of one speaker while the group's is computed or if it failed
	 */
	public static RadiationPattern pattern(SpeakerKind kind, @Nullable GroupShape shape) {
		if (shape == null || shape.members().size() <= 1) {
			return pattern(kind);
		}
		RadiationPattern group = GROUPS.get(shape);
		return group == null ? pattern(kind) : group;
	}
}
