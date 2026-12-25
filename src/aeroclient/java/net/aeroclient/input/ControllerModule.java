package net.aeroclient.input;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Controller: play with a game controller. Left stick moves, right stick looks, A jump, B sneak, X inventory, Y swap
 * hands, LT use, RT attack, LB/RB hotbar, Start pause; in menus the left stick moves a cursor and A clicks.
 */
public class ControllerModule extends Module {

	private final NumberSetting look = add(new NumberSetting("Look Speed", "How fast the right stick turns you.", 5, 1, 10, 1));
	private final NumberSetting dead = add(new NumberSetting("Dead Zone", "How far a stick has to move before it counts (%).",
			20, 5, 40, 1));
	private final BooleanSetting invert = add(new BooleanSetting("Invert Look Up and Down", "Push up to look down.", false));

	public ControllerModule() {
		super("Controller", "Play with a controller: sticks move and look, A jumps, triggers mine and place.", Category.UTILITY, 0);
		enabledByDefault();
		listen(TickEvent.class, e -> sync());
	}

	private void sync() {
		Controller.lookSpeed = this.look.getFloat();
		Controller.deadzone = this.dead.getFloat() / 100.0F;
		Controller.invertY = this.invert.isOn();
	}

	@Override
	protected void onEnable() {
		Controller.enabled = true;
		sync();
	}

	@Override
	protected void onDisable() {
		Controller.enabled = false;
	}
}
