package com.ravecraft.mod.world.cable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ravecraft.mod.component.CoreCodecs;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.phys.Vec3;

/** How the values of the cables (sockets, clips, segments, loose cables) and the views of a device are saved and sent. */
public final class CableCodecs {
	private static final Codec<Integer> SOCKET = Codec.intRange(0, Device.MAX_SOCKETS - 1);
	static final Codec<SpeakerKind> KIND = CoreCodecs.named(SpeakerKind.values(), SpeakerKind::id);
	static final Codec<Facing4> FACING =
			CoreCodecs.named(Facing4.values(), facing -> facing.name().toLowerCase(Locale.ROOT));
	static final Codec<AmpModel> AMP_MODEL = CoreCodecs.named(AmpModel.values(), AmpModel::id);
	static final Codec<MixerModel> MIXER_MODEL = CoreCodecs.named(MixerModel.values(), model -> model.name().toLowerCase(Locale.ROOT));

	private static final Codec<ClipFace> CLIP_FACE =
			CoreCodecs.named(ClipFace.values(), face -> face.name().toLowerCase(Locale.ROOT));
	private static final Codec<Vec> VEC = Vec3.CODEC.xmap(v -> new Vec(v.x, v.y, v.z),
			v -> new Vec3(v.x(), v.y(), v.z()));

	private static final Codec<SocketRef> SOCKET_REF = RecordCodecBuilder.create(i -> i.group(
			CoreCodecs.POS.fieldOf("pos").forGetter(SocketRef::pos),
			SOCKET.fieldOf("socket").forGetter(SocketRef::socket)).apply(i, SocketRef::new));

	private static final Codec<Clip> CLIP = RecordCodecBuilder.create(i -> i.group(
			CoreCodecs.POS.fieldOf("host").forGetter(Clip::host),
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
			CoreCodecs.POS.fieldOf("other").forGetter(CableView::otherEnd),
			VEC.fieldOf("from").forGetter(CableView::from),
			VEC.fieldOf("to").forGetter(CableView::to),
			Codec.INT.optionalFieldOf("color", Segment.NO_COLOR).forGetter(CableView::color),
			Codec.BOOL.fieldOf("draws").forGetter(CableView::draws),
			CLIP.listOf().optionalFieldOf("clips", List.of()).forGetter(CableView::clips),
			Codec.BOOL.optionalFieldOf("loose", false).forGetter(CableView::loose)).apply(i, CableView::new)).listOf();

	private CableCodecs() {
	}
}
