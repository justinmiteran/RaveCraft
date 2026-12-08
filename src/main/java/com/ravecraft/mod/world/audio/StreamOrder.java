package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.speaker.ChannelLayout;
import java.util.UUID;

/**
 * Tells a session's owner to start streaming an entry from a position, or to stop.
 *
 * @param sessionId the session
 * @param speakerId the speaker
 * @param start true to start, false to stop
 * @param entryId the entry to stream
 * @param positionMs where to start, in milliseconds
 * @param layout the channels to stream in
 */
public record StreamOrder(int sessionId, UUID speakerId, boolean start, UUID entryId, long positionMs,
		ChannelLayout layout) {
}
