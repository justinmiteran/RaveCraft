package com.ravecraft.mod.core.processor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ProcessorSourceTest {
	@Test
	void clickingTheOtherInputMixesBoth() {
		assertEquals(ProcessorSource.BOTH, ProcessorSource.A.toggled(1));
		assertEquals(ProcessorSource.BOTH, ProcessorSource.B.toggled(0));
	}

	@Test
	void clickingALitInputOfBothLeavesTheOther() {
		assertEquals(ProcessorSource.B, ProcessorSource.BOTH.toggled(0));
		assertEquals(ProcessorSource.A, ProcessorSource.BOTH.toggled(1));
	}

	@Test
	void theLastLitInputStaysOn() {
		assertEquals(ProcessorSource.A, ProcessorSource.A.toggled(0));
		assertEquals(ProcessorSource.B, ProcessorSource.B.toggled(1));
	}
}
