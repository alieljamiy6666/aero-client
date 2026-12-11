package net.aeroclient.module.utility;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.module.setting.StringSetting;
import net.minecraft.client.Minecraft;

/**
 * Run a command with one key, like /spawn or /home. Set a key for each
 * command in the module's settings. There's a one-second wait between
 * commands so a held key can't spam the server.
 */
public class CommandHotkeysModule extends Module {

	private static final int COUNT = 5;
	private static final long COOLDOWN = 1000L;

	private final StringSetting[] commands = new StringSetting[COUNT];
	private final KeybindSetting[] keys = new KeybindSetting[COUNT];
	private long lastSent;

	public CommandHotkeysModule() {
		super("Command Hotkeys", "Run a command like /spawn or /home with one key.", Category.UTILITY, 0);
		String[] defaults = { "/spawn", "/home", "/warp", "/tpaccept", "/msg " };
		for (int i = 0; i < COUNT; i++) {
			this.commands[i] = add(new StringSetting("Command " + (i + 1), "The command this key runs.", defaults[i], 100));
			this.keys[i] = add(new KeybindSetting("Command " + (i + 1) + " Key", "The key that runs Command " + (i + 1) + ".", 0));
		}
		listen(KeyEvent.class, e -> {
			if (!e.isPressed() || e.isRepeat() || e.getKey() == 0 || this.mc.currentScreen != null
					|| this.mc.player == null) {
				return;
			}
			for (int i = 0; i < COUNT; i++) {
				if (e.getKey() == this.keys[i].getKey()) {
					run(this.commands[i].get());
					return;
				}
			}
		});
	}

	private void run(String command) {
		int start = 0;
		while (start < command.length() && command.charAt(start) == ' ') {
			start++;
		}
		command = command.substring(start); // spaces at the end are kept: they mean "type the rest"
		if (command.trim().isEmpty()) {
			return;
		}
		if (!command.startsWith("/")) {
			command = "/" + command;
		}
		if (command.endsWith(" ") || command.equals("/msg") || command.equals("/tell")) {
			// a command that needs more typed: open chat with it filled in
			this.mc.displayGuiScreen(new net.minecraft.client.gui.GuiChat(command.endsWith(" ") ? command : command + " "));
			return;
		}
		long now = Minecraft.getSystemTime();
		if (now - this.lastSent < COOLDOWN) {
			return;
		}
		this.lastSent = now;
		this.mc.player.sendChatMessage(command);
	}
}
