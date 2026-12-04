package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;

/**
 * "Multiplayer Netherite Skin": on servers, Diamond tools, armor, diamonds and
 * diamond blocks are drawn as Netherite (models, armor on players, item
 * names). It is purely visual and only on your screen: nothing you send to
 * the server changes, and other players still see diamond.
 *
 * In your own singleplayer worlds real Netherite exists, so the skin is off
 * there automatically.
 */
public class NetheriteSkinModule extends Module {

	private static NetheriteSkinModule instance;

	public NetheriteSkinModule() {
		super("Netherite Skin", "On servers, shows your diamond gear as Netherite (only on your screen).",
				Category.RENDER, 0);
		this.enabledByDefault();
		instance = this;
	}

	/** True when the module is switched on (the game also checks you're on a server). */
	public static boolean isActive() {
		return instance != null && instance.isEnabled();
	}
}
