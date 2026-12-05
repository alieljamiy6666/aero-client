package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.util.EnumHandSide;

/**
 * Moves and resizes the item in your hand: lower it to see more of the
 * screen, push it further away, or make it smaller. Your own view only.
 */
public class HandViewModule extends Module {

	private static HandViewModule instance;

	private final NumberSetting x = add(new NumberSetting("Sideways", "Move it left (-) or right (+).", 0, -50, 50, 1));
	private final NumberSetting y = add(new NumberSetting("Up/Down", "Move it down (-) or up (+).", 0, -50, 50, 1));
	private final NumberSetting z = add(new NumberSetting("Distance", "Move it closer (-) or further away (+).", 0, -50, 50, 1));
	private final NumberSetting scale = add(new NumberSetting("Size", "How big it is, in percent.", 100, 40, 150, 5));

	public HandViewModule() {
		super("Hand View", "Move and resize the item in your hand.", Category.RENDER, 0);
		instance = this;
	}

	/** Called before a hand is drawn in first person. Mirrors sideways moves for the left hand. */
	public static void apply(EnumHandSide side) {
		if (instance == null || !instance.isEnabled()) {
			return;
		}
		float mirror = side == EnumHandSide.LEFT ? -1.0F : 1.0F;
		GlStateManager.translate(mirror * instance.x.get().floatValue() / 100.0F,
				instance.y.get().floatValue() / 100.0F, -instance.z.get().floatValue() / 100.0F);
		float s = instance.scale.get().floatValue() / 100.0F;
		if (s != 1.0F) {
			GlStateManager.scale(s, s, s);
		}
	}
}
