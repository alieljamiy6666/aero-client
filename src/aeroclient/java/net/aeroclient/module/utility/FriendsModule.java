package net.aeroclient.module.utility;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.chat.ChatText;
import net.aeroclient.config.ConfigManager;
import net.aeroclient.event.ChatReceiveEvent;
import net.aeroclient.event.ServerJoinEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.gui.AeroFriendsScreen;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ButtonSetting;
import net.aeroclient.toast.Toasts;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;

/**
 * Your friends list: add players by name, and Aero Client shows a green star
 * by their name in chat and in the Tab list, and tells you when one of them
 * comes online on the server you're on. Only you see it.
 */
public class FriendsModule extends Module {

	private static FriendsModule instance;

	private final BooleanSetting chatStar = add(new BooleanSetting("Chat Star", "A green star before friends' messages.", true));
	private final BooleanSetting tabStar = add(new BooleanSetting("Tab List Star", "A green star by friends in the Tab list.", true));
	private final BooleanSetting alerts = add(new BooleanSetting("Online Alerts", "A pop-up when a friend joins your server.", true));
	private final ButtonSetting open = add(new ButtonSetting("Open Friends List", "Add or remove friends.",
			() -> this.mc.displayGuiScreen(new AeroFriendsScreen(this.mc.currentScreen))));

	/** Names as typed (for showing) and lowercase (for matching). */
	private final List<String> names = new ArrayList<>();
	private final Set<String> lower = new HashSet<>();
	private final Set<String> online = new HashSet<>();
	private int scanIn;
	private boolean firstScan = true;

	public FriendsModule() {
		super("Friends List", "Stars your friends in chat and Tab, and says when they come online.", Category.UTILITY, 0);
		instance = this;
		enabledByDefault();
		listen(ChatReceiveEvent.class, e -> {
			if (!e.isCancelled() && e.getType() != ChatType.GAME_INFO && this.chatStar.isOn()) {
				String sender = ChatText.sender(e.getMessage());
				if (sender != null && isFriend(sender)) {
					ITextComponent star = new TextComponentString("★ ");
					star.setStyle(new Style().setColor(TextFormatting.GREEN));
					ITextComponent out = new TextComponentString("");
					out.appendSibling(star);
					out.appendSibling(e.getMessage());
					e.setMessage(out);
				}
			}
		});
		listen(ServerJoinEvent.class, e -> {
			this.firstScan = true;
			this.online.clear();
		});
		listen(TickEvent.class, e -> {
			if (--this.scanIn <= 0) {
				this.scanIn = 20;
				scan();
			}
		});
	}

	public static FriendsModule get() {
		return instance;
	}

	public static boolean isFriend(String name) {
		return instance != null && instance.isEnabled() && name != null && instance.lower.contains(name.toLowerCase(Locale.ROOT));
	}

	/** The Tab list name with a star for friends. */
	public static String tabName(String name, String formatted) {
		if (instance == null || !instance.tabStar.isOn() || !isFriend(name)) {
			return formatted;
		}
		return TextFormatting.GREEN + "★ " + TextFormatting.RESET + formatted;
	}

	public List<String> list() {
		return new ArrayList<>(this.names);
	}

	public boolean isOnline(String name) {
		return this.online.contains(name.toLowerCase(Locale.ROOT));
	}

	/** Adds a friend. Returns a problem to show, or null if it worked. */
	public String add(String name) {
		name = name == null ? "" : name.trim();
		if (!name.matches("[A-Za-z0-9_]{1,16}")) {
			return "Names are 1 to 16 letters, numbers or _";
		}
		if (this.lower.contains(name.toLowerCase(Locale.ROOT))) {
			return name + " is already your friend";
		}
		this.names.add(name);
		this.lower.add(name.toLowerCase(Locale.ROOT));
		ConfigManager.markDirty();
		refreshChat();
		return null;
	}

	public void remove(String name) {
		this.names.remove(name);
		this.lower.remove(name.toLowerCase(Locale.ROOT));
		ConfigManager.markDirty();
		refreshChat();
	}

	private void refreshChat() {
		if (this.mc.ingameGUI != null) {
			this.mc.ingameGUI.getChatGUI().refreshChat();
		}
	}

	/** Looks at who's online; a pop-up for each friend that just joined. */
	private void scan() {
		NetHandlerPlayClient c = this.mc.getConnection();
		if (c == null || this.names.isEmpty()) {
			return;
		}
		Set<String> now = new HashSet<>();
		for (NetworkPlayerInfo info : c.getPlayerInfoMap()) {
			String n = info.getGameProfile().getName();
			if (n != null && this.lower.contains(n.toLowerCase(Locale.ROOT))) {
				now.add(n.toLowerCase(Locale.ROOT));
				if (!this.firstScan && !this.online.contains(n.toLowerCase(Locale.ROOT)) && this.alerts.isOn()
						&& (this.mc.player == null || !n.equals(this.mc.player.getName()))) {
					Toasts.success("Friend online", n + " joined the server");
				}
			}
		}
		this.online.clear();
		this.online.addAll(now);
		this.firstScan = false;
	}

	@Override
	public void saveExtra(JSONObject json) {
		super.saveExtra(json);
		json.put("friends", new JSONArray(this.names));
	}

	@Override
	public void loadExtra(JSONObject json) {
		super.loadExtra(json);
		this.names.clear();
		this.lower.clear();
		JSONArray arr = json.optJSONArray("friends");
		if (arr != null) {
			for (int i = 0; i < arr.length(); i++) {
				String n = arr.optString(i, "");
				if (n.matches("[A-Za-z0-9_]{1,16}") && this.lower.add(n.toLowerCase(Locale.ROOT))) {
					this.names.add(n);
				}
			}
		}
	}
}
