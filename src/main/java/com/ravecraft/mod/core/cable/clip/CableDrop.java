package com.ravecraft.mod.core.cable.clip;

/**
 * Cable items that fall when a cable cannot stay.
 *
 * @param color the colour of the cable, or {@link Segment#NO_COLOR}
 * @param count how many items fall
 */
public record CableDrop(int color, int count) {
}
