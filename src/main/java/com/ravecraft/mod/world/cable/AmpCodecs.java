package com.ravecraft.mod.world.cable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ravecraft.mod.core.amp.AmpTrips;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.amp.LoadState;

/** How the protection and the loads of an amplifier are saved and sent. */
public final class AmpCodecs {
	/** Which channels of an amplifier tripped their protection, as saved in its block. */
	public static final Codec<AmpTrips> TRIPS = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("a", false).forGetter(AmpTrips::a),
			Codec.BOOL.optionalFieldOf("b", false).forGetter(AmpTrips::b)).apply(i, AmpTrips::new));

	/** The load of an amplifier channel, as sent to clients. */
	public static final Codec<ChannelLoad> LOAD = RecordCodecBuilder.create(i -> i.group(
			Codec.DOUBLE.fieldOf("demand").forGetter(ChannelLoad::demandWatts),
			Codec.DOUBLE.fieldOf("available").forGetter(ChannelLoad::availableWatts),
			CableCodecs.named(LoadState.values(), LoadState::id).fieldOf("state").forGetter(ChannelLoad::state))
			.apply(i, ChannelLoad::new));

	private AmpCodecs() {
	}
}
