package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.queue.QueueEntry;
import com.ravecraft.mod.core.queue.RepeatMode;
import com.ravecraft.mod.core.queue.SpeakerQueue;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.core.speaker.SpeakerSettings;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Applies the requests of a speaker's screen to the speaker the player can control; {@link SpeakerPlayback} plays
 * the result. Server thread only.
 */
public final class SpeakerCommands {
	/** What the speaker screen asks a speaker to do. */
	public enum Command {
		PLAY, PAUSE, NEXT, REMOVE, CLEAR, PREVIOUS, SEEK, VOLUME, POWER, REPEAT, SHUFFLE, MOVE, LAYOUT
	}

	/**
	 * A track a player adds to a queue: its id and its title, never a file path.
	 *
	 * @param entryId the id the client chose
	 * @param title the title shown
	 */
	public record NewEntry(UUID entryId, String title) {
	}

	/** What a command does to a speaker, given its entry and its value. */
	@FunctionalInterface
	private interface Handler {
		void apply(SpeakerHandle speaker, @Nullable UUID entryId, long value);
	}

	private static final Map<Command, Handler> HANDLERS = handlers();

	private SpeakerCommands() {
	}

	/**
	 * Appends tracks offered by {@code player}, who owns them. Ignored out of reach.
	 *
	 * @param player the player
	 * @param speakerId the speaker
	 * @param added the tracks offered
	 */
	public static void add(ServerPlayer player, UUID speakerId, List<NewEntry> added) {
		SpeakerHandle speaker = speakerInReach(player, speakerId);
		if (speaker == null) {
			return;
		}
		String name = player.getName().getString();
		List<QueueEntry> entries = new ArrayList<>();
		for (NewEntry entry : added) {
			entries.add(new QueueEntry(entry.entryId(), player.getUUID(), name, entry.title()));
		}
		speaker.setQueue(speaker.queue().add(entries, SpeakerTransport.RNG));
	}

	/**
	 * A command about no entry and without {@code value} (PLAY, PAUSE, NEXT, CLEAR, PREVIOUS).
	 *
	 * @param player the player
	 * @param speakerId the speaker
	 * @param command the command
	 */
	public static void command(ServerPlayer player, UUID speakerId, Command command) {
		command(player, speakerId, command, null, 0);
	}

	/**
	 * A command about no entry, with a value (SEEK, VOLUME, POWER, REPEAT, SHUFFLE).
	 *
	 * @param player the player
	 * @param speakerId the speaker
	 * @param command the command
	 * @param value the command's value
	 */
	public static void command(ServerPlayer player, UUID speakerId, Command command, long value) {
		command(player, speakerId, command, null, value);
	}

	/**
	 * A command about one entry, without {@code value} (REMOVE).
	 *
	 * @param player the player
	 * @param speakerId the speaker
	 * @param command the command
	 * @param entryId the entry it is about
	 */
	public static void command(ServerPlayer player, UUID speakerId, Command command, UUID entryId) {
		command(player, speakerId, command, entryId, 0);
	}

	/**
	 * Applies a player's command; {@code value} is the argument of SEEK (ms), VOLUME, POWER, REPEAT (mode ordinal),
	 * SHUFFLE and MOVE (index among what is still to play), validated here. Ignored out of reach.
	 *
	 * @param player the player
	 * @param speakerId the speaker
	 * @param command the command
	 * @param entryId the entry it is about, or null
	 * @param value the command's value
	 */
	public static void command(ServerPlayer player, UUID speakerId, Command command, @Nullable UUID entryId,
			long value) {
		SpeakerHandle speaker = speakerInReach(player, speakerId);
		Handler handler = HANDLERS.get(command);
		if (speaker != null && handler != null) {
			handler.apply(speaker, entryId, value);
		}
	}

	/** What each command does. */
	private static Map<Command, Handler> handlers() {
		Map<Command, Handler> h = new EnumMap<>(Command.class);
		h.put(Command.PLAY, (s, id, v) -> play(s));
		h.put(Command.PAUSE, (s, id, v) -> transport(s).pause(s));
		h.put(Command.NEXT, (s, id, v) -> transport(s).advance(s, false));
		h.put(Command.PREVIOUS, (s, id, v) -> transport(s).previous(s));
		h.put(Command.REMOVE, (s, id, v) -> queued(s, id).ifPresent(e -> transport(s).removeEntry(s, e)));
		h.put(Command.CLEAR, (s, id, v) -> transport(s).clear(s));
		h.put(Command.SEEK, (s, id, v) -> seek(s, v));
		h.put(Command.VOLUME, (s, id, v) -> volume(s, v));
		h.put(Command.POWER, (s, id, v) -> power(s, v != 0));
		h.put(Command.REPEAT, (s, id, v) -> repeat(s, v));
		h.put(Command.SHUFFLE, (s, id, v) -> shuffle(s, v != 0));
		h.put(Command.MOVE, (s, id, v) -> queued(s, id).ifPresent(e -> move(s, e, v)));
		h.put(Command.LAYOUT, (s, id, v) -> layout(s, v));
		return h;
	}

