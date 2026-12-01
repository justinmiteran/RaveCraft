package com.ravecraft.mod.core.cable;

/**
 * A clip aimed at, found on one cable.
 *
 * @param owner the {@code a} socket of a segment, or the socket of a loose cable
 * @param index the position of the clip in that cable's own clip order
 * @param loose whether the cable is a loose cable
 */
public record ClipHit(SocketRef owner, int index, boolean loose) {
}
