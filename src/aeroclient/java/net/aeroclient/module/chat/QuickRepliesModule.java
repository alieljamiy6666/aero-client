package net.aeroclient.module.chat;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.module.setting.StringSetting;
import net.minecraft.client.Minecraft;

/**
 * Send a saved message with one key, like "gg" after a game. Set a key for
 * each reply in the module's settings. There's a short wait between replies
 * so a held key can't spam chat.
 */
public class QuickRepliesModule extends Module {

	private static final long COOLDOWN = 3000L;

	private final StringSetting[] texts = new StringSetting[4];
	private final KeybindSetting[] keys = new KeybindSetting[4];
	private long lastSent;

	public QuickRepliesModule() {
		super("Quick Replies", "Send a saved message with one key, like \"gg\".", Category.CHAT, 0);
		String[] defaults = { "gg", "Good luck, have fun!", "brb", "Thanks!" };
		for (int i = 0; i < 4; i++) {
			this.texts[i] = add(new StringSetting("Reply " + (i + 1), "The message this key sends.", defaults[i], 100));
			this.keys[i] = add(new KeybindSetting("Reply " + (i + 1) + " Key", "The key that sends Reply " + (i + 1) + ".", 0));
		}
		listen(KeyEvent.class, e -> {
			if (!e.isPressed() || e.isRepeat() || e.getKey() == 0 || this.mc.currentScreen != null
					|| this.mc.player == null) {
				return;
			}
			for (int i = 0; i < 4; i++) {
				if (e.getKey() == this.keys[i].getKey()) {
					send(this.texts[i].get().trim());
					return;
				}
			}
		});
	}

	private void send(String text) {
		long now = Minecraft.getSystemTime();
		if (text.isEmpty() || now - this.lastSent < COOLDOWN) {
			return;
		}
		this.lastSent = now;
		this.mc.player.sendChatMessage(text);
	}
}
