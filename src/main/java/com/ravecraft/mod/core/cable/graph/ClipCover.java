package com.ravecraft.mod.core.cable.graph;

import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.stream.Stream;

/** The block cells a clip needs free: the one just off the face that holds it, where the clip sits. */
public final class ClipCover {
	private ClipCover() {
	}

	/**
	 * Whether a block placed in a cell would cover a clip of the graph.
	 *
	 * @param graph the graph
	 * @param cell the cell
	 * @return true when a clip, on a cable between two sockets or a loose one, sits in that cell
	 */
	public static boolean covered(CableGraph graph, DevicePos cell) {
		if (Stream.of(ClipFace.values()).map(face -> host(cell, face)).noneMatch(graph.clips().hosts()::contains)) {
			return false;
		}
		Stream<Clip> clips = Stream.concat(graph.all().stream().flatMap(segment -> segment.clips().stream()),
				graph.loose().all().stream().flatMap(cable -> cable.clips().stream()));
		return clips.anyMatch(clip -> clip.cell().equals(cell));
	}

	/** The block whose {@code face} would hold a clip sitting in {@code cell}. */
	private static DevicePos host(DevicePos cell, ClipFace face) {
		return new DevicePos(cell.x() - (int) face.normal().x(), cell.y() - (int) face.normal().y(),
				cell.z() - (int) face.normal().z());
	}
}
