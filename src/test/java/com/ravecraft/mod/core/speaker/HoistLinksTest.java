package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class HoistLinksTest {
	private static final int NEW = 100;

	private static List<Integer> links(int count) {
		return IntStream.range(0, count).boxed().toList();
	}

	@Test
	void addsThenRemoves() {
		assertEquals(Optional.of(List.of(NEW)), HoistLinks.toggle(List.of(), NEW));
		assertEquals(Optional.of(List.of(0, 1, NEW)), HoistLinks.toggle(links(2), NEW));
		assertEquals(Optional.of(List.of(0, 2)), HoistLinks.toggle(links(3), 1));
	}

	@Test
	void takesEightAtMost() {
		assertEquals(8, HoistLinks.toggle(links(7), NEW).orElseThrow().size());
		assertEquals(Optional.empty(), HoistLinks.toggle(links(8), NEW));
	}

	@Test
	void removesWhenFull() {
		for (int hoist : links(8)) {
			List<Integer> left = HoistLinks.toggle(links(8), hoist).orElseThrow();
			assertEquals(links(8).stream().filter(other -> other != hoist).toList(), left);
		}
	}

	@Test
	void givesAnImmutableCopy() {
		List<Integer> linked = new ArrayList<>(links(2));
		List<Integer> more = HoistLinks.toggle(linked, NEW).orElseThrow();
		assertEquals(links(2), linked);
		assertThrows(UnsupportedOperationException.class, () -> more.add(1));
	}
}
