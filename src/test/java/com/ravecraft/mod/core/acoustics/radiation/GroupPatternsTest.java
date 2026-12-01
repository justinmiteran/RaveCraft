package com.ravecraft.mod.core.acoustics.radiation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class GroupPatternsTest {
	private static final int SHAPES = 65;

	private final Queue<Runnable> tasks = new ArrayDeque<>();
	private final AtomicInteger computed = new AtomicInteger();

	private static GroupShape shape(int i) {
		return new GroupShape(SpeakerKind.PORTABLE, List.of(new GroupShape.Member(i, 0, 0, 0)));
	}

	private GroupPatterns cache(Function<GroupShape, RadiationPattern> compute) {
		return new GroupPatterns(tasks::add, compute);
	}

	private GroupPatterns countingCache() {
		return cache(s -> {
			computed.incrementAndGet();
			return RadiationPattern.FLAT;
		});
	}

	private void runAll() {
		while (!tasks.isEmpty()) {
			tasks.remove().run();
		}
	}

	@Test
	void isNullUntilComputed() {
		GroupPatterns patterns = countingCache();
		assertNull(patterns.get(shape(0)));
		assertEquals(1, tasks.size());
		runAll();
		assertSame(RadiationPattern.FLAT, patterns.get(shape(0)));
	}

	@Test
	void computesEachShapeOnce() {
		GroupPatterns patterns = countingCache();
		patterns.get(shape(0));
		patterns.get(shape(0));
		patterns.get(shape(0));
		runAll();
		patterns.get(shape(0));
		assertEquals(1, computed.get());
		assertEquals(0, tasks.size());
	}

	@Test
	void forgetsTheOldestShapesBeyondSixtyFour() {
		GroupPatterns patterns = countingCache();
		for (int i = 0; i < SHAPES; i++) {
			patterns.get(shape(i));
		}
		runAll();
		assertNull(patterns.get(shape(0)));
		assertEquals(1, tasks.size());
		assertNotNull(patterns.get(shape(SHAPES - 1)));
	}

	@Test
	void aFailedShapeStaysNull() {
		GroupPatterns patterns = cache(s -> {
			throw new IllegalArgumentException("bad shape");
		});
		assertNull(patterns.get(shape(0)));
		runAll();
		assertNull(patterns.get(shape(0)));
		assertEquals(0, tasks.size());
	}

	@Test
	void reportsAFailureOnce() {
		IllegalArgumentException failure = new IllegalArgumentException("bad shape");
		List<RuntimeException> failures = new ArrayList<>();
		GroupPatterns patterns = new GroupPatterns(tasks::add, s -> {
			throw failure;
		}, failures::add);
		patterns.get(shape(0));
		runAll();
		assertEquals(1, failures.size());
		assertSame(failure, failures.get(0));
	}

	@Test
	void aRejectedSubmissionIsRetriedLater() {
		AtomicInteger calls = new AtomicInteger();
		GroupPatterns patterns = new GroupPatterns(task -> {
			if (calls.incrementAndGet() == 1) {
				throw new RejectedExecutionException("full");
			}
			tasks.add(task);
		}, s -> RadiationPattern.FLAT);
		assertNull(patterns.get(shape(0)));
		assertEquals(0, tasks.size());
		assertNull(patterns.get(shape(0)));
		assertEquals(1, tasks.size());
		runAll();
		assertSame(RadiationPattern.FLAT, patterns.get(shape(0)));
	}
}
