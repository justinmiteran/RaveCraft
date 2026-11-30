package com.ravecraft.mod.core.cable;

import java.util.Optional;

/**
 * What became of a cable that lost clips.
 *
 * @param before the cable as it was
 * @param after the cable with the clips it kept, or nothing when it unplugged
 * @param lost how many clips were removed from the block
 */
public record ClipLoss(Segment before, Optional<Segment> after, int lost) {
}
