package com.ravecraft.mod.world.cable;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableGraph;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClipFace;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Facing4;
import com.ravecraft.mod.core.cable.LooseCable;
import com.ravecraft.mod.core.cable.SavedCables;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.cable.SocketRef;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** How cables are saved and sent. What cannot be read is left out, without losing the rest. */
public final class CableCodecs {
	private static final Codec<DevicePos> POS = BlockPos.CODEC.xmap(CableDevice::pos, CableDevice::blockPos);
	private static final Codec<Integer> SOCKET = Codec.intRange(0, 1);
	private static final Codec<SpeakerKind> KIND = named(SpeakerKind.values(), SpeakerKind::id);
	private static final Codec<Facing4> FACING =
			named(Facing4.values(), facing -> facing.name().toLowerCase(Locale.ROOT));
	private static final Codec<ClipFace> CLIP_FACE =
			named(ClipFace.values(), face -> face.name().toLowerCase(Locale.ROOT));
	private static final Codec<Vec> VEC = Vec3.CODEC.xmap(v -> new Vec(v.x, v.y, v.z),
			v -> new Vec3(v.x(), v.y(), v.z()));

	private static final Codec<Placed> PLACED = RecordCodecBuilder.create(i -> i.group(
			POS.fieldOf("pos").forGetter(Placed::pos),
			KIND.optionalFieldOf("kind").forGetter(p -> p.device.kind()),
			FACING.fieldOf("facing").forGetter(p -> p.device.facing()),
			Codec.BOOL.optionalFieldOf("powered", false).forGetter(p -> p.device.powered()))
			.apply(i, (pos, kind, facing, powered) -> new Placed(pos, new Device(kind, facing, powered))));

	private static final Codec<SocketRef> SOCKET_REF = RecordCodecBuilder.create(i -> i.group(
			POS.fieldOf("pos").forGetter(SocketRef::pos),
			SOCKET.fieldOf("socket").forGetter(SocketRef::socket)).apply(i, SocketRef::new));

	private static final Codec<Clip> CLIP = RecordCodecBuilder.create(i -> i.group(
			POS.fieldOf("host").forGetter(Clip::host),
			CLIP_FACE.fieldOf("face").forGetter(Clip::face),
			VEC.fieldOf("spot").forGetter(Clip::spot)).apply(i, Clip::new));

	private static final Codec<Segment> SEGMENT = RecordCodecBuilder.create(i -> i.group(
			SOCKET_REF.fieldOf("a").forGetter(Segment::a),
			SOCKET_REF.fieldOf("b").forGetter(Segment::b),
			Codec.INT.optionalFieldOf("color", Segment.NO_COLOR).forGetter(Segment::color),
			Codec.list(CLIP, 0, Segment.MAX_CLIPS).optionalFieldOf("clips", List.of()).forGetter(Segment::clips))
			.apply(i, Segment::new));

	private static final Codec<LooseCable> LOOSE = RecordCodecBuilder.create(i -> i.group(
			SOCKET_REF.fieldOf("socket").forGetter(LooseCable::socket),
			Codec.INT.optionalFieldOf("color", Segment.NO_COLOR).forGetter(LooseCable::color),
			Codec.list(CLIP, 1, Segment.MAX_CLIPS).fieldOf("clips").forGetter(LooseCable::clips))
			.apply(i, LooseCable::new));

	/** The cables of a level and the devices they link. */
	public static final Codec<CableGraph> GRAPH = RecordCodecBuilder.create(i -> i.group(
			readable(PLACED).optionalFieldOf("devices", List.of()).forGetter(CableCodecs::placed),
			readable(SEGMENT).optionalFieldOf("cables", List.of()).forGetter(graph -> List.copyOf(graph.all())),
			readable(LOOSE).optionalFieldOf("loose", List.of()).forGetter(graph -> List.copyOf(graph.loose().all())))
			.apply(i, CableCodecs::restore));

	/** The cables of one device, as sent to clients. */
	public static final Codec<List<CableView>> VIEWS = RecordCodecBuilder.<CableView>create(i -> i.group(
			SOCKET.fieldOf("socket").forGetter(CableView::socket),
			POS.fieldOf("other").forGetter(CableView::otherEnd),
			VEC.fieldOf("from").forGetter(CableView::from),
			VEC.fieldOf("to").forGetter(CableView::to),
			Codec.INT.optionalFieldOf("color", Segment.NO_COLOR).forGetter(CableView::color),
			Codec.BOOL.fieldOf("draws").forGetter(CableView::draws),
			CLIP.listOf().optionalFieldOf("clips", List.of()).forGetter(CableView::clips),
			Codec.BOOL.optionalFieldOf("loose", false).forGetter(CableView::loose)).apply(i, CableView::new)).listOf();

	private CableCodecs() {
	}

	/** A device and its place. */
	private record Placed(DevicePos pos, Device device) {
	}

	private static List<Placed> placed(CableGraph graph) {
		return graph.devices().entrySet().stream().map(e -> new Placed(e.getKey(), e.getValue())).toList();
	}

	private static CableGraph restore(List<Placed> placed, List<Segment> segments, List<LooseCable> loose) {
		Map<DevicePos, Device> devices = placed.stream()
				.collect(Collectors.toMap(Placed::pos, Placed::device, (first, second) -> first));
		CableGraph graph = SavedCables.restore(devices, segments, loose);
		if (graph.loose().all().size() < loose.size()) {
			RaveCraft.LOGGER.warn("Skipped {} loose cables the saved cables cannot hold", loose.size() - graph.loose().all().size());
		}
		return graph;
	}

	/** A list that leaves out the elements it cannot read. */
	private static <T> Codec<List<T>> readable(Codec<T> element) {
		return Codec.either(element, Codec.PASSTHROUGH).listOf().xmap(
				list -> list.stream().peek(CableCodecs::warnIfUnreadable).flatMap(value -> value.left().stream()).toList(),
				list -> list.stream().map(value -> Either.<T, Dynamic<?>>left(value)).toList());
	}

	private static void warnIfUnreadable(Either<?, Dynamic<?>> value) {
		value.right().ifPresent(dynamic -> RaveCraft.LOGGER.warn("Skipped a cable entry that cannot be read: {}", dynamic));
	}

	private static <T> Codec<T> named(T[] values, Function<T, String> name) {
		return Codec.STRING.comapFlatMap(text -> Arrays.stream(values).filter(v -> name.apply(v).equals(text))
				.findFirst().map(DataResult::success).orElseGet(() -> DataResult.error(() -> "Unknown name " + text)), name);
	}
}
