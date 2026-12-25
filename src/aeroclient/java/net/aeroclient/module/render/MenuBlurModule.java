package net.aeroclient.module.render;

import net.aeroclient.gui.HudEditorScreen;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.lax1dude.eaglercraft.opengl.AeroPostEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;

/**
 * AeroBlur: softly blurs the world behind menus (the pause menu, settings,
 * inventories, Aero menus), like newer Minecraft versions, so the menu is
 * easier to read. Chat and the HUD editor are never blurred.
 *
 * The blur is worked out on a picture a quarter of the size, so it costs very
 * little, and only while a menu is open. {@link ScreenEffects} does the work.
 */
public class MenuBlurModule extends Module {

	private static MenuBlurModule instance;

	private final NumberSetting strength = add(new NumberSetting("Strength", "How blurry the world gets.", 4, 1, 8, 1));
	private final BooleanSetting inventories = add(new BooleanSetting("In Inventories",
			"Also blur behind chests, your inventory and other containers.", true));
	private final BooleanSetting fade = add(new BooleanSetting("Fade In", "Blur in smoothly when a menu opens.", true));

	private long openedAt = -1L;

	public MenuBlurModule() {
		super("AeroBlur", "Blurs the world behind menus so they're easier to read.", Category.RENDER, 0);
		instance = this;
	}

	public static boolean isActive() {
		return instance != null && instance.isEnabled();
	}

	private boolean screenWantsBlur() {
		Minecraft mc = Minecraft.getMinecraft();
		GuiScreen s = mc.currentScreen;
		if (s == null || mc.world == null || s instanceof GuiChat || s instanceof HudEditorScreen
				|| s instanceof net.aeroclient.photo.AeroPhotoModeScreen // (Photo Mode and Replays show the world sharp)
				|| s instanceof net.aeroclient.replay.AeroReplayScreen) {
			return false;
		}
		return this.inventories.isOn() || !(s instanceof GuiContainer);
	}

	/** True when the world behind the open menu should be blurred this frame. */
	public static boolean wanted() {
		if (!isActive() || !AeroPostEffects.blurAvailable()) {
			if (instance != null) {
				instance.openedAt = -1L;
			}
			return false;
		}
		if (!instance.screenWantsBlur()) {
			instance.openedAt = -1L;
			return false;
		}
		if (instance.openedAt < 0L) {
			instance.openedAt = System.currentTimeMillis();
		}
		return true;
	}

	/** How much of the blur to show right now, from 0 to 1 (it fades in over a fifth of a second). */
	public static float amount() {
		if (!instance.fade.isOn() || instance.openedAt < 0L) {
			return 1.0F;
		}
		float t = (System.currentTimeMillis() - instance.openedAt) / 200.0F;
		return t >= 1.0F ? 1.0F : (t <= 0.0F ? 0.0F : t * (2.0F - t)); // eases out
	}

	/** How many times to blur the small picture. */
	public static int passes() {
		return instance.strength.getInt();
	}
}
