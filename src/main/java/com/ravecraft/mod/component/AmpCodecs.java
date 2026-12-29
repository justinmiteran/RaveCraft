package com.ravecraft.mod.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.AmpTrips;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.amp.LoadState;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How the settings, the protection and the loads of an amplifier are saved and sent. */
public final class AmpCodecs {
	private static final Codec<AmpMode> MODE = CoreCodecs.named(AmpMode.values(), AmpMode::id);
	private static final Codec<Integer> GAIN = Codec.intRange(AmpSettings.GAIN_OFF, AmpSettings.MAX_GAIN);

	private static final StreamCodec<ByteBuf, AmpMode> MODE_STREAM =
			ByteBufCodecs.idMapper(i -> AmpMode.values()[Math.floorMod(i, AmpMode.values().length)], AmpMode::ordinal);

	/**
	 * The fields of what is set on an amplifier; each missing one reads as a freshly placed amplifier's. Pair A-B and
	 * channels A and B keep the names of the two-channel saves.
	 */
	public static final MapCodec<AmpSettings> SETTINGS_FIELDS = RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.BOOL.optionalFieldOf("on", AmpSettings.DEFAULT.on()).forGetter(AmpSettings::on),
			MODE.optionalFieldOf("mode", AmpMode.STEREO).forGetter(s -> s.mode(0)),
			MODE.optionalFieldOf("mode_cd", AmpMode.STEREO).forGetter(s -> s.mode(1)),
			GAIN.optionalFieldOf("gain_a", AmpSettings.MAX_GAIN).forGetter(s -> s.gain(0)),
			GAIN.optionalFieldOf("gain_b", AmpSettings.MAX_GAIN).forGetter(s -> s.gain(1)),
			GAIN.optionalFieldOf("gain_c", AmpSettings.MAX_GAIN).forGetter(s -> s.gain(2)),
			GAIN.optionalFieldOf("gain_d", AmpSettings.MAX_GAIN).forGetter(s -> s.gain(3)))
			.apply(i, (on, ab, cd, a, b, c, d) -> new AmpSettings(on, List.of(ab, cd), List.of(a, b, c, d))));

	/** What is set on an amplifier, as saved in its block and its item. */
	public static final Codec<AmpSettings> SETTINGS = SETTINGS_FIELDS.codec();

	/** What is set on an amplifier, as sent, in fixed fields: the record clamps the gains a forged packet carries. */
	public static final StreamCodec<ByteBuf, AmpSettings> SETTINGS_STREAM = StreamCodec.composite(
			ByteBufCodecs.BOOL, AmpSettings::on,
			MODE_STREAM, s -> s.mode(0),
			MODE_STREAM, s -> s.mode(1),
			ByteBufCodecs.VAR_INT, s -> s.gain(0),
			ByteBufCodecs.VAR_INT, s -> s.gain(1),
			ByteBufCodecs.VAR_INT, s -> s.gain(2),
			ByteBufCodecs.VAR_INT, s -> s.gain(3),
			(on, ab, cd, a, b, c, d) -> new AmpSettings(on, List.of(ab, cd), List.of(a, b, c, d)));

	/** Which channels of an amplifier tripped their protection, as saved in its block; A and B keep their old names. */
	public static final Codec<AmpTrips> TRIPS = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("a", false).forGetter(t -> t.channel(0)),
			Codec.BOOL.optionalFieldOf("b", false).forGetter(t -> t.channel(1)),
			Codec.BOOL.optionalFieldOf("c", false).forGetter(t -> t.channel(2)),
			Codec.BOOL.optionalFieldOf("d", false).forGetter(t -> t.channel(3)))
			.apply(i, (a, b, c, d) -> new AmpTrips(List.of(a, b, c, d))));

	/** The load of an amplifier channel, as sent to clients. */
	public static final Codec<ChannelLoad> LOAD = RecordCodecBuilder.create(i -> i.group(
			Codec.DOUBLE.fieldOf("demand").forGetter(ChannelLoad::demandWatts),
			Codec.DOUBLE.fieldOf("available").forGetter(ChannelLoad::availableWatts),
			CoreCodecs.named(LoadState.values(), LoadState::id).fieldOf("state").forGetter(ChannelLoad::state))
			.apply(i, ChannelLoad::new));

	private AmpCodecs() {
	}
}
