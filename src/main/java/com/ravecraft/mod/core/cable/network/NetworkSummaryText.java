package com.ravecraft.mod.core.cable.network;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

/**
 * The parts of the line the network tester shows on the HUD, as translation keys with their count: media player or
 * not, speakers, amplifiers, system processors, line splitters, silent speakers and loose ends (when there are any), cable length, and whether the system is shown in part.
 */
public final class NetworkSummaryText {
	/** The key of the part saying the system has a media player. */
	public static final String PLAYER = "hud.ravecraft.network.player";
	/** The key of the part saying the system has no media player. */
	public static final String NO_PLAYER = "hud.ravecraft.network.no_player";
	/** The key prefix of the speaker count. */
	public static final String SPEAKERS = "hud.ravecraft.network.speakers";
	/** The key prefix of the amplifier count. */
	public static final String AMPS = "hud.ravecraft.network.amps";
	/** The key prefix of the system processor count. */
	public static final String PROCESSORS = "hud.ravecraft.network.processors";
	/** The key prefix of the line splitter count. */
	public static final String SPLITTERS = "hud.ravecraft.network.splitters";
	/** The key prefix of the count of speakers that stay silent. */
	public static final String MUTED = "hud.ravecraft.network.muted";
	/** The key prefix of the loose end count. */
	public static final String LOOSE = "hud.ravecraft.network.loose";
	/** The key of the cable length. */
	public static final String LENGTH = "hud.ravecraft.network.length";
	/** The key of the mark of a system shown in part. */
	public static final String PARTIAL = "hud.ravecraft.network.partial";
	/** What goes between two parts. */
	public static final String SEPARATOR = " · ";
	private static final String ONE = ".one";
	private static final String MANY = ".many";
	private static final int PARTS = 9;

	private NetworkSummaryText() {
	}

	/**
	 * One part of the line.
	 *
	 * @param key its translation key
	 * @param count the number it shows, if any
	 */
	public record Part(String key, OptionalInt count) {
	}

	/**
	 * The parts of the line for a system.
	 *
	 * @param summary the counts of the system
	 * @return its parts, in order
	 */
	public static List<Part> parts(NetworkSnapshot.Summary summary) {
		List<Part> parts = new ArrayList<>(PARTS);
		parts.add(new Part(summary.player() ? PLAYER : NO_PLAYER, OptionalInt.empty()));
		parts.add(counted(SPEAKERS, summary.speakers()));
		addIfAny(parts, AMPS, summary.amps());
		addIfAny(parts, PROCESSORS, summary.processors());
		addIfAny(parts, SPLITTERS, summary.splitters());
		addIfAny(parts, MUTED, summary.muted());
		addIfAny(parts, LOOSE, summary.loose());
		parts.add(new Part(LENGTH, OptionalInt.of(summary.length())));
		if (summary.partial()) {
			parts.add(new Part(PARTIAL, OptionalInt.empty()));
		}
		return parts;
	}

	private static void addIfAny(List<Part> parts, String prefix, int count) {
		if (count > 0) {
			parts.add(counted(prefix, count));
		}
	}

	private static Part counted(String prefix, int count) {
		return new Part(prefix + (count == 1 ? ONE : MANY), OptionalInt.of(count));
	}
}
