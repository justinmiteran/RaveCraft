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
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How the settings, the protection and the loads of an amplifier are saved and sent. */
public final class AmpCodecs {
	private static final Codec<AmpMode> MODE = CoreCodecs.named(AmpMode.values(), AmpMode::id);
	private static final Codec<Integer> GAIN = Codec.intRange(AmpSettings.GAIN_OFF, AmpSettings.MAX_GAIN);

	/** The fields of what is set on an amplifier; each missing one reads as a freshly placed amplifier's. */
	public static final MapCodec<AmpSettings> SETTINGS_FIELDS = RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.BOOL.optionalFieldOf("on", AmpSettings.DEFAULT.on()).forGetter(AmpSettings::on),
			MODE.optionalFieldOf("mode", AmpSettings.DEFAULT.mode()).forGetter(AmpSettings::mode),
			GAIN.optionalFieldOf("gain_a", AmpSettings.DEFAULT.gainA()).forGetter(AmpSettings::gainA),
			GAIN.optionalFieldOf("gain_b", AmpSettings.DEFAULT.gainB()).forGetter(AmpSettings::gainB))
			.apply(i, AmpSettings::new));

	/** What is set on an amplifier, as saved in its block and its item. */
	public static final Codec<AmpSettings> SETTINGS = SETTINGS_FIELDS.codec();

	/** What is set on an amplifier, as sent: the record clamps the gains a forged packet carries. */
	public static final StreamCodec<ByteBuf, AmpSettings> SETTINGS_STREAM = StreamCodec.composite(
			ByteBufCodecs.BOOL, AmpSettings::on,
			ByteBufCodecs.idMapper(i -> AmpMode.values()[Math.floorMod(i, AmpMode.values().length)], AmpMode::ordinal),
			AmpSettings::mode,
			ByteBufCodecs.VAR_INT, AmpSettings::gainA,
			ByteBufCodecs.VAR_INT, AmpSettings::gainB,
			AmpSettings::new);

	/** Which channels of an amplifier tripped their protection, as saved in its block. */
	public static final Codec<AmpTrips> TRIPS = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("a", false).forGetter(AmpTrips::a),
			Codec.BOOL.optionalFieldOf("b", false).forGetter(AmpTrips::b)).apply(i, AmpTrips::new));

	/** The load of an amplifier channel, as sent to clients. */
	public static final Codec<ChannelLoad> LOAD = RecordCodecBuilder.create(i -> i.group(
			Codec.DOUBLE.fieldOf("demand").forGetter(ChannelLoad::demandWatts),
			Codec.DOUBLE.fieldOf("available").forGetter(ChannelLoad::availableWatts),
			CoreCodecs.named(LoadState.values(), LoadState::id).fieldOf("state").forGetter(ChannelLoad::state))
			.apply(i, ChannelLoad::new));

	private AmpCodecs() {
	}
}
