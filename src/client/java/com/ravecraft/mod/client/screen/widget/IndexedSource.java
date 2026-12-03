package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.client.library.LibraryIndexStore;
import com.ravecraft.mod.client.library.TrackInfos;
import com.ravecraft.mod.core.library.MusicSource;

/**
 * A music source as the library tree shows it: the source, the index it is browsed from, and the info of its tracks.
 *
 * @param source the music source
 * @param index the indexes of the sources
 * @param infos the info read from the tracks
 */
public record IndexedSource(MusicSource source, LibraryIndexStore index, TrackInfos infos) {
}