	/** The playback of the server {@code speaker} is on. */
	private static SpeakerPlayback playback(SpeakerHandle speaker) {
		return SpeakerPlayback.of(speaker.level().getServer());
	}

	private static SpeakerTransport transport(SpeakerHandle speaker) {
		return SpeakerTransport.of(speaker.level().getServer());
	}

	/** {@code entryId}, when it names an entry of the speaker's queue. */
	private static Optional<UUID> queued(SpeakerHandle speaker, @Nullable UUID entryId) {
		return Optional.ofNullable(entryId).filter(id -> speaker.queue().entry(id).isPresent());
	}

	private static void play(SpeakerHandle speaker) {
		if (!playback(speaker).isPlaying(speaker.id())) {
			transport(speaker).retryUnreadable(speaker);
			transport(speaker).play(speaker);
		}
	}

	private static void volume(SpeakerHandle speaker, long value) {
		setVolume(speaker, Math.clamp(value, SpeakerSettings.MIN_VOLUME, SpeakerSettings.MAX_VOLUME));
		SpeakerHostNotices.of(speaker.level().getServer()).notice(speaker.id());
		AudioParts.of(speaker.level().getServer()).watchers().markDirty(speaker.id());
	}

	private static void power(SpeakerHandle speaker, boolean on) {
		if (on != speaker.powered()) {
			togglePower(speaker);
			SpeakerHostNotices.of(speaker.level().getServer()).notice(speaker.id());
			AudioParts.of(speaker.level().getServer()).watchers().markDirty(speaker.id());
		}
	}

	private static void repeat(SpeakerHandle speaker, long mode) {
		if (mode >= 0 && mode < RepeatMode.values().length) {
			speaker.setQueue(speaker.queue().withRepeat(RepeatMode.values()[(int) mode]));
		}
	}

	/** Media player only: keeps the layout, and restarts a playing stream at the same position under it. */
	private static void layout(SpeakerHandle speaker, long ordinal) {
		if (speaker.kind().isPresent() || ordinal < 0 || ordinal >= ChannelLayout.values().length) {
			return;
		}
		boolean playing = playback(speaker).isPlaying(speaker.id());
		if (playing) {
			transport(speaker).pause(speaker);
		}
		ChannelLayout layout = ChannelLayout.values()[(int) ordinal];
		if (speaker instanceof BlockHandle block) {
			block.speaker().setLayout(layout);
		} else {
			speaker.setData(speaker.data().withSettings(speaker.data().settings().withLayout(layout)));
		}
		if (playing) {
			transport(speaker).play(speaker);
		}
		StreamOutputNotices.of(speaker.level().getServer()).systemChanged(speaker.id());
		AudioParts.of(speaker.level().getServer()).watchers().markDirty(speaker.id());
	}

	private static void shuffle(SpeakerHandle speaker, boolean on) {
		SpeakerQueue queue = speaker.queue();
		if (on != queue.shuffle()) {
			speaker.setQueue(queue.withShuffle(on, SpeakerTransport.RNG));
		}
	}

	private static void move(SpeakerHandle speaker, UUID entryId, long index) {
		int clamped = (int) Math.clamp(index, 0, SpeakerQueue.MAX_ENTRIES);
		speaker.setQueue(speaker.queue().move(entryId, clamped));
	}

	/** Moves the current entry to {@code value} ms, clamped to its duration; ignored while that is unknown. */
	private static void seek(SpeakerHandle speaker, long value) {
		SpeakerQueue queue = speaker.queue();
		Optional<QueueEntry> current = queue.current().flatMap(queue::entry);
		if (current.isEmpty() || current.get().durationMs() < 0) {
			return;
		}
		long position = Math.clamp(value, 0, current.get().durationMs());
		boolean wasPlaying = transport(speaker).stop(speaker);
		speaker.setQueue(queue.withPosition(position));
		if (wasPlaying) {
			transport(speaker).play(speaker);
		}
	}

	/** A block also sends the new volume to everyone tracking it: listeners read it from their copy of the block. */
	private static void setVolume(SpeakerHandle speaker, int volume) {
		if (speaker instanceof BlockHandle block) {
			block.speaker().setVolume(volume);
		} else {
			speaker.setData(speaker.data().withSettings(speaker.data().settings().withVolume(volume)));
		}
	}

	/** A block keeps its POWERED property in sync, and pauses itself when switched off. */
	private static void togglePower(SpeakerHandle speaker) {
		if (speaker instanceof BlockHandle block) {
			block.speaker().togglePower();
			return;
		}
		speaker.setData(speaker.data().withSettings(speaker.data().settings().togglePower()));
		if (!speaker.powered()) {
			transport(speaker).pause(speaker);
		}
	}

	/** Speaker {@code speakerId}, when {@code player} can control it, or null. */
	private static @Nullable SpeakerHandle speakerInReach(ServerPlayer player, UUID speakerId) {
		return SpeakerHosts.of(player.level().getServer()).handle(speakerId).filter(h -> h.canControl(player)).orElse(null);
	}
}
