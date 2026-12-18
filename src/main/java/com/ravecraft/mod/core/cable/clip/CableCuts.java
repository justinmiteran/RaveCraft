package com.ravecraft.mod.core.cable.clip;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** The pieces a cable breaks into when it is cut or loses clips. Pure arithmetic: the graph applies the result. */
public final class CableCuts {
	private CableCuts() {
	}

	/**
	 * The cables that replace one that lost clips.
	 *
	 * @param segments the cables between two sockets
	 * @param loose the loose cables
	 */
	public record Pieces(List<Segment> segments, List<LooseCable> loose) {
		/**
		 * What the pieces are worth.
		 *
		 * @return their value in cable items
		 */
		public int units() {
			return segments.stream().mapToInt(Segment::units).sum() + loose.stream().mapToInt(LooseCable::units).sum();
		}
	}

	/**
	 * What replaces a cable between two sockets that lost clips: the same cable tightened when it still fits, else a
	 * loose cable on each side that has a clip left.
	 *
	 * @param segment the cable
	 * @param lost whether a clip is lost
	 * @param from where its {@code a} socket is
	 * @param to where its {@code b} socket is
	 * @param maxLength the longest span allowed
	 * @return the pieces that stay
	 */
	public static Pieces lose(Segment segment, Predicate<Clip> lost, Vec from, Vec to, double maxLength) {
		List<Clip> clips = segment.clips();
		List<Clip> kept = clips.stream().filter(lost.negate()).toList();
		if (CableSpans.fits(CableSpans.points(from, kept, to), maxLength)) {
			return new Pieces(List.of(new Segment(segment.a(), segment.b(), segment.color(), kept)), List.of());
		}
		int last = lastLost(clips, lost);
		List<LooseCable> pieces = new ArrayList<>();
		side(segment.a(), segment.color(), clips.subList(0, firstLost(clips, lost))).ifPresent(pieces::add);
		side(segment.b(), segment.color(), reversed(clips.subList(last + 1, clips.size()))).ifPresent(pieces::add);
		return new Pieces(List.of(), pieces);
	}

	/**
	 * What replaces a loose cable that lost clips: the same cable tightened when it still fits, else the part on the
	 * device side, hanging from its last clip.
	 *
	 * @param cable the loose cable
	 * @param lost whether a clip is lost
	 * @param from where its socket is
	 * @param maxLength the longest span allowed
	 * @return the pieces that stay
	 */
	public static Pieces lose(LooseCable cable, Predicate<Clip> lost, Vec from, double maxLength) {
		List<Clip> clips = cable.clips();
		List<Clip> kept = clips.stream().filter(lost.negate()).toList();
		if (!kept.isEmpty() && fitsHanging(from, kept, maxLength)) {
			return new Pieces(List.of(), List.of(new LooseCable(cable.socket(), cable.color(), kept)));
		}
		Optional<LooseCable> near = side(cable.socket(), cable.color(), clips.subList(0, firstLost(clips, lost)));
		return new Pieces(List.of(), near.stream().toList());
	}

	private static int firstLost(List<Clip> clips, Predicate<Clip> lost) {
		int i = 0;
		while (!lost.test(clips.get(i))) {
			i++;
		}
		return i;
	}

	private static int lastLost(List<Clip> clips, Predicate<Clip> lost) {
		int i = clips.size() - 1;
		while (!lost.test(clips.get(i))) {
			i--;
		}
		return i;
	}

	private static boolean fitsHanging(Vec from, List<Clip> clips, double maxLength) {
		List<Clip> through = clips.subList(0, clips.size() - 1);
		return CableSpans.fits(CableSpans.points(from, through, clips.get(clips.size() - 1).spot()), maxLength);
	}

	private static Optional<LooseCable> side(SocketRef socket, int color, List<Clip> clips) {
		return clips.isEmpty() ? Optional.empty() : Optional.of(new LooseCable(socket, color, clips));
	}

	private static List<Clip> reversed(List<Clip> clips) {
		List<Clip> copy = new ArrayList<>(clips);
		Collections.reverse(copy);
		return copy;
	}

	/**
	 * Takes a cable between two sockets at one clip. The side with the fewer clips goes to the hand, the side of
	 * {@code a} on a tie; the other side stays loose, or unplugs and gives its unit back when it has no clip. The
	 * clip itself pays the piece of the hand.
	 *
	 * @param segment the cable
	 * @param index the clip taken
	 * @return the hand, what stays and the refund
	 */
	public static Cut cut(Segment segment, int index) {
		List<Clip> before = segment.clips().subList(0, index);
		List<Clip> after = reversed(segment.clips().subList(index + 1, segment.clips().size()));
		boolean handA = before.size() <= after.size();
		SocketRef handSocket = handA ? segment.a() : segment.b();
		SocketRef leftSocket = handA ? segment.b() : segment.a();
		Lay hand = new Lay(handSocket, segment.color(), handA ? before : after);
		Optional<LooseCable> left = side(leftSocket, segment.color(), handA ? after : before);
		return new Cut(hand, left, left.isPresent() ? 0 : 1);
	}

	/**
	 * Rewinds a loose cable to a clip: that clip and those after it are given back.
	 *
	 * @param cable the loose cable
	 * @param index the first clip taken back
	 * @return the hand, from the clip before it, and the refund
	 */
	public static Cut rewind(LooseCable cable, int index) {
		Lay hand = new Lay(cable.socket(), cable.color(), cable.clips().subList(0, index));
		return new Cut(hand, Optional.empty(), cable.clips().size() - index);
	}
}
