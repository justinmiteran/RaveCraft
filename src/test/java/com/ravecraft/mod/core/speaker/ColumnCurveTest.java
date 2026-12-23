package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ravecraft.mod.core.geometry.Vec;

class ColumnCurveTest {
	private static final double EPSILON = 0.001;
	/** How far a drawn socket may be from its spot: its plate stands out of the case by 0.05 pixel. */
	private static final double DRAWN = 0.051;

	@Test
	void aims() {
		List<Integer> expected = List.of(0, 0, 1, 2, 4, 6, 9, 12, 16);
		for (int place = 0; place <= ColumnRules.MAX_BLOCKS; place++) {
			assertEquals(expected.get(place), ColumnCurve.aimDeg(place), "place " + place);
		}
	}

	@Test
	void poses() {
		assertPose(0, true, 4, 0);
		assertPose(0, false, -4, 0);
		assertPose(1, true, 4, 0);
		assertPose(1, false, -4, 0);
		assertPose(4, true, 4.440, 1.102);
		assertPose(4, false, -3.540, 1.660);
		assertPose(8, true, 6.494, 10.326);
		assertPose(8, false, -1.196, 12.531);
	}

	@Test
	void boxes() {
		assertBox(ColumnCurve.box(1, true), 8, 16, 1.5, 14);
		assertBox(ColumnCurve.box(8, false), 2.735, 10.735, 14.041, 26.541);
	}

	@Test
	void boxesStayWithinOneBlock() {
		for (int place = 0; place <= ColumnRules.MAX_BLOCKS; place++) {
			for (boolean upper : new boolean[] {true, false}) {
				ColumnCurve.Box box = ColumnCurve.box(place, upper);
				assertTrue(box.minY() >= -16 && box.maxY() <= 32, "y of place " + place);
				assertTrue(box.minZ() >= -16 && box.maxZ() <= 32, "z of place " + place);
			}
		}
	}

	/** The server drops a click more than a block from the centre of the block, on any axis. */
	@Test
	void outlinesStayWhereClicksCount() {
		for (int place = 0; place <= ColumnRules.MAX_BLOCKS; place++) {
			for (boolean upper : new boolean[] {true, false}) {
				ColumnCurve.Box cut = ColumnCurve.outline(place, upper);
				assertTrue(cut.minY() >= -8 && cut.maxY() <= 24, "y of place " + place);
				assertTrue(cut.minZ() >= -8 && cut.maxZ() <= 24, "z of place " + place);
				if (place < ColumnRules.MAX_BLOCKS) {
					assertEquals(ColumnCurve.box(place, upper), cut, "place " + place + " is not cut");
				}
			}
		}
		assertBox(ColumnCurve.outline(8, false), 2.735, 10.735, 14.041, 24);
	}

	@Test
	void sockets() {
		assertVec(new Vec(5.5, 4, 14), ColumnCurve.socket(1, 0));
		assertVec(new Vec(10.5, 4, 14), ColumnCurve.socket(1, 1));
		assertVec(new Vec(5.5, 8.458, 26.299), ColumnCurve.socket(8, 0));
	}

	@Test
	void socketHeightStaysInTheCell() {
		for (int place = 0; place <= ColumnRules.MAX_BLOCKS; place++) {
			double y = ColumnCurve.socket(place, 0).y();
			assertTrue(y > 0 && y < 16, "place " + place);
		}
	}

	/** The models are written by tools/textures/line_array.py, which computes the poses on its own. */
	@Test
	void modelsMatch() throws IOException {
		for (int place = 0; place <= ColumnRules.MAX_BLOCKS; place++) {
			JsonArray elements = elements(place);
			assertDrawn(place, true, elements.get(0).getAsJsonObject());
			JsonObject plate = socketPlate(elements);
			assertDrawn(place, false, plate);
			ColumnCurve.Pose pose = ColumnCurve.pose(place, false);
			double middle = (coordinate(plate, "from", 1) + coordinate(plate, "to", 1)) / 2;
			assertEquals(8 + pose.up(), middle, DRAWN, "height of the sockets of place " + place);
			assertEquals(14 + pose.back(), coordinate(plate, "to", 2), DRAWN, "depth of the sockets of place " + place);
		}
	}

	private static JsonArray elements(int place) throws IOException {
		String name = place == ColumnRules.GROUND ? "line_array" : "line_array_place_" + place;
		try (InputStream in = ColumnCurveTest.class.getResourceAsStream("/assets/ravecraft/models/block/" + name + ".json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject()
					.getAsJsonArray("elements");
		}
	}

	private static JsonObject socketPlate(JsonArray elements) {
		return elements.asList().stream().map(JsonElement::getAsJsonObject)
				.filter(element -> element.getAsJsonObject("faces").toString().contains("\"#back\"")).findFirst().orElseThrow();
	}

	/** A level part has no rotation; any other turns about the centre of the cell, moved like its module. */
	private static void assertDrawn(int place, boolean upper, JsonObject element) {
		ColumnCurve.Pose pose = ColumnCurve.pose(place, upper);
		assertEquals(pose.aimDeg() != 0, element.has("rotation"), "rotation of place " + place);
		if (element.has("rotation")) {
			JsonObject rotation = element.getAsJsonObject("rotation");
			assertEquals("x", rotation.get("axis").getAsString());
			assertEquals(-pose.aimDeg(), rotation.get("angle").getAsDouble(), EPSILON, "angle of place " + place);
			assertEquals(8 + pose.up(), coordinate(rotation, "origin", 1), EPSILON, "height of place " + place);
			assertEquals(8 + pose.back(), coordinate(rotation, "origin", 2), EPSILON, "depth of place " + place);
		}
	}

	private static double coordinate(JsonObject json, String point, int axis) {
		return json.getAsJsonArray(point).get(axis).getAsDouble();
	}

	private static void assertPose(int place, boolean upper, double up, double back) {
		ColumnCurve.Pose pose = ColumnCurve.pose(place, upper);
		assertEquals(up, pose.up(), EPSILON, "up of place " + place);
		assertEquals(back, pose.back(), EPSILON, "back of place " + place);
		assertEquals(ColumnCurve.aimDeg(place), pose.aimDeg());
	}

	private static void assertBox(ColumnCurve.Box box, double minY, double maxY, double minZ, double maxZ) {
		assertEquals(minY, box.minY(), EPSILON);
		assertEquals(maxY, box.maxY(), EPSILON);
		assertEquals(minZ, box.minZ(), EPSILON);
		assertEquals(maxZ, box.maxZ(), EPSILON);
	}

	private static void assertVec(Vec expected, Vec actual) {
		assertEquals(expected.x(), actual.x(), EPSILON);
		assertEquals(expected.y(), actual.y(), EPSILON);
		assertEquals(expected.z(), actual.z(), EPSILON);
	}
}
