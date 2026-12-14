package com.ravecraft.mod.core.speaker;

import java.util.Arrays;
import java.util.List;

/** The woods of the home speakers, each with the default colour of its grille. */
public enum HomeSpeakerWood {
	/** Oak. */
	OAK("oak", HomeSpeakerWood.WHITE),
	/** Spruce. */
	SPRUCE("spruce", HomeSpeakerWood.BLACK),
	/** Birch. */
	BIRCH("birch", HomeSpeakerWood.LIGHT_GRAY),
	/** Jungle. */
	JUNGLE("jungle", HomeSpeakerWood.LIME),
	/** Acacia. */
	ACACIA("acacia", HomeSpeakerWood.ORANGE),
	/** Dark oak. */
	DARK_OAK("dark_oak", HomeSpeakerWood.BROWN),
	/** Mangrove. */
	MANGROVE("mangrove", HomeSpeakerWood.RED),
	/** Cherry. */
	CHERRY("cherry", HomeSpeakerWood.PINK),
	/** Pale oak. */
	PALE_OAK("pale_oak", HomeSpeakerWood.GRAY),
	/** Bamboo. */
	BAMBOO("bamboo", HomeSpeakerWood.YELLOW),
	/** Crimson. */
	CRIMSON("crimson", HomeSpeakerWood.MUTED_PURPLE),
	/** Warped. */
	WARPED("warped", HomeSpeakerWood.CYAN);

	private static final int WHITE = 0xF9FFFE;
	private static final int BLACK = 0x1D1D21;
	private static final int LIGHT_GRAY = 0x9D9D97;
	private static final int LIME = 0x5E7C16;
	private static final int ORANGE = 0xF9801D;
	private static final int BROWN = 0x835432;
	private static final int RED = 0xB02E26;
	private static final int PINK = 0xF38BAA;
	private static final int GRAY = 0x474F52;
	private static final int YELLOW = 0xFED83D;
	/** Not a dye: the purple dye is too loud on the crimson wood. */
	private static final int MUTED_PURPLE = 0x6E4280;
	private static final int CYAN = 0x169C9C;

	private static final List<SpeakerKind> HOME_KINDS =
			Arrays.stream(SpeakerKind.values()).filter(SpeakerKind::isHome).toList();

	private final String id;
	private final int grilleColor;

	HomeSpeakerWood(String id, int grilleColor) {
		this.id = id;
		this.grilleColor = grilleColor;
	}

	/**
	 * The wood name used in block ids and translation keys.
	 *
	 * @return the lower-case name
	 */
	public String id() {
		return id;
	}

	/**
	 * Whether its bare speakers glow while their player is on: the warped wood, whose fronts flicker.
	 *
	 * @return true for the warped wood
	 */
	public boolean glows() {
		return this == WARPED;
	}

	/**
	 * The default colour of the grille.
	 *
	 * @return the RGB colour, without alpha
	 */
	public int grilleColor() {
		return grilleColor;
	}

	/**
	 * The block id of a home speaker of this wood.
	 *
	 * @param kind a home speaker kind
	 * @return the wood name followed by the kind id
	 * @throws IllegalArgumentException if the kind is not a home speaker
	 */
	public String blockId(SpeakerKind kind) {
		if (!kind.isHome()) {
			throw new IllegalArgumentException("Not a home speaker: " + kind);
		}
		return id + "_" + kind.id();
	}

	/**
	 * The home speaker kinds: bookshelf, tower, then home sub.
	 *
	 * @return the immutable list of kinds
	 */
	public static List<SpeakerKind> homeKinds() {
		return HOME_KINDS;
	}

	/**
	 * Every home speaker block id: bookshelves, then towers, then subs, each in wood order.
	 *
	 * @return the immutable list of ids
	 */
	public static List<String> allBlockIds() {
		return HOME_KINDS.stream()
				.flatMap(kind -> Arrays.stream(values()).map(wood -> wood.blockId(kind)))
				.toList();
	}
}
