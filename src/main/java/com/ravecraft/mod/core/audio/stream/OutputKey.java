package com.ravecraft.mod.core.audio.stream;

import java.util.Comparator;

/**
 * One speaker of one session, as the client renders it: a speaker alone is output 0 of its session, a media player
 * numbers its speakers. Ordered by session, then output.
 *
 * @param session the session
 * @param output the output, stable while the speaker stays in place
 */
public record OutputKey(int session, int output) implements Comparable<OutputKey> {
	private static final Comparator<OutputKey> ORDER = Comparator.comparingInt(OutputKey::session)
			.thenComparingInt(OutputKey::output);

	@Override
	public int compareTo(OutputKey other) {
		return ORDER.compare(this, other);
	}
}
