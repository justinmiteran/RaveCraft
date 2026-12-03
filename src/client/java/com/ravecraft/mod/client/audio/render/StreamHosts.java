package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.network.payload.SpeakerHostPayload;
import com.ravecraft.mod.network.payload.StreamOutputsPayload;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Where the speakers of a connection play from, as its server last said: what the renderer reads of a connection. */
public interface StreamHosts {
	/**
	 * The last host notice received for speaker {@code speakerId}, if any.
	 *
	 * @param speakerId the speaker
	 * @return the notice, or empty
	 */
	Optional<SpeakerHostPayload> host(UUID speakerId);

	/**
	 * Where speaker {@code speakerId} sounds from in {@code level}.
	 *
	 * @param speakerId the speaker
	 * @param level the client level, or null
	 * @return the position, or null when unknown, in another dimension or not loaded here
	 */
	@Nullable Vec3 position(UUID speakerId, @Nullable Level level);

	/**
	 * The last outputs received for media player {@code speakerId}, if any.
	 *
	 * @param speakerId the media player
	 * @return the notice, or empty
	 */
	Optional<StreamOutputsPayload> outputs(UUID speakerId);
}
