package net.aeroclient.input;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Touch Controls: playing on a phone or tablet. A stick on the left, drag to look, tap to use, hold to break, and
 * buttons for jumping, sneaking, the inventory, chat and more. In menus, tap to click, drag to scroll and hold for a
 * right-click; the phone keyboard opens for chat and text boxes.
 */
public class TouchControlsModule extends Module {

	private final ModeSetting showMode = add(new ModeSetting("Show Buttons", "When the touch buttons show while playing.",
			"On Touch Screens", "On Touch Screens", "Always", "Never"));
	private final ModeSetting sizeMode = add(new ModeSetting("Button Size",
			"How big the touch buttons are. Auto: right for your phone or tablet (tablets get smaller ones, they have room).", "Auto",
			"Auto", "Small", "Medium", "Large"));
	private final NumberSetting look = add(new NumberSetting("Look Speed", "How fast dragging turns you.", 1.0, 0.3, 3.0, 0.1));
	private final NumberSetting opacity = add(new NumberSetting("Button Opacity", "How see-through the buttons are (%).", 60, 20,
			100, 5));
	private final BooleanSetting tap = add(new BooleanSetting("Tap to Use", "A quick tap uses or places (or hits a mob).", true));
	private final BooleanSetting labels = add(new BooleanSetting("Button Names", "A word under each button saying what it does.", true));
	private final BooleanSetting holdHit = add(new BooleanSetting("Hold Attack to Keep Hitting",
			"Holding Attack on a mob or player hits again each time your attack is fully charged (at most twice a second).", true));
	private final net.aeroclient.module.setting.ButtonSetting edit = add(new net.aeroclient.module.setting.ButtonSetting(
			"Edit Button Layout", "Drag the buttons and the stick where you want them, and make them bigger or smaller.",
			() -> this.mc.displayGuiScreen(new AeroTouchLayoutScreen(this.mc.currentScreen))));
	/** Hidden: your button layout (where you moved them). */
	private final net.aeroclient.module.setting.StringSetting layoutText = add(new net.aeroclient.module.setting.StringSetting(
			"Touch Layout", "", "", 600));
	private String layoutLoaded = null;
	private static TouchControlsModule instance;
	/** Hidden: how many more times the "how to play" card shows. */
	private final NumberSetting tipsLeft = add(new NumberSetting("Touch Tips Left", "", 3, 0, 3, 1));

	public TouchControlsModule() {
		super("Touch Controls", "Play on a phone or tablet: a stick to move, drag to look, tap to use, hold to break.",
				Category.UTILITY, 0);
		instance = this;
		enabledByDefault();
		this.tipsLeft.visibleWhen(() -> false);
		this.layoutText.visibleWhen(() -> false);
		listen(TickEvent.class, e -> sync());
	}

	/** Button Size Auto: phones get normal buttons; tablets (a much bigger screen) smaller ones. */
	private static float autoSize() {
		String kind = net.lax1dude.eaglercraft.internal.AeroExtras.deviceInfo().split("\\|")[0];
		return "tablet".equals(kind) ? 0.75F : "phone".equals(kind) ? 1.0F : 0.9F;
	}

	public static TouchControlsModule get() {
		return instance;
	}

	/** The layout editor changed the layout: keep it. */
	public void saveLayout() {
		String t = TouchControls.layoutText();
		this.layoutLoaded = t;
		this.layoutText.set(t);
	}

	private void sync() {
		String t = this.layoutText.get();
		if (t != null && !t.equals(this.layoutLoaded)) { // (loaded from your settings, or changed by a profile)
			this.layoutLoaded = t;
			TouchControls.setLayoutText(t);
		}
		TouchControls.show = this.showMode.is("Always") ? 1 : this.showMode.is("Never") ? 2 : 0;
		TouchControls.size = this.sizeMode.is("Small") ? 0.8F : this.sizeMode.is("Large") ? 1.25F : this.sizeMode.is("Medium") ? 1.0F
				: autoSize();
		TouchControls.lookSpeed = this.look.getFloat();
		TouchControls.opacity = this.opacity.getFloat() / 100.0F;
		TouchControls.tapToUse = this.tap.isOn();
		TouchControls.holdToKeepHitting = this.holdHit.isOn();
		TouchControls.labels = this.labels.isOn();
		if (TouchControls.tipCountChanged) { // the tip was shown: remember one fewer
			TouchControls.tipCountChanged = false;
			this.tipsLeft.set((double) TouchControls.tipsLeft);
		} else {
			TouchControls.tipsLeft = this.tipsLeft.getInt();
		}
	}

	@Override
	protected void onEnable() {
		TouchControls.enabled = true;
		sync();
	}

	@Override
	protected void onDisable() {
		TouchControls.enabled = false;
	}
}
