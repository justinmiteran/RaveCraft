package com.ravecraft.mod.world.cable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ravecraft.mod.core.mixer.AuxSeats;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.Dca;
import com.ravecraft.mod.core.mixer.EffectKind;
import com.ravecraft.mod.core.mixer.EffectSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.OutputProcessing;
import com.ravecraft.mod.core.mixer.ReverbType;
import com.ravecraft.mod.core.mixer.VoieSettings;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How the settings of a mixer block are saved and sent. Every missing field reads as a fresh block's; the records clamp. */
public final class MixerCodecs {
	/** The most voies, Aux, Matrices or effects a block's settings may list. */
	private static final int MAX_LIST = MixerSettings.MAX_ENTRIES;
	private static final VoieSettings VOIE0 = VoieSettings.DEFAULT;
	private static final EffectSettings EFFECT0 = EffectSettings.fresh(0);

	private static final Codec<VoieSettings> VOIE = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("gain", VOIE0.gainDb()).forGetter(VoieSettings::gainDb),
			Codec.BOOL.optionalFieldOf("low_cut", VOIE0.lowCut()).forGetter(VoieSettings::lowCut),
			Codec.INT.optionalFieldOf("low", VOIE0.lowDb()).forGetter(VoieSettings::lowDb),
			Codec.INT.optionalFieldOf("mid", VOIE0.midDb()).forGetter(VoieSettings::midDb),
			Codec.INT.optionalFieldOf("high", VOIE0.highDb()).forGetter(VoieSettings::highDb),
			Codec.INT.optionalFieldOf("balance", VOIE0.balance()).forGetter(VoieSettings::balance),
			Codec.INT.listOf().optionalFieldOf("sends", VOIE0.sends()).forGetter(VoieSettings::sends),
			Codec.BOOL.optionalFieldOf("mute", VOIE0.mute()).forGetter(VoieSettings::mute),
			Codec.INT.optionalFieldOf("fader", VOIE0.faderDb()).forGetter(VoieSettings::faderDb),
			Codec.INT.optionalFieldOf("rev", VOIE0.revDb()).forGetter(VoieSettings::revDb),
			ProcessingCodecs.CODEC.optionalFieldOf("processing", VOIE0.processing()).forGetter(VoieSettings::processing),
			Codec.INT.listOf().optionalFieldOf("effects", VOIE0.effectDb()).forGetter(VoieSettings::effectDb))
			.apply(i, VoieSettings::new));

	private static final Codec<AuxSettings> AUX = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("level", AuxSettings.DEFAULT.levelDb()).forGetter(AuxSettings::levelDb),
			Codec.BOOL.optionalFieldOf("pre_fader", AuxSettings.DEFAULT.preFader()).forGetter(AuxSettings::preFader),
			ProcessingCodecs.OUTPUT.optionalFieldOf("processing", OutputProcessing.DEFAULT)
					.forGetter(AuxSettings::processing),
			Codec.INT.listOf().optionalFieldOf("effects", AuxSettings.DEFAULT.effectDb()).forGetter(AuxSettings::effectDb))
			.apply(i, AuxSettings::new));

	/** The Master section, as saved with its block or in a scene. */
	static final Codec<MasterSettings> MASTER = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("level", MasterSettings.DEFAULT.levelDb()).forGetter(MasterSettings::levelDb),
			Codec.STRING.xmap(ReverbType::byId, ReverbType::id)
					.optionalFieldOf("reverb", MasterSettings.DEFAULT.reverb()).forGetter(MasterSettings::reverb),
			Codec.INT.optionalFieldOf("return", MasterSettings.DEFAULT.returnDb()).forGetter(MasterSettings::returnDb),
			ProcessingCodecs.OUTPUT.optionalFieldOf("processing", OutputProcessing.DEFAULT)
					.forGetter(MasterSettings::processing),
			Codec.INT.listOf().optionalFieldOf("dca", MasterSettings.DEFAULT.dcaDb()).forGetter(MasterSettings::dcaDb))
			.apply(i, MasterSettings::new));

	private static final Codec<MatrixSettings> MATRIX = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("level", MatrixSettings.DEFAULT.levelDb()).forGetter(MatrixSettings::levelDb),
			Codec.INT.optionalFieldOf("master", MatrixSettings.DEFAULT.masterDb()).forGetter(MatrixSettings::masterDb),
			Codec.INT.listOf().optionalFieldOf("auxes", MatrixSettings.DEFAULT.auxDb()).forGetter(MatrixSettings::auxDb))
			.apply(i, MatrixSettings::new));

	private static final Codec<EffectSettings> EFFECT = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.xmap(EffectKind::byId, EffectKind::id)
					.optionalFieldOf("kind", EFFECT0.kind()).forGetter(EffectSettings::kind),
			Codec.STRING.xmap(ReverbType::byId, ReverbType::id)
					.optionalFieldOf("reverb", EFFECT0.reverb()).forGetter(EffectSettings::reverb),
			Codec.INT.optionalFieldOf("time", EFFECT0.timeMs()).forGetter(EffectSettings::timeMs),
			Codec.INT.optionalFieldOf("repeats", EFFECT0.repeats()).forGetter(EffectSettings::repeats),
			Codec.INT.optionalFieldOf("return", EFFECT0.returnDb()).forGetter(EffectSettings::returnDb))
			.apply(i, EffectSettings::new));

	/** Where a mixer block sat when its sends were last numbered. */
	public static final Codec<AuxSeats.Seat> SEAT = RecordCodecBuilder.create(i -> i.group(
			CableCodecs.POS.fieldOf("master").forGetter(AuxSeats.Seat::master),
			Codec.INT.fieldOf("index").forGetter(AuxSeats.Seat::index)).apply(i, AuxSeats.Seat::new));
	/** The settings of a mixer block, as saved in the block and its item. */
	public static final Codec<MixerSettings> SETTINGS = RecordCodecBuilder.create(i -> i.group(
			VOIE.listOf().optionalFieldOf("voies", MixerSettings.DEFAULT.voies()).forGetter(MixerSettings::voies),
			AUX.listOf().optionalFieldOf("auxes", MixerSettings.DEFAULT.auxes()).forGetter(MixerSettings::auxes),
			MATRIX.listOf().optionalFieldOf("matrices", MixerSettings.DEFAULT.matrices()).forGetter(MixerSettings::matrices),
			MASTER.optionalFieldOf("master", MasterSettings.DEFAULT).forGetter(MixerSettings::master),
			EFFECT.listOf().optionalFieldOf("effects", MixerSettings.DEFAULT.effects()).forGetter(MixerSettings::effects))
			.apply(i, MixerSettings::new));

	private static final StreamCodec<ByteBuf, List<Integer>> EFFECT_LEVELS = ByteBufCodecs.VAR_INT
			.apply(ByteBufCodecs.list(VoieSettings.MAX_EFFECTS));

	private static final StreamCodec<ByteBuf, VoieSettings> VOIE_STREAM = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, VoieSettings::gainDb,
			ByteBufCodecs.BOOL, VoieSettings::lowCut,
			ByteBufCodecs.VAR_INT, VoieSettings::lowDb,
			ByteBufCodecs.VAR_INT, VoieSettings::midDb,
			ByteBufCodecs.VAR_INT, VoieSettings::highDb,
			ByteBufCodecs.VAR_INT, VoieSettings::balance,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(VoieSettings.MAX_SENDS)), VoieSettings::sends,
			ByteBufCodecs.BOOL, VoieSettings::mute,
			ByteBufCodecs.VAR_INT, VoieSettings::faderDb,
			ByteBufCodecs.VAR_INT, VoieSettings::revDb,
			ProcessingCodecs.STREAM_CODEC, VoieSettings::processing,
			EFFECT_LEVELS, VoieSettings::effectDb,
			VoieSettings::new);

	/** The Master section, as sent. */
	static final StreamCodec<ByteBuf, MasterSettings> MASTER_STREAM = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, MasterSettings::levelDb,
			ByteBufCodecs.VAR_INT.map(ReverbType::byIndex, ReverbType::ordinal), MasterSettings::reverb,
			ByteBufCodecs.VAR_INT, MasterSettings::returnDb,
			ProcessingCodecs.OUTPUT_STREAM, MasterSettings::processing,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(Dca.COUNT)), MasterSettings::dcaDb,
			MasterSettings::new);

	private static final StreamCodec<ByteBuf, AuxSettings> AUX_STREAM = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, AuxSettings::levelDb,
			ByteBufCodecs.BOOL, AuxSettings::preFader,
			ProcessingCodecs.OUTPUT_STREAM, AuxSettings::processing,
			EFFECT_LEVELS, AuxSettings::effectDb,
			AuxSettings::new);

	private static final StreamCodec<ByteBuf, MatrixSettings> MATRIX_STREAM = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, MatrixSettings::levelDb,
			ByteBufCodecs.VAR_INT, MatrixSettings::masterDb,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(VoieSettings.MAX_SENDS)), MatrixSettings::auxDb,
			MatrixSettings::new);

	private static final StreamCodec<ByteBuf, EffectSettings> EFFECT_STREAM = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(EffectKind::byIndex, EffectKind::ordinal), EffectSettings::kind,
			ByteBufCodecs.VAR_INT.map(ReverbType::byIndex, ReverbType::ordinal), EffectSettings::reverb,
			ByteBufCodecs.VAR_INT, EffectSettings::timeMs,
			ByteBufCodecs.VAR_INT, EffectSettings::repeats,
			ByteBufCodecs.VAR_INT, EffectSettings::returnDb,
			EffectSettings::new);

	/** The settings of a mixer block, as sent: lists are capped and the records clamp what a forged packet carries. */
	public static final StreamCodec<ByteBuf, MixerSettings> SETTINGS_STREAM = StreamCodec.composite(
			VOIE_STREAM.apply(ByteBufCodecs.list(MAX_LIST)), MixerSettings::voies,
			AUX_STREAM.apply(ByteBufCodecs.list(MAX_LIST)), MixerSettings::auxes,
			MATRIX_STREAM.apply(ByteBufCodecs.list(MAX_LIST)), MixerSettings::matrices,
			MASTER_STREAM, MixerSettings::master,
			EFFECT_STREAM.apply(ByteBufCodecs.list(MAX_LIST)), MixerSettings::effects,
			MixerSettings::new);

	private MixerCodecs() {
	}
}
