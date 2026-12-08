package com.ravecraft.mod.core.library;

import static com.ravecraft.mod.core.library.LibraryIndexTest.ROOT;
import static com.ravecraft.mod.core.library.LibraryIndexTest.sample;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LibraryIndexFileTest {
	@Test
	void writtenAndReadBackGivesTheSameIndex() throws IOException {
		LibraryIndex index = sample();
		index.finish(true);
		StringWriter out = new StringWriter();
		LibraryIndexFile.write(index, out);
		LibraryIndex read = LibraryIndexFile.read(new StringReader(out.toString())).orElseThrow();
		assertEquals(index.entries(), read.entries());
		assertEquals(index.scope(), read.scope());
		assertTrue(read.complete());
		assertTrue(read.truncated());
		assertEquals(3, read.countUnder(ROOT.toString()));
	}

	@Test
	void aFileOfAnotherFormatIsNotRead() throws IOException {
		assertEquals(Optional.empty(), LibraryIndexFile.read(new StringReader("something else\n")));
		assertEquals(Optional.empty(), LibraryIndexFile.read(new StringReader("")));
	}
}
