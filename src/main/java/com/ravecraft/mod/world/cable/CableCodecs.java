package com.ravecraft.mod.world.cable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/** How the values of the cables (sockets, clips, segments, loose cables) and the views of a device are saved and sent. */
public final class CableCodecs {
	static final Codec<DevicePos> POS = BlockPos.CODEC.xmap(CableDevice::pos, CableDevice::blockPos);
	private static final Codec<Integer> SOCKET = Codec.intRange(0, Device.MAX_SOCKETS - 1);
	static final Codec<SpeakerKind> KIND = named(SpeakerKind.values(), SpeakerKind::id);
	static final Codec<Facing4> FACING =
			named(Facing4.values(), facing -> facing.name().toLowerCase(Locale.ROOT));
	static final Codec<AmpModel> AMP_MODEL = named(AmpModel.values(), AmpModel::id);
	static final Codec<MixerModel> MIXER_MODEL = named(MixerModel.values(), model -> model.name().toLowerCase(Locale.ROOT));
	private static final Codec<AmpMode> AMP_MODE = named(AmpMode.values(), AmpMode::id);
	private static final Codec<Integer> GAIN = Codec.intRange(AmpSettings.GAIN_OFF, AmpSettings.MAX_GAIN);

	/** What is set on an amplifier; each missing field reads as a freshly placed amplifier's. */
	static final MapCodec<AmpSettings> AMP_SETTINGS_FIELDS = RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.BOOL.optionalFieldOf("on", AmpSettings.DEFAULT.on()).forGetter(AmpSettings::on),
			AMP_MODE.optionalFieldOf("mode", AmpSettings.DEFAULT.mode()).forGetter(AmpSettings::mode),
			GAIN.optionalFieldOf("gain_a", AmpSettings.DEFAULT.gainA()).forGetter(AmpSettings::gainA),
			GAIN.optionalFieldOf("gain_b", AmpSettings.DEFAULT.gainB()).forGetter(AmpSettings::gainB))
			.apply(i, AmpSettings::new));

	/** What is set on an amplifier, as saved in its block and its item. */
	public static final Codec<AmpSettings> AMP_SETTINGS = AMP_SETTINGS_FIELDS.codec();

	/** What is set on an amplifier, as sent: the record clamps the gains a forged packet carries. */
	public static final StreamCodec<ByteBuf, AmpSettings> AMP_SETTINGS_STREAM = StreamCodec.composite(
			ByteBufCodecs.BOOL, AmpSettings::on,
			ByteBufCodecs.idMapper(i -> AmpMode.values()[Math.floorMod(i, AmpMode.values().length)], AmpMode::ordinal),
			AmpSettings::mode,
			ByteBufCodecs.VAR_INT, AmpSettings::gainA,
			ByteBufCodecs.VAR_INT, AmpSettings::gainB,
			AmpSettings::new);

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

	/** A codec of {@code values} by their name. */
	static <T> Codec<T> named(T[] values, Function<T, String> name) {
		return Codec.STRING.comapFlatMap(text -> Arrays.stream(values).filter(v -> name.apply(v).equals(text))
				.findFirst().map(DataResult::success).orElseGet(() -> DataResult.error(() -> "Unknown name " + text)), name);
	}
}
