package com.ravecraft.mod.core.audio.tags;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BudgetReaderTest {
	@TempDir
	Path dir;

	private RandomAccessFile file(byte[] content) throws IOException {
		Path p = dir.resolve("f.bin");
		Files.write(p, content);
		return new RandomAccessFile(p.toFile(), "r");
	}

	@Test
	void readsBytesInsideTheFile() throws IOException {
		try (RandomAccessFile f = file("abcdef".getBytes(StandardCharsets.US_ASCII))) {
			BudgetReader r = new BudgetReader(f);
			assertEquals(6, r.length());
			assertArrayEquals("cde".getBytes(StandardCharsets.US_ASCII), r.read(2, 3));
		}
	}

	@Test
	void bytesPastTheEndAreNull() throws IOException {
		try (RandomAccessFile f = file(new byte[4])) {
			assertNull(new BudgetReader(f).read(2, 3));
		}
	}

	@Test
	void onlyBytesReadCountAgainstTheBudget() throws IOException {
		int budget = (int) TrackInfoReader.BUDGET;
		try (RandomAccessFile f = file(new byte[budget * 2])) {
			BudgetReader r = new BudgetReader(f);
			// Seeking far costs nothing: the whole budget is still there.
			assertNotNull(r.read(budget, budget - 1));
			assertNotNull(r.read(0, 1));
			assertNull(r.read(1, 1));
		}
	}

	@Test
	void findsAsciiMagic() {
		byte[] data = "xOggS".getBytes(StandardCharsets.US_ASCII);
		assertTrue(BudgetReader.hasAt(data, 1, "OggS"));
		assertFalse(BudgetReader.startsWith(data, "OggS"));
		assertFalse(BudgetReader.hasAt(data, 2, "OggS"));
	}
}
