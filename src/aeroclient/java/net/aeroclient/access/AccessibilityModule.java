package net.aeroclient.access;

import net.aeroclient.event.ChatReceiveEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.theme.Theme;
import net.minecraft.client.gui.ScaledResolution;

/**
 * The accessibility pack: easy-read text (more space between letters, no shadows, no slanted letters), bigger text
 * (menus as big as fit, and bigger chat), high-contrast menus (black and white with bright colors), and reading chat
 * aloud with an offline voice.
 */
public class AccessibilityModule extends Module {

	private static AccessibilityModule instance;

	/** Read by the text drawing code every letter, so it's a plain field. */
	public static boolean easyRead;
	/** Read by the menu colors code. */
	public static boolean highContrast;

	private final BooleanSetting easy = add(new BooleanSetting("Easy-Read Text",
			"More space between letters, no shadows and no slanted letters.", false));
	private final BooleanSetting bigger = add(new BooleanSetting("Bigger Text",
			"Menus as big as fit on your screen, and chat text 1.5 times as big.", false));
	private final BooleanSetting contrast = add(new BooleanSetting("High-Contrast Menus",
			"Aero menus in black and white with bright colors.", false));
	private final BooleanSetting read = add(new BooleanSetting("Read Chat Aloud",
			"Says new chat messages with an offline voice on this computer.", false));
	private final ModeSetting which = add(new ModeSetting("Messages to Read", "Which chat messages are read aloud.",
			"All", "All", "Mentions and Whispers"));
	private final BooleanSetting friends = add(new BooleanSetting("Read Friends and Party",
			"Also read messages from Aero friends and your party.", true));
	private final NumberSetting speed = add(new NumberSetting("Reading Speed", "How fast the voice talks (1 is normal).",
			1.0, 0.5, 2.0, 0.1));
	/** Hidden: the GUI scale you had before Bigger Text set it to Auto (0 = none), put back when it's turned off. */
	private final NumberSetting scaleBefore = add(new NumberSetting("GUI Scale Before Bigger Text", "", 0, 0, 10, 1));

	public AccessibilityModule() {
		super("Accessibility", "Easy-read text, bigger text, high-contrast menus and reading chat aloud.", Category.MISC, 0);
		instance = this;
		this.scaleBefore.visibleWhen(() -> false);
		listen(net.aeroclient.event.TickEvent.class, e -> tickApply());
		listen(ChatReceiveEvent.class, e -> {
			if (!e.isCancelled() && e.getMessage() != null) {
				ReadAloud.chat(e.getMessage().getUnformattedText());
			}
		});
	}

	static AccessibilityModule get() {
		return instance != null && instance.isEnabled() ? instance : null;
	}

	boolean readAloud() {
		return this.read.isOn();
	}

	boolean onlyMentions() {
		return !"All".equals(this.which.get());
	}

	boolean readFriends() {
		return this.friends.isOn();
	}

	float rate() {
		return this.speed.getFloat();
	}

	/** Chat text size: 1.5 times with Bigger Text. */
	public static float chatScale(float scale) {
		return instance != null && instance.isEnabled() && instance.bigger.isOn() ? scale * 1.5F : scale;
	}

	@Override
	protected void onEnable() {
		apply();
	}

	@Override
	protected void onDisable() {
		easyRead = false;
		highContrast = false;
		Theme.themeChanged();
		ReadAloud.stop();
		restoreScale();
	}

	/** Bigger Text was turned off: the GUI scale you had before comes back. */
	private void restoreScale() {
		int before = this.scaleBefore.getInt();
		if (before > 0) {
			this.scaleBefore.set(0.0D);
			if (this.mc.gameSettings.guiScale == 0) {
				setScale(before);
			}
		}
	}

	private void setScale(int scale) {
		this.mc.gameSettings.guiScale = scale;
		this.mc.gameSettings.saveOptions();
		ScaledResolution sr = this.mc.scaledResolution = new ScaledResolution(this.mc);
		if (this.mc.currentScreen != null) {
			this.mc.currentScreen.setWorldAndResolution(this.mc, sr.getScaledWidth(), sr.getScaledHeight());
		}
	}

	/** Called when a setting changes too (it's cheap). */
	public void apply() {
		easyRead = this.isEnabled() && this.easy.isOn();
		boolean hc = this.isEnabled() && this.contrast.isOn();
		if (hc != highContrast) {
			highContrast = hc;
			Theme.themeChanged();
		}
		if (this.isEnabled() && this.bigger.isOn()) {
			if (this.mc.gameSettings.guiScale != 0) {
				this.scaleBefore.set((double) this.mc.gameSettings.guiScale); // to put back later
				setScale(0); // Auto: the biggest that fits
			}
		} else {
			restoreScale();
		}
		if (!this.read.isOn()) {
			ReadAloud.stop();
		}
	}

	/** Settings can change from the menu at any time: keep the fast flags in step. */
	public static void tickApply() {
		if (instance != null) {
			boolean e = instance.isEnabled() && instance.easy.isOn();
			boolean h = instance.isEnabled() && instance.contrast.isOn();
			boolean big = instance.isEnabled() && instance.bigger.isOn();
			if (e != easyRead || h != highContrast || (big && instance.mc.gameSettings.guiScale != 0)
					|| (!big && instance.scaleBefore.getInt() > 0)) {
				instance.apply();
			}
		}
	}
}
