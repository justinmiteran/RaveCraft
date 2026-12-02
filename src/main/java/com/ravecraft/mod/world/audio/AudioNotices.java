package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.world.Entrypoints;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/**
 * What the speakers tell players. The game says what happened; the network package, which implements this, turns it
 * into packets. A player whose client cannot receive it is skipped.
 */
public interface AudioNotices {
	/** The implementation the mod declares as its {@code ravecraft:notices} entrypoint. */
	AudioNotices SENT = Entrypoints.single(Entrypoints.NOTICES, AudioNotices.class);

	/**
	 * Tells what a session plays.
	 *
	 * @param to the player told
	 * @param notice what it plays
	 */
	void nowPlaying(ServerPlayer to, NowPlayingNotice notice);

	/**
	 * Tells where a playing speaker is.
	 *
	 * @param to the player told
	 * @param notice where it is
	 */
	void speakerHost(ServerPlayer to, SpeakerHostNotice notice);

	/**
	 * Tells which speakers a playing media player sounds from.
	 *
	 * @param to the player told
	 * @param notice its speakers
	 */
	void streamOutputs(ServerPlayer to, StreamOutputsNotice notice);

	/**
	 * Tells a session's owner to start or stop streaming.
	 *
	 * @param to the owner
	 * @param order what to do
	 */
	void streamOrder(ServerPlayer to, StreamOrder order);

	/**
	 * Tells a player that their track was taken off a queue.
	 *
	 * @param to the player told
	 * @param title the track's title
	 */
	void trackRemoved(ServerPlayer to, String title);

	/**
	 * Tells a player that the screen of a speaker must close.
	 *
	 * @param to the player told
	 * @param speakerId the speaker
	 */
	void speakerClosed(ServerPlayer to, UUID speakerId);

	/**
	 * Tells a watcher what a speaker's screen shows.
	 *
	 * @param to the watcher
	 * @param state the state of the speaker
	 */
	void speakerState(ServerPlayer to, SpeakerState state);

	/**
	 * Tells a listener that a session ended.
	 *
	 * @param to the listener
	 * @param sessionId the session
	 * @param drain true to let what was received play out
	 */
	void sessionEnd(ServerPlayer to, int sessionId, boolean drain);
}
