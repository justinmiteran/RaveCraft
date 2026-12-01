package com.ravecraft.mod.core.acoustics.radiation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * Remembers the radiation pattern of each group shape. A pattern is computed once on an executor; until it is ready,
 * and for good if its computation fails, the caller gets null and falls back to the single speaker's pattern. The
 * least recently used shapes beyond {@link #MAX_SHAPES} are forgotten.
 */
public final class GroupPatterns {
	/** The most shapes kept at once. */
	public static final int MAX_SHAPES = 64;
	private static final float LOAD_FACTOR = 0.75f;

	private final Executor executor;
	private final Function<GroupShape, RadiationPattern> compute;
	private final Consumer<RuntimeException> onFailure;
	private final Map<GroupShape, State> entries = new LinkedHashMap<>(MAX_SHAPES, LOAD_FACTOR, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(Map.Entry<GroupShape, State> eldest) {
			return size() > MAX_SHAPES;
		}
	};

	/** The state of one shape: pending until the computation ends, then done (pattern set) or failed (null). */
	private static final class State {
		private volatile @Nullable RadiationPattern pattern;
	}

	/**
	 * Creates an empty cache.
	 *
	 * @param executor where the patterns are computed
	 * @param compute computes the pattern of a shape; it may throw, which leaves that shape without a pattern
	 */
	public GroupPatterns(Executor executor, Function<GroupShape, RadiationPattern> compute) {
		this(executor, compute, e -> { });
	}

	/**
	 * Creates an empty cache that reports the computations that fail.
	 *
	 * @param executor where the patterns are computed
	 * @param compute computes the pattern of a shape; it may throw, which leaves that shape without a pattern
	 * @param onFailure told, from the executor's thread, of each computation that threw
	 */
	public GroupPatterns(Executor executor, Function<GroupShape, RadiationPattern> compute,
		Consumer<RuntimeException> onFailure) {
		this.executor = executor;
		this.compute = compute;
		this.onFailure = onFailure;
	}

	/**
	 * Gives the pattern of a shape. The first call for a shape submits its computation.
	 *
	 * @param shape the shape of the group
	 * @return the pattern, or null while it is computed or if its computation failed
	 */
	public @Nullable RadiationPattern get(GroupShape shape) {
		State entry;
		boolean created = false;
		synchronized (entries) {
			entry = entries.get(shape);
			if (entry == null) {
				entry = new State();
				entries.put(shape, entry);
				created = true;
			}
		}
		if (created) {
			submit(shape, entry);
		}
		return entry.pattern;
	}

	private void submit(GroupShape shape, State state) {
		try {
			executor.execute(() -> run(shape, state));
		} catch (RejectedExecutionException e) {
			synchronized (entries) {
				entries.remove(shape, state);
			}
		}
	}

	private void run(GroupShape shape, State state) {
		try {
			state.pattern = compute.apply(shape);
		} catch (RuntimeException e) {
			onFailure.accept(e);
		}
	}
}
