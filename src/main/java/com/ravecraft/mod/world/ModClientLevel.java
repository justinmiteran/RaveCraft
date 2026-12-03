package com.ravecraft.mod.world;

/** A client level, as a mixin makes it: it gives the common code the client's side. */
public interface ModClientLevel {
	/**
	 * The client's side of this level.
	 *
	 * @return what the client knows and does for the common code
	 */
	ClientSide ravecraft$side();
}
