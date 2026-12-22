package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.mix.EffectReturn;
import com.ravecraft.mod.core.audio.mix.HopSettings;
import com.ravecraft.mod.core.audio.mix.MixBus;
import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.audio.mix.TableMix;
import com.ravecraft.mod.core.audio.stream.PcmBlock;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The sessions of one mix and the levels they enter its tables at. A session alone enters at full level and its
 * source plays at the player's volume. Once a second one joined, the volumes enter the tables, counted from
 * the first player's volume then. Audio thread only.
 */
final class MixSessions implements TableMix.Input {
	/** The least volume that levels are counted from, so that a first player at 0 divides nothing by 0. */
	private static final double LEAST_UNIT = 1e-3;

	private final TableSettings settings;
	private final List<Member> members = new ArrayList<>();
	private boolean changed = true;
	/** Whether it ever had two players. */
	private boolean shared;
	private double unit = 1;

	/** No session yet; its tables read {@code settings}. */
	MixSessions(TableSettings settings) {
		this.settings = settings;
	}

	// --- who is in ---

	/** Adds {@code session}, which counts its blocks {@code base} later than the mix does. */
	void add(RenderSession session, long base) {
		Member member = new Member(session);
		if (!members.isEmpty() && !shared) {
			shared = true;
			unit = Math.max(LEAST_UNIT, members.getFirst().session.level);
		}
		if (shared) {
			member.level = session.level / unit;
		}
		session.base = base;
		members.add(member);
		changed = true;
	}

	/** The sessions no longer attached leave. */
	void keep(Map<Integer, RenderSession> attached) {
		changed |= members.removeIf(member -> attached.get(member.session.sessionId) != member.session);
	}

	/** The sessions, as they are now. */
	List<RenderSession> all() {
		return members.stream().map(member -> member.session).toList();
	}

	/** Whether the sessions, their outputs or their cables changed since {@link #wired}. Read it before them. */
	boolean changed() {
		for (Member member : members) {
			int wiring = member.session.wiring;
			changed |= wiring != member.wiring;
			member.wiring = wiring;
		}
		return changed;
	}

	/** The outputs are wired as the sessions were at the last {@link #changed}. */
	void wired() {
		changed = false;
	}

	// --- blocks and levels ---

	/** Pulls block {@code block} of every session, ready for the tables. */
	void pull(long block) {
		// Indexed, not an iterator: no allocation on the audio thread.
		for (int i = 0; i < members.size(); i++) {
			Member member = members.get(i);
			member.pull(block, shared ? member.session.level / unit : 1);
		}
	}

	/** Pulls block {@code block} of every session, for nobody. */
	void skip(long block) {
		for (int i = 0; i < members.size(); i++) {
			members.get(i).session.block(block);
		}
	}

	/** Whether the volumes enter the tables, rather than the sources. */
	boolean shared() {
		return shared;
	}

	/** Session {@code session}, or null when it is not in the mix. */
	@Nullable RenderSession session(int session) {
		Member member = member(session);
		return member == null ? null : member.session;
	}

	private @Nullable Member member(int session) {
		for (int i = 0; i < members.size(); i++) {
			if (members.get(i).session.sessionId == session) {
				return members.get(i);
			}
		}
		return null;
	}

	// --- what the tables read ---

	@Override
	public @Nullable MixBus block(int session) {
		Member member = member(session);
		return member == null || !member.playing ? null : member.bus;
	}

	@Override
	public double level(int session) {
		Member member = member(session);
		return member == null ? 0 : member.loudest;
	}

	@Override
	public double unit() {
		return shared || members.isEmpty() ? unit : members.getFirst().session.level;
	}

	@Override
	public @Nullable HopSettings settings(Hop hop) {
		return settings.of(hop);
	}

	@Override
	public @Nullable MatrixSettings matrix(BusKey key) {
		return settings.matrix(key);
	}

	@Override
	public @Nullable List<EffectReturn> effects(BusKey key) {
		return settings.effects(key);
	}

	/** A session, its block being rendered and its level. */
	private static final class Member {
		private final RenderSession session;
		private final MixBus bus = new MixBus(StreamFormat.CHUNK_SAMPLES);
		/** The {@link RenderSession#wiring} last seen. */
		private int wiring = -1;
		private boolean playing;
		/** Its level at the end of the last block, and the loudest across it. */
		private double level = 1;
		private double loudest;

		Member(RenderSession session) {
			this.session = session;
		}

		/** Takes its block {@code block}, its level moving to {@code to} across it. */
		void pull(long block, double to) {
			PcmBlock pcm = session.block(block);
			playing = pcm != null;
			bus.clear();
			if (pcm != null) {
				bus.add(pcm.pcm(), pcm.channels(), level, to);
			}
			loudest = Math.max(level, to);
			level = to;
		}
	}
}
