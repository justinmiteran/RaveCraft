package com.ravecraft.mod.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ravecraft.mod.core.dsp.Limiter;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.processor.ProcessorSource;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How the settings of a system processor are saved and sent. Every missing field reads as a fresh one; the records clamp. */
public final class ProcessorCodecs {
	private static final ProcessorOutput OUTPUT0 = ProcessorSettings.DEFAULT.output(0);

	private static final Codec<ProcessorOutput> OUTPUT = RecordCodecBuilder.create(i -> i.group(
			CoreCodecs.named(ProcessorSource.values(), ProcessorSource::id)
					.optionalFieldOf("source", OUTPUT0.source()).forGetter(ProcessorOutput::source),
			Codec.INT.optionalFieldOf("low_cut", OUTPUT0.lowCutHz()).forGetter(ProcessorOutput::lowCutHz),
			Codec.INT.optionalFieldOf("high_cut", OUTPUT0.highCutHz()).forGetter(ProcessorOutput::highCutHz),
			Codec.INT.optionalFieldOf("gain", OUTPUT0.gain()).forGetter(ProcessorOutput::gain),
			Codec.BOOL.optionalFieldOf("muted", OUTPUT0.muted()).forGetter(ProcessorOutput::muted),
			ProcessingCodecs.LIMITER.optionalFieldOf("limiter", Limiter.DEFAULT).forGetter(ProcessorOutput::limiter))
			.apply(i, ProcessorOutput::new));

	/** What is set on a processor, as saved in its block and its item; outputs that cannot be read come back fresh. */
	public static final Codec<ProcessorSettings> SETTINGS = RecordCodecBuilder.create(i -> i.group(
			OUTPUT.listOf(ProcessorSettings.OUTPUTS, ProcessorSettings.OUTPUTS)
					.lenientOptionalFieldOf("outputs", ProcessorSettings.DEFAULT.outputs())
					.forGetter(ProcessorSettings::outputs))
			.apply(i, ProcessorSettings::new));

	/** One output, as sent: the record clamps what a forged packet carries. */
	public static final StreamCodec<ByteBuf, ProcessorOutput> OUTPUT_STREAM = StreamCodec.composite(
			ByteBufCodecs.idMapper(i -> ProcessorSource.values()[Math.floorMod(i, ProcessorSource.values().length)],
					ProcessorSource::ordinal),
			ProcessorOutput::source,
			ByteBufCodecs.VAR_INT, ProcessorOutput::lowCutHz,
			ByteBufCodecs.VAR_INT, ProcessorOutput::highCutHz,
			ByteBufCodecs.VAR_INT, ProcessorOutput::gain,
			ByteBufCodecs.BOOL, ProcessorOutput::muted,
			ProcessingCodecs.LIMITER_STREAM, ProcessorOutput::limiter,
			ProcessorOutput::new);

	/** What is set on a processor, as sent: the records clamp what a forged packet carries. */
	public static final StreamCodec<ByteBuf, ProcessorSettings> SETTINGS_STREAM = StreamCodec.composite(
			OUTPUT_STREAM.apply(ByteBufCodecs.list(ProcessorSettings.OUTPUTS)), ProcessorSettings::outputs,
			ProcessorSettings::new);

	private ProcessorCodecs() {
	}
}
