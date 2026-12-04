package net.aeroclient.module.misc;

import java.util.Iterator;
import java.util.List;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.minecraft.client.Minecraft;

/**
 * Many servers (Youth Center SMP too) ask you to type your password in chat:
 * {@code /login password} or {@code /register password password}. Password
 * Hider shows the password as stars while you type, so nobody looking at your
 * screen, a recording or a stream can read it. It also keeps those commands
 * out of your chat history, so nobody can press the up arrow later on the same
 * computer to find it.
 *
 * It only changes what's shown: the server still gets exactly what you typed.
 */
public class PasswordHiderModule extends Module {

	/** Commands that are followed by a password, without the slash, in lower case. */
	private static final String[] PASSWORD_COMMANDS = { "login", "l", "log", "register", "reg", "changepassword",
			"changepass", "changepw", "cp", "unregister", "unreg", "logar", "registrar", "password", "pass", "pw" };

	private static PasswordHiderModule instance;

	private final BooleanSetting history = add(new BooleanSetting("Keep Out of History",
			"Don't save password commands, so the up arrow in chat can't show them again.", true));

	public PasswordHiderModule() {
		super("Password Hider", "Hides your password while you type /login or /register.", Category.MISC, 0);
		instance = this;
		enabledByDefault();
	}

	@Override
	protected void onEnable() {
		forgetPasswordsInHistory();
	}

	/**
	 * What the chat box should show for this text: the same text, with every
	 * character after a password command replaced by a star (spaces stay, so
	 * "/register a b" shows as "/register * *"). The length never changes, so the
	 * cursor stays in the right place.
	 */
	public static String mask(String text) {
		if (instance == null || !instance.isEnabled() || text == null) {
			return text;
		}
		int start = passwordStart(text);
		if (start < 0) {
			return text;
		}
		char[] chars = text.toCharArray();
		for (int i = start; i < chars.length; i++) {
			if (chars[i] != ' ') {
				chars[i] = '*';
			}
		}
		return new String(chars);
	}

	/** False for password commands while the module is on: they aren't added to the chat history. */
	public static boolean shouldRemember(String message) {
		return instance == null || !instance.isEnabled() || !instance.history.isOn() || passwordStart(message) < 0;
	}

	/** Removes password commands that are already in the chat history (typed before the module was on). */
	public static void forgetPasswordsInHistory() {
		if (instance == null || !instance.isEnabled() || !instance.history.isOn()) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.ingameGUI == null) {
			return;
		}
		List<String> sent = mc.ingameGUI.getChatGUI().getSentMessages();
		for (Iterator<String> it = sent.iterator(); it.hasNext();) {
			if (passwordStart(it.next()) >= 0) {
				it.remove();
			}
		}
	}

	/**
	 * Where the password begins in a password command (just after the command
	 * and its space), or -1 if the text isn't a password command.
	 */
	static int passwordStart(String text) {
		int i = 0, n = text.length();
		while (i < n && text.charAt(i) == ' ') {
			i++;
		}
		if (i >= n || text.charAt(i) != '/') {
			return -1;
		}
		int nameStart = i + 1, nameEnd = nameStart;
		while (nameEnd < n && text.charAt(nameEnd) != ' ') {
			nameEnd++;
		}
		if (nameEnd >= n) {
			return -1; // no space yet, so no password yet
		}
		String name = text.substring(nameStart, nameEnd).toLowerCase();
		int colon = name.indexOf(':'); // "/authme:login" works too
		if (colon >= 0) {
			name = name.substring(colon + 1);
		}
		for (String command : PASSWORD_COMMANDS) {
			if (command.equals(name)) {
				return nameEnd + 1;
			}
		}
		return -1;
	}
}
