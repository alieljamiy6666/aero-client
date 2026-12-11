package net.aeroclient.module.setting;

/**
 * A button in a module's settings, like "Open Waypoints". It doesn't store
 * anything; clicking it runs an action.
 */
public class ButtonSetting extends Setting<Boolean> {

	private final Runnable action;

	public ButtonSetting(String name, String description, Runnable action) {
		super(name, description, Boolean.FALSE);
		this.action = action;
	}

	/** Runs the button's action. */
	public void press() {
		this.action.run();
	}

	@Override
	public Object toJson() {
		return Boolean.FALSE; // nothing to save
	}

	@Override
	public void fromJson(Object json) {
	}
}
