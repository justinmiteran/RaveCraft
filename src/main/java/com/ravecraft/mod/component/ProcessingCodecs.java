package com.ravecraft.mod.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ravecraft.mod.core.mixer.Compressor;
import com.ravecraft.mod.core.mixer.EqBand;
import com.ravecraft.mod.core.mixer.Gate;
import com.ravecraft.mod.core.mixer.Limiter;
import com.ravecraft.mod.core.mixer.OutputProcessing;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How the treatments of a digital mixer's voies and outputs are saved and sent. Every missing field reads as a fresh one; the records clamp. */
final class ProcessingCodecs {
	private static final EqBand BAND0 = EqBand.fresh(0);

	private static final Codec<Gate> GATE = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("on", Gate.DEFAULT.on()).forGetter(Gate::on),
			Codec.INT.optionalFieldOf("threshold", Gate.DEFAULT.thresholdDb()).forGetter(Gate::thresholdDb),
			Codec.INT.optionalFieldOf("depth", Gate.DEFAULT.depthDb()).forGetter(Gate::depthDb))
			.apply(i, Gate::new));
	private static final StreamCodec<ByteBuf, Gate> GATE_STREAM = StreamCodec.composite(
			ByteBufCodecs.BOOL, Gate::on,
			ByteBufCodecs.VAR_INT, Gate::thresholdDb,
			ByteBufCodecs.VAR_INT, Gate::depthDb,
			Gate::new);

	private static final Codec<Compressor> COMP = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("on", Compressor.DEFAULT.on()).forGetter(Compressor::on),
			Codec.INT.optionalFieldOf("threshold", Compressor.DEFAULT.thresholdDb()).forGetter(Compressor::thresholdDb),
			Codec.INT.optionalFieldOf("ratio", Compressor.DEFAULT.ratioTenths()).forGetter(Compressor::ratioTenths),
			Codec.INT.optionalFieldOf("attack", Compressor.DEFAULT.attackMs()).forGetter(Compressor::attackMs),
			Codec.INT.optionalFieldOf("release", Compressor.DEFAULT.releaseMs()).forGetter(Compressor::releaseMs),
			Codec.INT.optionalFieldOf("makeup", Compressor.DEFAULT.makeupDb()).forGetter(Compressor::makeupDb))
			.apply(i, Compressor::new));
	private static final StreamCodec<ByteBuf, Compressor> COMP_STREAM = StreamCodec.composite(
			ByteBufCodecs.BOOL, Compressor::on,
			ByteBufCodecs.VAR_INT, Compressor::thresholdDb,
			ByteBufCodecs.VAR_INT, Compressor::ratioTenths,
			ByteBufCodecs.VAR_INT, Compressor::attackMs,
			ByteBufCodecs.VAR_INT, Compressor::releaseMs,
			ByteBufCodecs.VAR_INT, Compressor::makeupDb,
			Compressor::new);

	private static final Codec<EqBand> BAND = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("hz", BAND0.hz()).forGetter(EqBand::hz),
			Codec.INT.optionalFieldOf("gain", BAND0.gainDb()).forGetter(EqBand::gainDb),
			Codec.INT.optionalFieldOf("q", BAND0.qHundredths()).forGetter(EqBand::qHundredths),
			Codec.BOOL.optionalFieldOf("shelf", BAND0.shelf()).forGetter(EqBand::shelf))
			.apply(i, EqBand::new));
	private static final StreamCodec<ByteBuf, EqBand> BAND_STREAM = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, EqBand::hz,
			ByteBufCodecs.VAR_INT, EqBand::gainDb,
			ByteBufCodecs.VAR_INT, EqBand::qHundredths,
			ByteBufCodecs.BOOL, EqBand::shelf,
			EqBand::new);

	/** A limiter, as saved. */
	static final Codec<Limiter> LIMITER = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("on", Limiter.DEFAULT.on()).forGetter(Limiter::on),
			Codec.INT.optionalFieldOf("threshold", Limiter.DEFAULT.thresholdDb()).forGetter(Limiter::thresholdDb),
			Codec.INT.optionalFieldOf("release", Limiter.DEFAULT.releaseMs()).forGetter(Limiter::releaseMs))
			.apply(i, Limiter::new));
	/** A limiter, as sent. */
	static final StreamCodec<ByteBuf, Limiter> LIMITER_STREAM = StreamCodec.composite(
			ByteBufCodecs.BOOL, Limiter::on,
			ByteBufCodecs.VAR_INT, Limiter::thresholdDb,
			ByteBufCodecs.VAR_INT, Limiter::releaseMs,
			Limiter::new);

	/** The treatments, as saved with their voie. */
	static final Codec<VoieProcessing> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("cut", VoieProcessing.DEFAULT.cutHz()).forGetter(VoieProcessing::cutHz),
			GATE.optionalFieldOf("gate", Gate.DEFAULT).forGetter(VoieProcessing::gate),
			COMP.optionalFieldOf("comp", Compressor.DEFAULT).forGetter(VoieProcessing::comp),
			BAND.listOf().optionalFieldOf("bands", VoieProcessing.DEFAULT.bands()).forGetter(VoieProcessing::bands),
			Codec.INT.optionalFieldOf("dcas", VoieProcessing.DEFAULT.dcas()).forGetter(VoieProcessing::dcas))
			.apply(i, VoieProcessing::new));
	/** The treatments, as sent. */
	static final StreamCodec<ByteBuf, VoieProcessing> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, VoieProcessing::cutHz,
			GATE_STREAM, VoieProcessing::gate,
			COMP_STREAM, VoieProcessing::comp,
			BAND_STREAM.apply(ByteBufCodecs.list(VoieProcessing.BANDS)), VoieProcessing::bands,
			ByteBufCodecs.VAR_INT, VoieProcessing::dcas,
			VoieProcessing::new);

	/** The treatments of an output, as saved with it. */
	static final Codec<OutputProcessing> OUTPUT = RecordCodecBuilder.create(i -> i.group(
			BAND.listOf().optionalFieldOf("bands", OutputProcessing.DEFAULT.bands()).forGetter(OutputProcessing::bands),
			LIMITER.optionalFieldOf("limiter", Limiter.DEFAULT).forGetter(OutputProcessing::limiter))
			.apply(i, OutputProcessing::new));
	/** The treatments of an output, as sent. */
	static final StreamCodec<ByteBuf, OutputProcessing> OUTPUT_STREAM = StreamCodec.composite(
			BAND_STREAM.apply(ByteBufCodecs.list(VoieProcessing.BANDS)), OutputProcessing::bands,
			LIMITER_STREAM, OutputProcessing::limiter,
			OutputProcessing::new);

	private ProcessingCodecs() {
	}
}
