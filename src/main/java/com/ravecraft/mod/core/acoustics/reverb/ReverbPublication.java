package com.ravecraft.mod.core.acoustics.reverb;

/** What the audio thread was last given, to publish only on change. Starts silent. Not thread-safe. */
public final class ReverbPublication {
	private ReverbParams listener = ReverbParams.SILENT;
	private ReverbParams first = ReverbParams.SILENT;
	private ReverbParams second = ReverbParams.SILENT;
	private Echo echo = Echo.NONE;
	private EchoSettings echoSettings = EchoSettings.DEFAULT;

	/**
	 * Whether one of the targets changed since the last ones published; if so, they become the last ones.
	 *
	 * @param l the listener's space
	 * @param s1 speaker slot S1's space
	 * @param s2 speaker slot S2's space
	 * @param echo the echo
	 * @param echoSettings how the echo sounds
	 * @return true when they should be published
	 */
	public boolean changed(ReverbParams l, ReverbParams s1, ReverbParams s2, Echo echo, EchoSettings echoSettings) {
		boolean spaces = l.equals(listener) && s1.equals(first) && s2.equals(second);
		if (spaces && echo.equals(this.echo) && echoSettings.equals(this.echoSettings)) {
			return false;
		}
		listener = l;
		first = s1;
		second = s2;
		this.echo = echo;
		this.echoSettings = echoSettings;
		return true;
	}

	/**
	 * The echo settings last published.
	 *
	 * @return the echo settings
	 */
	public EchoSettings echoSettings() {
		return echoSettings;
	}
}
