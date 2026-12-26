package net.aeroclient.input;

/** A screen that can be zoomed with two fingers. */
public interface TouchPinch {

	/**
	 * Two fingers moved apart (factor above 1) or together (below 1), around (x, y) in GUI units.
	 */
	void pinch(float factor, float x, float y);
}
