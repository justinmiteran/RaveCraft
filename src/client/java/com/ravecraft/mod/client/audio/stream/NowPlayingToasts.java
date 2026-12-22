package com.ravecraft.mod.client.audio.stream;

import com.ravecraft.mod.client.audio.render.AcousticRenderer;
import com.ravecraft.mod.client.options.RaveCraftOptions;
import com.ravecraft.mod.core.notify.FollowedSource.Heard;
import com.ravecraft.mod.core.notify.FollowedSource;
import com.ravecraft.mod.network.payload.NowPlayingPayload;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * The "Now playing" toast: once a second, joins what the server said each session plays with the gain it is heard
 * at, and announces the tracks of the speaker heard loudest ({@link FollowedSource}). Lives as long as the
 * connection. Client thread only.
 */
public final class NowPlayingToasts {
	private static final int CHECK_TICKS = 20;
	private static final int MAX_NOTICES = 64;

	/** What each session plays, oldest first, dropped when it ends. */
	private final Map<Integer, NowPlayingPayload> notices = new LinkedHashMap<>();
	private final FollowedSource followed = new FollowedSource();
	private final AcousticRenderer renderer;
	private final Supplier<Optional<UUID>> openSpeaker;
	private int ticks;

	/**
	 * The toasts of a connection whose streams {@code renderer} plays.
	 *
	 * @param renderer what tells how loud each stream is heard
	 * @param openSpeaker the speaker whose screen is open: its tracks need no toast
	 */
	public NowPlayingToasts(AcousticRenderer renderer, Supplier<Optional<UUID>> openSpeaker) {
		this.renderer = renderer;
		this.openSpeaker = openSpeaker;
	}

	/**
	 * Remembers what session {@code notice} plays, the latest notices only.
	 *
	 * @param notice what a session now plays
	 */
	public void onNotice(NowPlayingPayload notice) {
		notices.remove(notice.sessionId());
		notices.put(notice.sessionId(), notice);
		if (notices.size() > MAX_NOTICES) {
			notices.remove(notices.keySet().iterator().next());
		}
	}

	/**
	 * Session {@code sessionId} ended: forgets its notice.
	 *
	 * @param sessionId the session that ended
	 */
	public void onSessionEnd(int sessionId) {
		notices.remove(sessionId);
	}

	/**
	 * Every few ticks, shows a toast when the player starts following another heard speaker.
	 *
	 * @param client the client
	 */
	public void tick(Minecraft client) {
		if (++ticks < CHECK_TICKS) {
			return;
		}
		ticks = 0;
		if (client.level == null || !RaveCraftOptions.notifications().get().nowPlaying()) {
			return;
		}
		Map<Integer, Double> gains = renderer.heard();
		List<Heard> heard = new ArrayList<>();
		for (NowPlayingPayload notice : notices.values()) {
			Double gain = gains.get(notice.sessionId());
			if (gain != null) {
				heard.add(new Heard(keyOf(notice.speakerId()), notice.entryId(), gain));
			}
		}
		OptionalLong open = openSpeaker.get().map(id -> OptionalLong.of(keyOf(id))).orElse(OptionalLong.empty());
		Optional<Heard> announce = followed.update(Util.getMillis(), heard, open);
		announce.flatMap(this::noticeOf).ifPresent(notice -> SpeakerTrackToast.show(
				client.gui.toastManager(), client.font, Component.translatable("toast.ravecraft.now_playing.title"),
				Component.translatable("toast.ravecraft.now_playing.message", notice.title(), notice.ownerName())));
	}

	/**
	 * The {@link FollowedSource} key of speaker {@code speakerId}: its id folded to 64 bits. Two random ids colliding
	 * is negligible, and would only merge their toasts.
	 */
	private static long keyOf(UUID speakerId) {
		return speakerId.getMostSignificantBits() ^ speakerId.getLeastSignificantBits();
	}

	private Optional<NowPlayingPayload> noticeOf(Heard heard) {
		return notices.values().stream()
				.filter(n -> keyOf(n.speakerId()) == heard.speaker() && n.entryId().equals(heard.entryId()))
				.findFirst();
	}
}
