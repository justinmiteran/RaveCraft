package com.ravecraft.mod.client.audio.render;

/**
 * The acoustic engine of the client: the radiation patterns, the renderer and its audio thread, the occlusion and
 * reverb schedulers, and what the debug screen and the sound view read. Built once with the client; it starts
 * computing the radiation patterns at once, and touches nothing of the game until its first tick.
 */
public final class Acoustics {
	private final SpeakerRadiation radiation = new SpeakerRadiation();
	private final SoundViewSnapshots snapshots = new SoundViewSnapshots();
	private final MixerMeters meters = new MixerMeters();
	private final PflSelection pfl = new PflSelection();
	private final AcousticRenderer renderer = new AcousticRenderer(radiation, new TableSettings(meters), pfl);
	private final AmpLevels ampLevels = new AmpLevels(renderer);
	private final ProcessorLevels processorLevels = new ProcessorLevels(renderer);
	private final OcclusionScheduler occlusion = new OcclusionScheduler(this);
	private final ReverbScheduler reverb = new ReverbScheduler(this);
	private final AcousticDebugInfo debugInfo = new AcousticDebugInfo(this);

	/** Builds the engine and starts computing the radiation patterns. */
	public Acoustics() {
		radiation.start();
	}

	/**
	 * How each kind of speaker radiates.
	 *
	 * @return the radiation patterns
	 */
	public SpeakerRadiation radiation() {
		return radiation;
	}

	/**
	 * What the sound view draws.
	 *
	 * @return the last paths and rooms traced
	 */
	public SoundViewSnapshots snapshots() {
		return snapshots;
	}

	/**
	 * The meters of the mixer tables heard.
	 *
	 * @return the meters
	 */
	public MixerMeters meters() {
		return meters;
	}

	/**
	 * The voies the player listens to in the headphones (PFL).
	 *
	 * @return the selection
	 */
	public PflSelection pfl() {
		return pfl;
	}

	/**
	 * The speakers' audio output.
	 *
	 * @return the renderer
	 */
	public AcousticRenderer renderer() {
		return renderer;
	}

	/**
	 * The levels the amplifiers' meters follow.
	 *
	 * @return the levels
	 */
	public AmpLevels ampLevels() {
		return ampLevels;
	}

	/**
	 * The levels the system processors' meters and limiter lights follow.
	 *
	 * @return the levels
	 */
	public ProcessorLevels processorLevels() {
		return processorLevels;
	}

	/**
	 * The occlusion of the streams.
	 *
	 * @return the occlusion scheduler
	 */
	public OcclusionScheduler occlusion() {
		return occlusion;
	}

	/**
	 * The reverb of the spaces.
	 *
	 * @return the reverb scheduler
	 */
	public ReverbScheduler reverb() {
		return reverb;
	}

	/**
	 * The debug screen's lines about the engine.
	 *
	 * @return the debug lines
	 */
	public AcousticDebugInfo debugInfo() {
		return debugInfo;
	}
}
