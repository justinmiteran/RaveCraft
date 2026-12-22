package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.audio.render.MixerMeters;

/**
 * What a page of the digital mixer is made from.
 *
 * @param table the table
 * @param meters the client's mixer meters
 * @param view what the pages keep while the screen makes its controls again
 * @param rebuild makes the screen's controls again
 */
record PageContext(MixerTable table, MixerMeters meters, PageView view, Runnable rebuild) {
}
