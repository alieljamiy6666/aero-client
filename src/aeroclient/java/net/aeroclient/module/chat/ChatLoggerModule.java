package net.aeroclient.module.chat;

import java.nio.charset.StandardCharsets;
import java.util.Calendar;

import net.aeroclient.chat.ChatText;
import net.aeroclient.event.KeyEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.event.WorldLoadEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.minecraft.util.text.ITextComponent;

/**
 * Keeps a log of your chat, one file per day, saved in the browser (nothing
 * is sent anywhere). Type /aerolog in chat, or press the Download Key, to
 * download today's log as a text file.
 */
public class ChatLoggerModule extends Module {

	private static ChatLoggerModule instance;

	private static final String FOLDER = "aeroclient/chatlogs";
	private static final int MAX_FILE = 1024 * 1024; // 1 MB a day is plenty

	private final KeybindSetting downloadKey = add(new KeybindSetting("Download Key",
			"Press this while playing to download today's chat log.", 0));

	private final StringBuilder pending = new StringBuilder();
	private final Calendar calendar = Calendar.getInstance();
	private int flushIn;
	private String where = "";

	public ChatLoggerModule() {
		super("Chat Logger", "Saves your chat to a log in the browser. /aerolog downloads it.", Category.CHAT, 0);
		instance = this;
		listen(TickEvent.class, e -> {
			if (this.pending.length() > 0 && --this.flushIn <= 0) {
				flush();
			}
		});
		listen(WorldLoadEvent.class, e -> {
			flush();
			this.where = describeWhere();
			if (!this.where.isEmpty()) {
				this.pending.append("\n--- ").append(time(true)).append(' ').append(this.where).append(" ---\n");
				this.flushIn = 100;
			}
		});
		listen(KeyEvent.class, e -> {
			if (e.isPressed() && !e.isRepeat() && e.getKey() != 0 && e.getKey() == this.downloadKey.getKey()
					&& this.mc.currentScreen == null) {
				download();
			}
		});
	}

	@Override
	protected void onDisable() {
		flush();
	}

	private String describeWhere() {
		if (this.mc.isIntegratedServerRunning()) {
			return "Singleplayer";
		}
		if (this.mc.getCurrentServerData() != null) {
			return "Server: " + this.mc.getCurrentServerData().serverIP;
		}
		return "";
	}

	/** A message was shown in chat. */
	public static void log(ITextComponent message) {
		ChatLoggerModule m = instance;
		if (m == null || !m.isEnabled()) {
			return;
		}
		String text = ChatText.plain(message).replace('\n', ' ').replace('\r', ' ');
		m.pending.append('[').append(m.time(false)).append("] ").append(text).append('\n');
		if (m.flushIn <= 0) {
			m.flushIn = 100; // save every 5 seconds at most, not on every message
		}
		if (m.pending.length() > 16384) {
			m.flush();
		}
	}

	private String time(boolean withDate) {
		this.calendar.setTimeInMillis(System.currentTimeMillis());
		StringBuilder sb = new StringBuilder();
		if (withDate) {
			sb.append(today()).append(' ');
		}
		two(sb, this.calendar.get(Calendar.HOUR_OF_DAY)).append(':');
		two(sb, this.calendar.get(Calendar.MINUTE)).append(':');
		return two(sb, this.calendar.get(Calendar.SECOND)).toString();
	}

	private String today() {
		this.calendar.setTimeInMillis(System.currentTimeMillis());
		StringBuilder sb = new StringBuilder();
		sb.append(this.calendar.get(Calendar.YEAR)).append('-');
		two(sb, this.calendar.get(Calendar.MONTH) + 1).append('-');
		return two(sb, this.calendar.get(Calendar.DAY_OF_MONTH)).toString();
	}

	private static StringBuilder two(StringBuilder sb, int n) {
		return sb.append(n < 10 ? "0" : "").append(n);
	}

	private void flush() {
		if (this.pending.length() == 0) {
			return;
		}
		try {
			VFile2 file = new VFile2(FOLDER, today() + ".txt");
			String old = file.exists() ? file.getAllChars() : "";
			if (old == null) {
				old = "";
			}
			if (old.length() < MAX_FILE) {
				file.setAllChars(old + this.pending);
			}
		} catch (Throwable t) {
			// storage can be full or blocked; chat keeps working either way
		}
		this.pending.setLength(0);
		this.flushIn = 0;
	}

	private void download() {
		flush();
		VFile2 file = new VFile2(FOLDER, today() + ".txt");
		String text = file.exists() ? file.getAllChars() : null;
		if (text == null || text.isEmpty()) {
			Toasts.info("Chat Logger", "Nothing logged yet today.");
			return;
		}
		EagRuntime.downloadFileWithName("chat-" + today() + ".txt", text.getBytes(StandardCharsets.UTF_8));
		Toasts.success("Chat log downloaded", "chat-" + today() + ".txt");
	}

	/** "/aerolog": downloads today's log. */
	public static boolean downloadCommand() {
		if (instance == null || !instance.isEnabled()) {
			Toasts.info("Chat Logger is off", "Turn it on in the Chat tab to keep a log.");
			return true;
		}
		instance.download();
		return true;
	}
}
