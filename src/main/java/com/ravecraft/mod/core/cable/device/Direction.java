package com.ravecraft.mod.core.cable.device;

/** Which way a signal crosses a socket. */
public enum Direction {
	/** The signal enters the device. */
	IN,
	/** The signal leaves the device. */
	OUT,
	/** Either way: the two sockets of a speaker are linked, a cable plugs into one or the other. */
	THROUGH
}
