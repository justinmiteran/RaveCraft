package com.ravecraft.mod.world.cable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClipFace;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Facing4;
import com.ravecraft.mod.core.cable.LooseCable;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.cable.SocketRef;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** How the values of the cables (sockets, clips, segments, loose cables) and the views of a device are saved and sent. */
public final class CableCodecs {
	static final Codec<DevicePos> POS = BlockPos.CODEC.xmap(CableDevice::pos, CableDevice::blockPos);
	private static final Codec<Integer> SOCKET = Codec.intRange(0, 1);
	static final Codec<SpeakerKind> KIND = named(SpeakerKind.values(), SpeakerKind::id);
	static final Codec<Facing4> FACING =
			named(Facing4.values(), facing -> facing.name().toLowerCase(Locale.ROOT));
	private static final Codec<ClipFace> CLIP_FACE =
			named(ClipFace.values(), face -> face.name().toLowerCase(Locale.ROOT));
	private static final Codec<Vec> VEC = Vec3.CODEC.xmap(v -> new Vec(v.x, v.y, v.z),
			v -> new Vec3(v.x(), v.y(), v.z()));

	private static final Codec<SocketRef> SOCKET_REF = RecordCodecBuilder.create(i -> i.group(
			POS.fieldOf("pos").forGetter(SocketRef::pos),
			SOCKET.fieldOf("socket").forGetter(SocketRef::socket)).apply(i, SocketRef::new));

	private static final Codec<Clip> CLIP = RecordCodecBuilder.create(i -> i.group(
			POS.fieldOf("host").forGetter(Clip::host),
			CLIP_FACE.fieldOf("face").forGetter(Clip::face),
			VEC.fieldOf("spot").forGetter(Clip::spot)).apply(i, Clip::new));

	static final Codec<Segment> SEGMENT = RecordCodecBuilder.create(i -> i.group(
			SOCKET_REF.fieldOf("a").forGetter(Segment::a),
			SOCKET_REF.fieldOf("b").forGetter(Segment::b),
			Codec.INT.optionalFieldOf("color", Segment.NO_COLOR).forGetter(Segment::color),
			Codec.list(CLIP, 0, Segment.MAX_CLIPS).optionalFieldOf("clips", List.of()).forGetter(Segment::clips))
			.apply(i, Segment::new));

	static final Codec<LooseCable> LOOSE = RecordCodecBuilder.create(i -> i.group(
			SOCKET_REF.fieldOf("socket").forGetter(LooseCable::socket),
			Codec.INT.optionalFieldOf("color", Segment.NO_COLOR).forGetter(LooseCable::color),
			Codec.list(CLIP, 1, Segment.MAX_CLIPS).fieldOf("clips").forGetter(LooseCable::clips))
			.apply(i, LooseCable::new));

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

	private static <T> Codec<T> named(T[] values, Function<T, String> name) {
		return Codec.STRING.comapFlatMap(text -> Arrays.stream(values).filter(v -> name.apply(v).equals(text))
				.findFirst().map(DataResult::success).orElseGet(() -> DataResult.error(() -> "Unknown name " + text)), name);
	}
}
