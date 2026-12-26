package net.aeroclient.emote;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.module.setting.ModeSetting;

/**
 * Emotes: Y opens the emote wheel (Wave, Clap, Dance, Cheer, Bow, Point, Facepalm, Shrug). The camera turns to face
 * you while it plays, so you can see it. Your Aero party sees your emotes on the same server; nobody else does.
 */
public class EmotesModule extends Module {

	private static EmotesModule instance;

	private final KeybindSetting key = add(new KeybindSetting("Emote Key", "Opens the emote wheel while playing.", 21)); // Y
	private final ModeSetting camera = add(new ModeSetting("Camera", "Where the camera goes while you do an emote.", "Facing You",
			"Facing You", "Behind You", "Stay"));
	private final BooleanSetting shareParty = add(new BooleanSetting("Show My Party",
			"Your Aero party sees your emotes when they're on the same server as you.", true));
	private final BooleanSetting seeParty = add(new BooleanSetting("See Party Emotes", "See emotes from people in your Aero party.",
			true));

	/** The view to put back after an emote's camera (-1: nothing to put back). */
	private int viewBefore = -1, viewDuring;
	private long viewUntil;

	public EmotesModule() {
		super("Emotes", "Y: the emote wheel. Wave, clap, dance and more. Your Aero party sees them too.", Category.MISC, 0);
		instance = this;
		enabledByDefault();
		listen(KeyEvent.class, e -> {
			if (e.isPressed() && !e.isRepeat() && e.getKey() != 0 && e.getKey() == this.key.getKey() && this.mc.currentScreen == null
					&& this.mc.player != null && !net.aeroclient.replay.ReplayViewer.active()) {
				this.mc.displayGuiScreen(new AeroEmoteWheelScreen(this.key.getKey()));
			}
		});
		listen(net.aeroclient.event.WorldLoadEvent.class, e -> {
			if (!net.aeroclient.replay.ReplayViewer.active()) {
				Emotes.clear();
			}
		});
		listen(TickEvent.class, e -> {
			if (net.aeroclient.replay.ReplayViewer.active() || net.aeroclient.photo.PhotoMode.active()) {
				return; // (they have the camera now and put it back after: then it's this one's turn)
			}
			if (this.viewBefore >= 0 && System.currentTimeMillis() > this.viewUntil) {
				if (this.mc.gameSettings.thirdPersonView == this.viewDuring) { // (unless you changed it yourself)
					this.mc.gameSettings.thirdPersonView = this.viewBefore;
				}
				this.viewBefore = -1;
			}
		});
	}

	public static EmotesModule get() {
		return instance;
	}

	public boolean showParty() {
		return isEnabled() && this.seeParty.isOn();
	}

	/** Plays an emote on you: the camera turns to see it, and your party sees it too. */
	public static void doEmote(int emote) {
		EmotesModule m = instance;
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
		if (m == null || mc.player == null || !m.isEnabled()) {
			return;
		}
		Emotes.play(mc.player, emote);
		if (!m.camera.is("Stay")) {
			int view = m.camera.is("Facing You") ? 2 : 1;
			if (m.viewBefore < 0) {
				m.viewBefore = mc.gameSettings.thirdPersonView;
			}
			m.viewDuring = view;
			mc.gameSettings.thirdPersonView = view;
			m.viewUntil = System.currentTimeMillis() + (long) (Emotes.length(emote) * 1000.0F) + 200L;
		}
		if (m.shareParty.isOn()) {
			Emotes.share(emote);
		}
	}

	@Override
	protected void onDisable() {
		if (this.mc.player != null) {
			Emotes.play(this.mc.player, 0);
		}
	}
}
