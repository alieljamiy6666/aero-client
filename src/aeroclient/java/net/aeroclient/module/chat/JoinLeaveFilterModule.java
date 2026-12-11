package net.aeroclient.module.chat;

import java.util.regex.Pattern;

import net.aeroclient.chat.ChatText;
import net.aeroclient.event.ChatReceiveEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * Hides "joined the game" and "left the game" messages, which can flood chat
 * on a busy server. Knows the vanilla messages and common plugin ones like
 * "[+] Name" and "[-] Name".
 */
public class JoinLeaveFilterModule extends Module {

	private static final String NAME = "(?:\\[[^\\]]{1,24}\\] ?)?[A-Za-z0-9_]{1,16}";
	private static final Pattern JOIN = Pattern.compile("^(?:(?:\\[\\+\\]|\\+|>>|») ?" + NAME
			+ "|" + NAME + " (?:has )?joined(?: the (?:game|server))?[.!]?)$");
	private static final Pattern LEAVE = Pattern.compile("^(?:(?:\\[-\\]|-|<<|«) ?" + NAME
			+ "|" + NAME + " (?:has )?(?:left|quit)(?: the (?:game|server))?[.!]?)$");

	private final BooleanSetting joins = add(new BooleanSetting("Hide Joins", "Hide \"joined the game\" messages.", true));
	private final BooleanSetting leaves = add(new BooleanSetting("Hide Leaves", "Hide \"left the game\" messages.", true));

	public JoinLeaveFilterModule() {
		super("Join/Leave Filter", "Hides \"joined the game\" and \"left the game\" messages.", Category.CHAT, 0);
		listen(ChatReceiveEvent.class, e -> {
			if (!e.isCancelled() && e.getType() != ChatType.GAME_INFO && hide(e.getMessage())) {
				e.setCancelled(true);
			}
		});
	}

	private boolean hide(ITextComponent message) {
		if (message instanceof TextComponentTranslation) {
			String key = ((TextComponentTranslation) message).getKey();
			if (key.startsWith("multiplayer.player.joined")) {
				return this.joins.isOn();
			}
			if (key.equals("multiplayer.player.left")) {
				return this.leaves.isOn();
			}
		}
		String plain = ChatText.plain(message).trim();
		if (plain.length() > 48) {
			return false;
		}
		return (this.joins.isOn() && JOIN.matcher(plain).matches())
				|| (this.leaves.isOn() && LEAVE.matcher(plain).matches());
	}
}
