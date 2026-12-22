package com.ravecraft.mod.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.Arrays;
import java.util.function.Function;
import net.minecraft.core.BlockPos;

/** How the plain values of core are saved, shared by the codecs of the settings and of the cables. */
public final class CoreCodecs {
	/** A device's position, saved as a block position. */
	public static final Codec<DevicePos> POS = BlockPos.CODEC.xmap(
			pos -> new DevicePos(pos.getX(), pos.getY(), pos.getZ()), pos -> new BlockPos(pos.x(), pos.y(), pos.z()));

	private CoreCodecs() {
	}

	/**
	 * A value among a few, saved by name.
	 *
	 * @param values the values
	 * @param name the name of a value
	 * @param <T> their type
	 * @return the codec, which fails on an unknown name
	 */
	public static <T> Codec<T> named(T[] values, Function<T, String> name) {
		return Codec.STRING.comapFlatMap(text -> Arrays.stream(values).filter(v -> name.apply(v).equals(text))
				.findFirst().map(DataResult::success).orElseGet(() -> DataResult.error(() -> "Unknown name " + text)), name);
	}
}
