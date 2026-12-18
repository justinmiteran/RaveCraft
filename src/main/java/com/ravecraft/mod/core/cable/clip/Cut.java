package com.ravecraft.mod.core.cable.clip;

import java.util.Optional;

/**
 * What came of a cable taken at one clip.
 *
 * @param hand what goes to the player's hand
 * @param left the cable that stays in the world, hanging, or nothing
 * @param refund the cable items given back to the player
 */
public record Cut(Lay hand, Optional<LooseCable> left, int refund) {
}
