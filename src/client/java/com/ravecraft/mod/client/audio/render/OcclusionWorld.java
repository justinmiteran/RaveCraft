package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.client.audio.occlusion.WorldAcousticGrid;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionSettings;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionTracer;
import com.ravecraft.mod.world.acoustics.BlockAcoustics;
import com.ravecraft.mod.world.acoustics.MediumResolver;
import java.util.Objects;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jspecify.annotations.Nullable;

/**
 * What the occlusion traces read the world through: the block acoustics, the medium resolver, the grid of the
 * current level and its tracer. Client thread only, except the tag reload flag.
 */
final class OcclusionWorld {
	/** Set when the client received new tags: the block materials are measured again. */
	private volatile boolean tagsReloaded;

	// The tracer, block acoustics and medium resolver are always built from the same OcclusionSettings instance:
	// the tracer recognises air by equality with the media the resolver hands out.
	private @Nullable OcclusionSettings built;
	private @Nullable BlockAcoustics blocks;
	private @Nullable MediumResolver media;
	private @Nullable WorldAcousticGrid grid;
	private @Nullable OcclusionTracer tracer;

	/** The client's tags were reloaded: the block acoustics are built again at the next refresh. Any thread. */
	void onTagsReloaded() {
		tagsReloaded = true;
	}

	/**
	 * Builds the block acoustics again when the settings changed, or forgets the materials after new tags.
	 *
	 * @param occlusion the occlusion settings in force
	 */
	void refresh(OcclusionSettings occlusion) {
		BlockAcoustics blockAcoustics = blocks;
		if (occlusion != built || blockAcoustics == null || media == null) {
			built = occlusion;
			blocks = new BlockAcoustics(occlusion);
			media = new MediumResolver(occlusion);
			leave();
			tagsReloaded = false;
		} else if (tagsReloaded) {
			tagsReloaded = false;
			blockAcoustics.clearCache();
		}
	}

	/**
	 * The tracer for {@code level}, built again with its grid when the level or the settings changed. After
	 * {@link #refresh}.
	 *
	 * @param level the client's level
	 * @param occlusion the occlusion settings last refreshed
	 * @return the tracer
	 */
	OcclusionTracer tracerFor(ClientLevel level, OcclusionSettings occlusion) {
		OcclusionTracer current = tracer;
		WorldAcousticGrid world = grid;
		if (world == null || current == null || world.level() != level) {
			world = new WorldAcousticGrid(level, Objects.requireNonNull(blocks), Objects.requireNonNull(media), occlusion);
			grid = world;
			current = new OcclusionTracer(world, occlusion);
			tracer = current;
		}
		return current;
	}

	/**
	 * The grid the tracer reads; null while there is no level.
	 *
	 * @return the grid, or null
	 */
	@Nullable WorldAcousticGrid grid() {
		return grid;
	}

	/** No level: the grid and its tracer go. */
	void leave() {
		grid = null;
		tracer = null;
	}
}
