package net.aeroclient.gui.clickgui;

/**
 * A screen that shows a {@link SettingsPanel}: the Right Shift menu, or the
 * HUD editor's Design Studio.
 */
public interface PanelHost {

	/** True while the screen fades out (the panel stops taking clicks). */
	boolean isClosing();

	/** Fraction to move toward a target this frame (frame-rate independent smoothing). */
	float smoothing(float speed);

	/** Something under the mouse has a tooltip; it shows after a short wait. */
	void offerTooltip(Object key, String text);

	/** The panel's back button (and Escape): close it, or go to the page before. */
	void goBack();
}
