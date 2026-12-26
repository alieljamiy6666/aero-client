package net.aeroclient.social;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.aeroclient.account.AeroAccount;
import net.aeroclient.account.AeroServer;
import net.aeroclient.gui.AeroMenuBackground;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.profile.DefaultSkins;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Social (press P, or Social on the main menu), laid out like
 * OneClient's chats:
 *
 * <pre>
 * +----------------------+------------------------------------------+
 * | [Search Chats ] [+]  | (heads) Zuri, Candy...   (call)(+)(..)   |
 * | (head) Zuri, Candy.. |                                          |
 * |        Send a msg    |          ( chat bubble )                 |
 * | (head) Sam           |        It's lonely in here...            |
 * |        Sam: hey!     |   Be the first to send a message!        |
 * | ...                  |                                          |
 * | (you) AliTest  [ppl] | (you) Message Zuri...  (mic)(pic)(:))(>) |
 * +----------------------+------------------------------------------+
 * </pre>
 *
 * The people button opens Friends (online, all, requests, blocked, add a
 * friend). The + button makes a group chat (up to 24 people). Calls and
 * screen sharing are in a chat's top bar. It works the same in menus, in
 * singleplayer and in multiplayer.
 *
 * Drawn "immediate mode": every frame lays out its buttons and remembers
 * where they are for the next click.
 */
public class AeroSocialScreen extends GuiScreen implements Social.Listener {

	private static final int PAGE_CHAT = 1, PAGE_FRIENDS = 0, PAGE_RENAME = 2;
	private static final int B_NORMAL = 0, B_ACCENT = 1, B_DANGER = 2, B_GHOST = 3, B_GREEN = 4;
	private static final int TAB_ONLINE = 0, TAB_ALL = 1, TAB_PENDING = 2, TAB_BLOCKED = 3, TAB_ADD = 4;
	private static final float HEAD = 30.0F;

	private static String lastChat = null;
	private static int friendsTab = TAB_ONLINE;

	private final GuiScreen parent;
	private int page = PAGE_FRIENDS;
	private String chatKey = null; // "dm:name" or "g:id" while page == PAGE_CHAT

	// layout
	private float winX, winY, winW, winH, listW, rightX, rightW;
	private boolean narrow;

	// clickable things laid out in the last frame
	private static final class Hit {
		final float x, y, w, h;
		final Runnable action;

		Hit(float x, float y, float w, float h, Runnable action) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
			this.action = action;
		}
	}

	private final List<Hit> hits = new ArrayList<>(), building = new ArrayList<>();
	private String tip = null;

	// ---- looks: what's animating ----
	private final long openedAt = System.currentTimeMillis();
	private long pageAt = System.currentTimeMillis();
	private String pageSig = "";
	private float openScale = 1.0F, openCx = 0, openCy = 0;
	private final Map<String, Float> hoverAnim = new HashMap<>();
	private final Map<String, long[]> badgeAnim = new HashMap<>(); // key -> { count, popped at }
	private final Map<Social.Message, Long> seenAt = new HashMap<>();
	private String seenFor = null;
	private boolean seenLoaded = false;
	private float tabPillX = -1, tabPillW = 0;

	// text boxes
	private GuiTextField searchField, addField, statusField, messageField, groupField, pickSearch;
	/** A chat to open as soon as the list has it (a group that was just made). */
	private String openWhenLoaded;
	private final List<GuiTextField> fields = new ArrayList<>();
	private String addResult = "";
	private boolean addOk = false;

	// scrolling
	private float listScroll = 0, listMax = 0, msgScroll = 0, msgMax = 0, pageScroll = 0, pageMax = 0, pickScroll = 0,
			pickMax = 0;
	private boolean stickToBottom = true;
	private int lastMessageCount = -1;

	// the "Create group chat" window
	private boolean creating = false;
	private final List<String> picked = new ArrayList<>();

	// the emoji picker
	private boolean emojiOpen = false;
	private int emojiTab = 0;

	// a question over everything ("Block Sam?") with its answers
	private String confirmText = null;
	private String[] confirmLabels;
	private Runnable[] confirmActions;

	// wrapped message lines, so they aren't worked out every frame
	private final Map<Social.Message, List<String>> wrapped = new HashMap<>();
	private float wrappedFor = -1;

	// a picture shown big
	private Media.Item viewing = null;

	private String notice = "";
	private long noticeAt;

	public AeroSocialScreen(GuiScreen parent) {
		this.parent = parent;
	}

	// ---------------- set up ----------------

	@Override
	public void initGui() {
		Keyboard.enableRepeatEvents(true);
		this.winW = Math.min(this.width - 12, 560);
		this.winH = Math.min(this.height - 12, 330);
		this.winX = Math.round((this.width - this.winW) / 2.0F);
		this.winY = Math.round((this.height - this.winH) / 2.0F);
		this.narrow = this.winW < 430;
		this.listW = this.narrow ? 120 : 162;
		this.rightX = this.winX + this.listW;
		this.rightW = this.winW - this.listW;
		this.searchField = field(this.searchField, 24);
		this.addField = field(this.addField, 24);
		this.statusField = field(this.statusField, 48);
		this.messageField = field(this.messageField, 500);
		this.groupField = field(this.groupField, 32);
		this.pickSearch = field(this.pickSearch, 24);
		if (this.statusField.getText().isEmpty()) {
			this.statusField.setText(Social.myStatus);
		}
		Social.listen(this);
		Social.refresh();
		if (lastChat != null && this.chatKey == null && this.page == PAGE_FRIENDS) {
			openChat(lastChat);
		}
		this.wrappedFor = -1;
	}

	private GuiTextField field(GuiTextField old, int max) {
		GuiTextField f = new GuiTextField(this.fields.size(), this.fontRendererObj, 0, 0, 100, 10);
		f.setEnableBackgroundDrawing(false);
		f.setMaxStringLength(max);
		if (old != null) {
			f.setText(old.getText());
			f.setFocused(old.isFocused());
			this.fields.remove(old);
		}
		this.fields.add(f);
		return f;
	}

	@Override
	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
		Social.unlisten(this);
		Social.viewing = null;
		Media.stopVoice();
		if (Media.recording()) {
			Media.stopRecording(false);
		}
	}

	@Override
	public void changed() {
		// new data: the next frame draws it
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false; // chatting doesn't pause singleplayer
	}

	private void say(String text) {
		this.notice = text;
		this.noticeAt = System.currentTimeMillis();
	}

	// ---------------- pages ----------------

	/** Opens the chat with a friend (from the party bar's "Message"). */
	public void openChatWith(String name) {
		this.openWhenLoaded = null;
		openChat(Social.dmKey(name));
	}

	private void openChat(String key) {
		if (key.startsWith("g:")) {
			try {
				if (Social.group(Integer.parseInt(key.substring(2))) == null && Social.loadedOnce()) {
					return;
				}
			} catch (NumberFormatException e) {
				return;
			}
		} else if (Social.loadedOnce() && Social.friend(key.substring(3)) == null) {
			return;
		}
		this.page = PAGE_CHAT;
		this.chatKey = key;
		lastChat = key;
		Social.viewing = key;
		Social.markRead(key);
		Social.load(key);
		this.msgScroll = 0;
		this.stickToBottom = true;
		this.lastMessageCount = -1;
		this.emojiOpen = false;
		focusOnly(this.messageField);
	}

	private void goFriends(int tab) {
		this.page = PAGE_FRIENDS;
		friendsTab = tab;
		this.chatKey = null;
		lastChat = null;
		Social.viewing = null;
		this.pageScroll = 0;
		this.emojiOpen = false;
		focusOnly(tab == TAB_ADD ? this.addField : null);
	}

	private void focusOnly(GuiTextField f) {
		for (GuiTextField x : this.fields) {
			x.setFocused(x == f);
		}
	}

	private void confirm(String text, String[] labels, Runnable[] actions) {
		this.confirmText = text;
		this.confirmLabels = labels;
		this.confirmActions = actions;
	}

	// ---------------- heads ----------------

	/** A player's face (their preset skin; yours is your own skin). */
	private void head(String name, float x, float y, float size) {
		Social.drawHead(name, x, y, size);
	}

	/** A group's picture: two faces on top of each other. */
	private void groupHeads(Social.Group g, float x, float y, float size) {
		String me = AeroAccount.getUsername();
		List<String> others = new ArrayList<>();
		for (String m : g.members) {
			if (!m.equalsIgnoreCase(me)) {
				others.add(m);
			}
		}
		if (others.isEmpty()) {
			others.add(me);
		}
		float s = size * 0.72F;
		if (others.size() >= 2) {
			head(others.get(1), x + size - s, y, s);
		}
		RenderUtil.roundedRect(x - 1, y + size - s - 1, s + 2, s + 2, 1.5F, 0xFF0E1218);
		head(others.get(0), x, y + size - s, s);
	}

	/** What a group is called in the list: its name, or its people. */
	private static String groupTitle(Social.Group g) {
		if (g.name != null && !g.name.isEmpty() && !g.name.equals("Group chat")) {
			return g.name;
		}
		List<String> others = new ArrayList<>();
		for (String m : g.members) {
			if (!m.equalsIgnoreCase(AeroAccount.getUsername())) {
				others.add(m);
			}
		}
		return others.isEmpty() ? "Just you" : String.join(", ", others);
	}

	private static String lastSeen(Social.Friend f) {
		if (f.online) {
			return "Online";
		}
		if (f.lastSeen <= 0) {
			return "Offline";
		}
		long s = Math.max(0, (System.currentTimeMillis() - f.lastSeen) / 1000L);
		if (s < 120) {
			return "Last seen just now";
		}
		if (s < 3600) {
			return "Last seen " + (s / 60) + " minutes ago";
		}
		if (s < 86400) {
			long h = s / 3600;
			return "Last seen " + h + (h == 1 ? " hour ago" : " hours ago");
		}
		long d = s / 86400;
		return "Last seen " + d + (d == 1 ? " day ago" : " days ago");
	}

	// ---------------- drawing helpers ----------------

	private static float ease(float t) {
		t = Math.max(0, Math.min(1, t));
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	private static float easeBack(float t) {
		t = Math.max(0, Math.min(1, t));
		float c = 1.70158F;
		return 1 + (c + 1) * (float) Math.pow(t - 1, 3) + c * (float) Math.pow(t - 1, 2);
	}

	/** A value that glides to 1 while {@code on} (and back to 0), for smooth hovers. */
	private float hover(String key, boolean on) {
		Float v = this.hoverAnim.get(key);
		float n = (v == null ? 0.0F : v) + ((on ? 1.0F : 0.0F) - (v == null ? 0.0F : v)) * 0.3F;
		this.hoverAnim.put(key, n);
		return n;
	}

	/** Someone's online dot; online ones send out a soft ring now and then. */
	private void onlineDot(float cx, float cy, float r, boolean online, int edge, String who) {
		if (online) {
			float t = ((System.currentTimeMillis() + (who.hashCode() & 2047)) % 2400L) / 2400.0F;
			RenderUtil.circle(cx, cy, r + 1.0F + t * 3.5F, Theme.withAlpha(Theme.success, 0.32F * (1.0F - t)));
		}
		RenderUtil.circle(cx, cy, r + 1.0F, edge);
		RenderUtil.circle(cx, cy, r, online ? Theme.success : 0xFF4B5563);
	}

	private void hit(float x, float y, float w, float h, Runnable action) {
		this.building.add(new Hit(x, y, w, h, action));
	}

	/** A button: draws it, and remembers it for clicks. */
	private void button(float mx, float my, float x, float y, float w, float h, String label, PixelIcons.Icon icon,
			int kind, String tipText, Runnable action) {
		boolean over = Widgets.inside(mx, my, x, y, w, h);
		boolean live = action != null;
		int bg;
		switch (kind) {
		case B_ACCENT:
			bg = Theme.mix(Theme.accent, 0xFFFFFFFF, over && live ? 0.15F : 0.0F);
			break;
		case B_GREEN:
			bg = Theme.mix(0xFF16A34A, 0xFFFFFFFF, over && live ? 0.15F : 0.0F);
			break;
		case B_DANGER:
			bg = Theme.mix(0xFFDC2626, 0xFFFFFFFF, over && live ? 0.15F : 0.0F);
			break;
		case B_GHOST:
			bg = over && live ? 0x22FFFFFF : 0x00000000;
			break;
		default:
			bg = over && live ? 0xFF3D4A5E : 0xFF29323F;
			break;
		}
		if ((bg >>> 24) != 0) {
			RenderUtil.roundedRect(x, y, w, h, 5.0F, live ? bg : Theme.mix(bg, 0xFF151B24, 0.5F));
		}
		int fg = !live ? 0xFF4B5563 : kind == B_GHOST ? (over ? 0xFFFFFFFF : 0xFFB8C2D0) : 0xFFFFFFFF;
		float tw = label == null || label.isEmpty() ? 0 : this.fontRendererObj.getStringWidth(label);
		float iw = icon == null ? 0 : Math.max(7, icon.getWidth());
		float content = tw + (icon != null ? (tw > 0 ? iw + 4 : iw) : 0);
		float cx = x + (w - content) / 2.0F;
		if (icon != null) {
			icon.draw(Math.round(cx + (iw - icon.getWidth()) / 2.0F), Math.round(y + (h - icon.getHeight()) / 2.0F), 1.0F, fg);
			cx += tw > 0 ? iw + 4 : iw;
		}
		if (tw > 0) {
			this.fontRendererObj.drawString(label, cx, y + (h - 8) / 2.0F, fg, false);
		}
		if (over) {
			if (live) {
				Widgets.handCursor();
			}
			if (tipText != null) {
				this.tip = tipText;
			}
		}
		if (live) {
			hit(x, y, w, h, action);
		}
	}

	/** A text box with a rounded frame. */
	private void textBox(float mx, float my, GuiTextField field, float x, float y, float w, String placeholder) {
		GuiTextField f = setWidth(field, (int) w - 12);
		boolean over = Widgets.inside(mx, my, x, y, w, 16);
		RenderUtil.roundedRect(x, y, w, 16, 6.0F, f.isFocused() ? Theme.accent : over ? 0xFF3D4A5E : 0xFF2B3646);
		RenderUtil.roundedRect(x + 1, y + 1, w - 2, 14, 5.0F, 0xFF0C1117);
		f.xPosition = (int) x + 6;
		f.yPosition = (int) y + 4;
		if (f.getText().isEmpty()) { // the hint stays until they type
			this.fontRendererObj.drawString(TextUtil.trim(this.fontRendererObj, placeholder, (int) w - 12), x + 6, y + 4,
					0xFF5B6575, false);
		}
		f.drawTextBox();
		if (over) {
			Widgets.textCursor();
		}
		hit(x, y, w, 16, () -> focusOnly(f));
	}

	/** GuiTextField's width is fixed when it's made; remake it if the layout changed. */
	private GuiTextField setWidth(GuiTextField f, int w) {
		if (f.getWidth() == w) {
			return f;
		}
		GuiTextField n = new GuiTextField(f.getId(), this.fontRendererObj, f.xPosition, f.yPosition, w, 10);
		n.setEnableBackgroundDrawing(false);
		n.setMaxStringLength(f.getMaxStringLength());
		n.setText(f.getText());
		n.setFocused(f.isFocused());
		int i = this.fields.indexOf(f);
		if (i >= 0) {
			this.fields.set(i, n);
		}
		if (f == this.searchField) {
			this.searchField = n;
		} else if (f == this.addField) {
			this.addField = n;
		} else if (f == this.statusField) {
			this.statusField = n;
		} else if (f == this.messageField) {
			this.messageField = n;
		} else if (f == this.groupField) {
			this.groupField = n;
		} else if (f == this.pickSearch) {
			this.pickSearch = n;
		}
		return n;
	}

	private static String ago(long at) {
		long s = Math.max(0, (System.currentTimeMillis() - at) / 1000L);
		if (s < 60) {
			return "now";
		}
		if (s < 3600) {
			return (s / 60) + "m";
		}
		if (s < 86400) {
			return (s / 3600) + "h";
		}
		return (s / 86400) + "d";
	}

	/** A red number; it pops when it goes up. */
	private void badge(String key, float rightX, float cy, int n) {
		long now = System.currentTimeMillis();
		long[] st = this.badgeAnim.get(key);
		if (st == null) {
			st = new long[] { n, 0 };
			this.badgeAnim.put(key, st);
		} else if (n > st[0]) {
			st[1] = now;
		}
		st[0] = n;
		float pop = 1.0F + 0.5F * (1.0F - ease((now - st[1]) / 320.0F));
		String t = n > 99 ? "99+" : Integer.toString(n);
		float w = Math.max(10, this.fontRendererObj.getStringWidth(t) + 6);
		float bx = rightX - w / 2.0F;
		GlStateManager.pushMatrix();
		GlStateManager.translate(bx, cy, 0);
		GlStateManager.scale(pop, pop, 1);
		RenderUtil.glow(-w / 2.0F, -5, w, 10, 5, 3, 0x55EF4444);
		RenderUtil.roundedRect(-w / 2.0F, -5, w, 10, 5.0F, 0xFFEF4444);
		this.fontRendererObj.drawString(t, -this.fontRendererObj.getStringWidth(t) / 2.0F, -4, 0xFFFFFFFF, false);
		GlStateManager.popMatrix();
	}

	private float heading(String text, float x, float y, float w) {
		this.fontRendererObj.drawString(text, x, y + 2, 0xFF6B7585, false);
		RenderUtil.rect(x + this.fontRendererObj.getStringWidth(text) + 5, y + 5.5F, x + w, y + 6.5F, 0x12FFFFFF);
		return y + 14;
	}

	// ---------------- the frame ----------------

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.building.clear();
		this.tip = null;
		if (this.openWhenLoaded != null && Social.group(Integer.parseInt(this.openWhenLoaded.substring(2))) != null) {
			openChat(this.openWhenLoaded);
			this.openWhenLoaded = null;
		}
		Media.pollPicker((ok, msg) -> {
			if (!ok) {
				say(msg);
			}
		});
		if (this.chatKey != null) {
			Media.pollRecording(this.chatKey, (ok, msg) -> {
				if (!ok) {
					say(msg);
				}
			});
		}
		if (this.mc.world == null) {
			AeroMenuBackground.drawForScreen(this.mc, this.width, this.height);
		}
		long now = System.currentTimeMillis();
		float since = (now - this.openedAt) / 1000.0F;
		RenderUtil.gradientV(0, 0, this.width, this.height, Theme.withAlpha(0xFF060A10, 0.6F * ease(since / 0.25F)),
				Theme.withAlpha(0xFF060A10, 0.8F * ease(since / 0.25F)));
		// the window pops in when it opens
		this.openScale = since >= 0.32F ? 1.0F : 0.93F + 0.07F * easeBack(since / 0.32F);
		this.openCx = this.winX + this.winW / 2.0F;
		this.openCy = this.winY + this.winH / 2.0F;
		if (this.openScale != 1.0F) {
			GlStateManager.pushMatrix();
			GlStateManager.translate(this.openCx, this.openCy, 0);
			GlStateManager.scale(this.openScale, this.openScale, 1);
			GlStateManager.translate(-this.openCx, -this.openCy, 0);
			mouseX = Math.round((mouseX - this.openCx) / this.openScale + this.openCx);
			mouseY = Math.round((mouseY - this.openCy) / this.openScale + this.openCy);
		}
		boolean overlay = this.confirmText != null || this.creating || this.viewing != null;
		float mx = overlay ? -1000 : mouseX, my = overlay ? -1000 : mouseY;
		Widgets.panel(this.winX, this.winY, this.winW, this.winH, 12.0F, 0xFF2B3646, 0xFF151B24, 0xFF0C1016, 18.0F,
				Theme.withAlpha(Theme.accent, 0.16F), 1.0F);
		// a thin shine along the top, and the chat list a little darker
		RenderUtil.gradientH(this.winX + 18, this.winY + 1, this.winX + this.winW / 2.0F, this.winY + 2,
				Theme.withAlpha(Theme.accent, 0.0F), Theme.withAlpha(Theme.accentLight, 0.7F));
		RenderUtil.gradientH(this.winX + this.winW / 2.0F, this.winY + 1, this.winX + this.winW - 18, this.winY + 2,
				Theme.withAlpha(Theme.accentLight, 0.7F), Theme.withAlpha(Theme.accent, 0.0F));
		RenderUtil.roundedRectGradient(this.winX + 3, this.winY + 3, this.listW - 5, this.winH - 6, 10.0F, 0x5A080B10, 0x8C080B10);
		String sig = this.page + ":" + this.chatKey + ":" + friendsTab;
		if (!sig.equals(this.pageSig)) {
			this.pageSig = sig;
			this.pageAt = now;
		}

		if (!AeroServer.isSetUp() || !AeroAccount.isLoggedIn()) {
			drawSignedOut(mx, my);
		} else {
			drawList(mx, my);
			switch (this.page) {
			case PAGE_CHAT:
				drawChat(mx, my);
				break;
			case PAGE_RENAME:
				drawRename(mx, my);
				break;
			default:
				drawFriends(mx, my);
				break;
			}
			// switching page or chat: the new one fades in
			float fade = 1.0F - ease((now - this.pageAt) / 220.0F);
			if (fade > 0.01F && now - this.openedAt > 300) {
				RenderUtil.gradientV(this.rightX + 1, this.winY + 3, this.winX + this.winW - 3, this.winY + this.winH - 3,
						Theme.withAlpha(0xFF151B24, fade), Theme.withAlpha(0xFF0C1016, fade));
			}
			drawCallStrip(mx, my);
		}
		// close
		button(mx, my, this.winX + this.winW - 20, this.winY + 7, 14, 14, "", PixelIcons.CLOSE, B_GHOST, "Close (Esc)",
				() -> this.mc.displayGuiScreen(this.parent));
		// a short note ("That picture is too big")
		String note = System.currentTimeMillis() - this.noticeAt < 5000 ? this.notice : Calls.message();
		if (!note.isEmpty()) {
			float tw = this.fontRendererObj.getStringWidth(note) + 14;
			float nx = this.rightX + (this.rightW - tw) / 2.0F, ny = this.winY + this.winH - 52;
			RenderUtil.roundedRect(nx, ny, tw, 14, 6.0F, 0xEE1F2937);
			Widgets.textCentered(this.fontRendererObj, note, nx + tw / 2.0F, ny + 3, 0xFFFDE68A, 1.0F);
		}

		if (this.creating) {
			drawCreateGroup(mouseX, mouseY);
		}
		if (this.viewing != null) {
			drawViewer(mouseX, mouseY);
		}
		if (this.confirmText != null) {
			drawConfirm(mouseX, mouseY);
		}
		if (this.openScale != 1.0F) {
			GlStateManager.popMatrix();
		}
		if (this.tip != null) {
			Widgets.tooltip(this.fontRendererObj, this.tip, mouseX, mouseY, this.width, this.height, false, 1.0F);
		}
		this.hits.clear();
		this.hits.addAll(this.building);
	}

	private void drawSignedOut(float mx, float my) {
		float cx = this.winX + this.winW / 2.0F, cy = this.winY + this.winH / 2.0F;
		PixelIcons.USERS.drawCentered(cx, cy - 40, 3.0F, 0xFF2B3646);
		Widgets.textCentered(this.fontRendererObj, "Aero Social", cx, cy - 18, 0xFFFFFFFF, 1.0F);
		if (!AeroServer.isSetUp()) {
			Widgets.textCentered(this.fontRendererObj, "Friends and chat work in the browser version", cx, cy - 4,
					Theme.textFaded, 1.0F);
			Widgets.textCentered(this.fontRendererObj, "of Aero Client.", cx, cy + 6,
					Theme.textFaded, 1.0F);
			return;
		}
		Widgets.textCentered(this.fontRendererObj, "Log in to your Aero account to add friends,", cx, cy - 4,
				Theme.textFaded, 1.0F);
		Widgets.textCentered(this.fontRendererObj, "chat, call and share your screen.", cx, cy + 6, Theme.textFaded, 1.0F);
		button(mx, my, cx - 60, cy + 22, 120, 18, "Log in or sign up", PixelIcons.PROFILE, B_ACCENT, null,
				() -> this.mc.displayGuiScreen(new net.aeroclient.gui.setup.AeroAccountScreen(this)));
	}

	// ---------------- the chat list (left) ----------------

	/** One row of the chat list: a friend (a direct chat) or a group. */
	private static final class Row {
		final String key, title, preview;
		final Social.Friend friend;
		final Social.Group group;
		final int unread;
		final long last;

		Row(String key, String title, String preview, Social.Friend friend, Social.Group group, int unread, long last) {
			this.key = key;
			this.title = title;
			this.preview = preview;
			this.friend = friend;
			this.group = group;
			this.unread = unread;
			this.last = last;
		}
	}

	private List<Row> rows() {
		String q = this.searchField.getText().trim().toLowerCase();
		List<Row> out = new ArrayList<>();
		for (Social.Group g : Social.groups) {
			String t = groupTitle(g);
			String pv = g.previewText.isEmpty() ? "Send a message"
					: (g.previewFrom.isEmpty() ? "" : g.previewFrom + ": ") + g.previewText;
			if (q.isEmpty() || t.toLowerCase().contains(q) || String.join(" ", g.members).toLowerCase().contains(q)) {
				out.add(new Row("g:" + g.id, t, pv, null, g, g.unread, g.last));
			}
		}
		for (Social.Friend f : Social.friends) {
			String pv = f.previewText.isEmpty() ? (f.status.isEmpty() ? (f.online ? "Online" : "Send a message") : f.status)
					: (f.previewFrom.equals("You") ? "You: " : "") + f.previewText;
			if (q.isEmpty() || f.name.toLowerCase().contains(q)) {
				out.add(new Row(Social.dmKey(f.name), f.name, pv, f, null, f.unread, f.last));
			}
		}
		// newest chats first, then online friends
		out.sort((a, b) -> a.last != b.last ? Long.compare(b.last, a.last)
				: (a.friend != null && b.friend != null && a.friend.online != b.friend.online) ? (a.friend.online ? -1 : 1)
						: a.title.compareToIgnoreCase(b.title));
		return out;
	}

	private void drawList(float mx, float my) {
		float x = this.winX + 8, w = this.listW - 16;
		// search and "new group chat"
		textBox(mx, my, this.searchField, x, this.winY + 8, w - 20, "Search Chats");
		button(mx, my, x + w - 17, this.winY + 8, 17, 16, "", PixelIcons.PLUS, B_NORMAL, "Create group chat", () -> {
			this.creating = true;
			this.picked.clear();
			this.pickSearch.setText("");
			this.pickScroll = 0;
			focusOnly(this.pickSearch);
		});

		boolean partyStrip = Party.inParty() || !Party.invites().isEmpty() || !net.aeroclient.world.HostWorld.invites().isEmpty();
		float top = this.winY + 30, bottom = this.winY + this.winH - 30 - (partyStrip ? 24 : 0);
		if (!Social.incoming.isEmpty()) {
			int n = Social.incoming.size();
			boolean over = Widgets.inside(mx, my, x, top, w, 18);
			float hv = hover("reqbar", over);
			RenderUtil.roundedRect(x, top, w, 18, 6.0F, Theme.withAlpha(Theme.accent, 0.14F + 0.10F * hv));
			RenderUtil.roundedOutline(x, top, w, 18, 6.0F, 1.0F, Theme.withAlpha(Theme.accent, 0.45F));
			PixelIcons.ADD_FRIEND.draw(x + 6, top + 5, 1.0F, Theme.accentLight);
			this.fontRendererObj.drawString(n == 1 ? "1 friend request" : n + " friend requests", x + 18, top + 5, 0xFFFFFFFF, false);
			badge("reqbar", x + w - 4, top + 9, n);
			if (over) {
				Widgets.handCursor();
			}
			hit(x, top, w, 18, () -> goFriends(TAB_PENDING));
			top += 22;
		}
		float rowH = 26, y = top - this.listScroll;
		List<Row> rows = rows();
		RenderUtil.pushClip(this.winX + 3, top, this.rightX - 2, bottom);
		if (rows.isEmpty()) {
			String hint = !Social.loadedOnce() ? (Social.lastError().isEmpty() ? "Loading..." : Social.lastError())
					: !this.searchField.getText().isEmpty() ? "No chats found."
							: "No chats yet. Add a friend with the people button below.";
			List<String> lines = this.fontRendererObj.listFormattedStringToWidth(hint, (int) w - 4);
			for (int i = 0; i < lines.size(); i++) {
				this.fontRendererObj.drawString(lines.get(i), x + 2, top + 6 + i * 10, 0xFF6B7585, false);
			}
		}
		for (Row r : rows) {
			if (y + rowH >= top && y <= bottom) {
				boolean sel = this.page == PAGE_CHAT && r.key.equals(this.chatKey);
				boolean over = Widgets.inside(mx, my, x - 2, y, w + 4, rowH - 2) && my >= top && my < bottom;
				float hv = hover("row:" + r.key, over || sel);
				if (hv > 0.01F) {
					RenderUtil.roundedRect(x - 2, y, w + 4, rowH - 2, 6.0F,
							Theme.withAlpha(0xFFFFFFFF, sel ? 0.09F + 0.06F * hv : 0.075F * hv));
				}
				if (sel) { // the open chat: a little accent bar on its left
					float bh = (rowH - 12) * ease((System.currentTimeMillis() - this.pageAt) / 200.0F);
					RenderUtil.roundedRect(x - 6, y + (rowH - 2) / 2.0F - bh / 2.0F, 3, bh, 1.5F, Theme.accent);
				}
				if (r.group != null) {
					groupHeads(r.group, x + 1, y + 3, 18);
				} else {
					head(r.friend.name, x + 1, y + 3, 18);
					onlineDot(x + 18, y + 19, 2.5F, r.friend.online, 0xFF10151C, r.friend.name);
				}
				float tx = x + 24, tw = w - 24 - (r.unread > 0 ? 14 : 0);
				Emoji.draw(this.fontRendererObj, Emoji.trim(this.fontRendererObj, r.title, (int) tw), tx, y + 4,
						r.unread > 0 || sel ? 0xFFFFFFFF : 0xFFD1D5DB);
				Emoji.draw(this.fontRendererObj, Emoji.trim(this.fontRendererObj, r.preview, (int) tw), tx, y + 14,
						r.unread > 0 ? 0xFFB8C2D0 : 0xFF6B7585);
				if (r.unread > 0) {
					badge("row:" + r.key, x + w, y + 12, r.unread);
				}
				if (over) {
					Widgets.handCursor();
					final String key = r.key;
					hit(x - 2, y, w + 4, rowH - 2, () -> openChat(key));
				}
			}
			y += rowH;
		}
		RenderUtil.popClip();
		this.listMax = Math.max(0, (y + this.listScroll) - bottom + 4);

		if (partyStrip) {
			drawPartyStrip(mx, my, x, bottom + 2, w);
		}

		// you, and the Friends button
		float by = this.winY + this.winH - 26;
		RenderUtil.rect(x, by - 3, x + w, by - 2, 0x12FFFFFF);
		head(AeroAccount.getUsername(), x + 1, by + 3, 14);
		onlineDot(x + 14, by + 16, 2.0F, Social.isLive(), 0xFF10151C, AeroAccount.getUsername());
		this.fontRendererObj.drawString(TextUtil.trim(this.fontRendererObj, AeroAccount.getUsername(), (int) w - 44), x + 20,
				by + 2, 0xFFFFFFFF, false);
		String st = !Social.isLive() ? "Connecting..." : Social.myStatus.isEmpty() ? "Online" : Social.myStatus;
		Emoji.draw(this.fontRendererObj, Emoji.trim(this.fontRendererObj, st, (int) w - 44), x + 20, by + 11, 0xFF6B7585);
		boolean onFriends = this.page == PAGE_FRIENDS;
		if (!Social.incoming.isEmpty() && !onFriends) { // friend requests waiting: the button glows
			float pulse = 0.5F + 0.5F * (float) Math.sin(System.currentTimeMillis() / 380.0D);
			RenderUtil.glow(x + w - 20, by + 2, 20, 16, 5, 3 + 3 * pulse, Theme.withAlpha(Theme.accent, 0.45F));
		}
		button(mx, my, x + w - 20, by + 2, 20, 16, "", PixelIcons.ADD_FRIEND, onFriends || !Social.incoming.isEmpty() ? B_ACCENT
				: B_NORMAL, "Friends and friend requests", () -> goFriends(Social.incoming.isEmpty() ? TAB_ONLINE : TAB_PENDING));
		if (!Social.incoming.isEmpty()) {
			badge("requests", x + w + 3, by + 2, Social.incoming.size());
		}
	}

	/** Your Friends Party (Step 39) above your name: faces, voice and leave; or an invite to answer. */
	private void drawPartyStrip(float mx, float my, float x, float y, float w) {
		RenderUtil.roundedRect(x - 2, y, w + 4, 20, 6.0F, 0x1A3B82F6);
		if (!net.aeroclient.world.HostWorld.invites().isEmpty()) { // Host World: an invite to a friend's world
			net.aeroclient.world.HostWorld.Invite inv = net.aeroclient.world.HostWorld.invites().get(0);
			head(inv.from, x + 2, y + 4, 12);
			this.fontRendererObj.drawString(TextUtil.trim(this.fontRendererObj, inv.from + "'s world", (int) w - 58), x + 18,
					y + 6, 0xFFFFFFFF, false);
			button(mx, my, x + w - 38, y + 2, 18, 16, "", PixelIcons.PLAY, B_GREEN, "Join \"" + inv.world + "\"",
					() -> net.aeroclient.world.HostWorld.join(inv));
			button(mx, my, x + w - 18, y + 2, 18, 16, "", PixelIcons.CLOSE, B_NORMAL, "Not now",
					() -> net.aeroclient.world.HostWorld.dismiss(inv));
			return;
		}
		if (!Party.invites().isEmpty()) {
			Party.Invite inv = Party.invites().get(0);
			head(inv.from, x + 2, y + 4, 12);
			this.fontRendererObj.drawString(TextUtil.trim(this.fontRendererObj, inv.from + "'s party", (int) w - 58), x + 18,
					y + 6, 0xFFFFFFFF, false);
			button(mx, my, x + w - 38, y + 2, 18, 16, "", PixelIcons.CHECK, B_GREEN, "Join the party",
					() -> Party.accept(inv, (ok, msg, j) -> say(ok ? "You joined " + inv.from + "'s party." : msg)));
			button(mx, my, x + w - 18, y + 2, 18, 16, "", PixelIcons.CLOSE, B_NORMAL, "Not now", () -> Party.decline(inv));
			return;
		}
		float hx = x + 2;
		int shown = 0;
		int room = (int) ((w - 44) / 13);
		for (Party.Member m : Party.members()) {
			if (shown >= room) {
				this.fontRendererObj.drawString("+" + (Party.members().size() - shown), hx, y + 6, 0xFF94A3B8, false);
				break;
			}
			if (Party.isTalking(m.name)) {
				RenderUtil.roundedRect(hx - 1.5F, y + 2.5F, 15, 15, 3.0F, 0xFF22C55E);
			}
			head(m.name, hx, y + 4, 12);
			if (!m.online) {
				RenderUtil.rect(hx, y + 4, hx + 12, y + 16, 0x99000000);
			}
			if (m.name.equalsIgnoreCase(Party.leader())) {
				RenderUtil.rect(hx + 3, y + 2, hx + 9, y + 3.5F, 0xFFFACC15);
			}
			if (Widgets.inside(mx, my, hx, y + 4, 12, 12)) {
				this.tip = m.name + (m.name.equalsIgnoreCase(Party.leader()) ? " (leader)" : "")
						+ (!m.online ? " - offline" : m.voice ? (m.muted ? " - muted" : " - in voice") : "");
			}
			hx += 13;
			shown++;
		}
		if (shown == Party.members().size() && hx + 30 < x + w - 40) {
			this.fontRendererObj.drawString("Party", hx + 3, y + 6, 0xFF8B95A5, false);
		}
		if (Party.members().size() >= 2 && Party.voiceSupported()) {
			boolean v = Party.inVoice();
			button(mx, my, x + w - 38, y + 2, 18, 16, "", PixelIcons.MIC, !v ? B_NORMAL : Party.muted() ? B_DANGER : B_GREEN,
					!v ? "Join the voice chat" : Party.muted() ? "Unmute" : "Mute", () -> {
						if (!Party.inVoice()) {
							Party.toggleVoice();
						} else {
							Party.setMuted(!Party.muted());
						}
					});
		}
		button(mx, my, x + w - 18, y + 2, 18, 16, "", PixelIcons.EXIT, B_NORMAL, "Leave the party",
				() -> confirm("Leave the party?", new String[] { "Leave", "Cancel" },
						new Runnable[] { () -> Party.leave(null), null }));
	}

	// ---------------- a chat ----------------

	private void drawChat(float mx, float my) {
		boolean group = this.chatKey.startsWith("g:");
		Social.Friend friend = group ? null : Social.friend(this.chatKey.substring(3));
		Social.Group g = null;
		if (group) {
			try {
				g = Social.group(Integer.parseInt(this.chatKey.substring(2)));
			} catch (NumberFormatException e) {
				g = null;
			}
		}
		if (friend == null && g == null) {
			if (Social.loadedOnce()) {
				goFriends(TAB_ONLINE); // not a friend / group any more
			}
			return;
		}
		float x = this.rightX + 10, right = this.winX + this.winW - 26;
		// the top bar: picture, name, who / online, buttons
		String title = group ? groupTitle(g) : friend.name;
		String sub = group ? g.members.size() + " members" : !friend.status.isEmpty() ? friend.status : lastSeen(friend);
		if (group) {
			groupHeads(g, x, this.winY + 7, 18);
		} else {
			head(friend.name, x, this.winY + 7, 18);
			onlineDot(x + 17, this.winY + 23, 2.5F, friend.online, 0xFF151B24, friend.name);
		}
		int nButtons = group ? 4 : 3;
		float bx = right - nButtons * 19;
		Emoji.draw(this.fontRendererObj, Emoji.trim(this.fontRendererObj, title, (int) (bx - x - 30)), x + 24,
				this.winY + 8, 0xFFFFFFFF);
		Emoji.draw(this.fontRendererObj, Emoji.trim(this.fontRendererObj, sub, (int) (bx - x - 30)), x + 24, this.winY + 18,
				0xFF6B7585);
		if (!group) {
			final Social.Friend f = friend;
			boolean canCall = Calls.supported() && f.online && Calls.state() == Calls.State.IDLE;
			button(mx, my, bx, this.winY + 8, 17, 15, "", PixelIcons.PHONE, B_GHOST,
					!Calls.supported() ? "Calls work in the browser version" : !f.online ? f.name + " is offline"
							: Calls.state() != Calls.State.IDLE ? "You're already in a call" : "Voice call",
					canCall ? () -> Calls.askToCall(f.name, false) : null);
			button(mx, my, bx + 19, this.winY + 8, 17, 15, "", PixelIcons.SCREEN, B_GHOST,
					!Calls.supported() ? "Screen sharing works in the browser version" : "Call and share your screen",
					canCall && Calls.canShareScreen() ? () -> Calls.askToCall(f.name, true) : null);
			button(mx, my, bx + 38, this.winY + 8, 17, 15, "...", null, B_GHOST, "More", () -> friendMenu(f.name));
		} else {
			final Social.Group gg = g;
			button(mx, my, bx, this.winY + 8, 17, 15, "", PixelIcons.PLUS, B_GHOST, "Add people", () -> addToGroupMenu(gg));
			button(mx, my, bx + 19, this.winY + 8, 17, 15, "", PixelIcons.USERS, B_GHOST,
					"Members: " + String.join(", ", gg.members), () -> confirm(groupTitle(gg) + "\n\nMembers: "
							+ String.join(", ", gg.members), new String[] { "OK" }, new Runnable[] { null }));
			button(mx, my, bx + 38, this.winY + 8, 17, 15, "", PixelIcons.GEAR, B_GHOST, "Rename", () -> renameMenu(gg));
			button(mx, my, bx + 57, this.winY + 8, 17, 15, "", PixelIcons.TRASH, B_GHOST, "Leave the group",
					() -> confirm("Leave " + groupTitle(gg) + "?", new String[] { "Leave", "Stay" }, new Runnable[] {
							() -> Social.leaveGroup(gg.id, (ok, msg, j) -> goFriends(TAB_ONLINE)), null }));
		}
		RenderUtil.rect(this.rightX + 6, this.winY + HEAD, this.winX + this.winW - 6, this.winY + HEAD + 1, 0x12FFFFFF);

		// messages
		Social.Chat chat = Social.chat(this.chatKey);
		float top = this.winY + HEAD + 2, bottom = this.winY + this.winH - 30;
		float w = this.winX + this.winW - 12 - x;
		float textX = x + 18, textW = w - 22;
		if (this.wrappedFor != textW) {
			this.wrapped.clear();
			this.wrappedFor = textW;
		}
		if (chat.messages.size() != this.lastMessageCount) {
			if (this.lastMessageCount >= 0 && this.msgScroll < 4) {
				this.stickToBottom = true;
			}
			this.lastMessageCount = chat.messages.size();
		}
		float total = 0;
		List<float[]> heights = new ArrayList<>();
		String prevFrom = null;
		long prevAt = 0;
		for (Social.Message m : chat.messages) {
			boolean showName = !m.from.isEmpty() && (!m.from.equals(prevFrom) || m.at - prevAt > 5 * 60 * 1000L);
			List<String> lines = this.wrapped.get(m);
			if (lines == null) {
				lines = m.text.isEmpty() ? new ArrayList<>() : Emoji.wrap(this.fontRendererObj, m.text, (int) textW);
				this.wrapped.put(m, lines);
			}
			float mh = mediaHeight(m, textW);
			float h = m.from.isEmpty() ? 13 : lines.size() * 10 + (showName ? 11 : 0) + (mh > 0 ? mh + 3 : 0) + 3;
			if (showName && prevFrom != null) {
				h += 4;
			}
			heights.add(new float[] { h, showName ? 1 : 0, mh });
			total += h;
			prevFrom = m.from;
			prevAt = m.at;
		}
		float view = bottom - top;
		this.msgMax = Math.max(0, total - view + 8);
		if (this.stickToBottom) {
			this.msgScroll = 0;
		}
		this.msgScroll = Math.max(0, Math.min(this.msgMax, this.msgScroll));
		float y = bottom - 4 - total + this.msgScroll;
		RenderUtil.pushClip(this.rightX + 2, top, this.winX + this.winW - 2, bottom);
		if (chat.messages.isEmpty()) {
			float cx = this.rightX + this.rightW / 2.0F, cy = (top + bottom) / 2.0F;
			if (chat.loaded) { // like OneClient: "It's lonely in here..."
				RenderUtil.circle(cx, cy - 16, 13.0F, 0xFF1F2834);
				PixelIcons.CHAT.drawCentered(cx, cy - 16, 2.0F, 0xFF6B7585);
				Widgets.textCentered(this.fontRendererObj, "It's lonely in here...", cx, cy + 3, 0xFFD1D5DB, 1.0F);
				Widgets.textCentered(this.fontRendererObj, "Be the first to send a message!", cx, cy + 14, 0xFF6B7585, 1.0F);
			} else {
				Widgets.textCentered(this.fontRendererObj, "Loading...", cx, cy, 0xFF6B7585, 1.0F);
			}
		}
		String me = AeroAccount.getUsername();
		// what was there when the chat opened (or loaded) doesn't animate; new ones slide up and fade in
		long now = System.currentTimeMillis();
		if (!this.chatKey.equals(this.seenFor)) {
			this.seenFor = this.chatKey;
			this.seenAt.clear();
			this.seenLoaded = false;
		}
		if (!this.seenLoaded) {
			for (Social.Message m : chat.messages) {
				this.seenAt.put(m, 0L);
			}
			this.seenLoaded = chat.loaded;
		}
		for (int i = 0; i < chat.messages.size(); i++) {
			Social.Message m = chat.messages.get(i);
			float[] hh = heights.get(i);
			float h = hh[0];
			Long seen = this.seenAt.get(m);
			if (seen == null) {
				seen = now;
				this.seenAt.put(m, now);
			}
			float in = seen == 0L ? 1.0F : ease((now - seen) / 300.0F);
			float slide = (1.0F - in) * 8.0F;
			int textCol = Theme.withAlpha(m.failed ? 0xFF9CA3AF : 0xFFE5E7EB, Math.max(0.06F, in));
			y += slide;
			if (y + h >= top && y <= bottom) {
				if (m.from.isEmpty()) { // a note, like "Ali made the group"
					Widgets.textCentered(this.fontRendererObj, m.text, x + w / 2.0F, y + 2, 0xFF6B7585, 1.0F);
				} else {
					float ly = y;
					if (hh[1] > 0) {
						if (i > 0) {
							ly += 4;
						}
						head(m.from, x, ly, 13);
						boolean mine = m.from.equalsIgnoreCase(me);
						this.fontRendererObj.drawString(m.from, textX, ly, mine ? Theme.accentLight : 0xFFFACC15, false);
						this.fontRendererObj.drawString(m.failed ? "not sent" : m.pending ? "sending..." : ago(m.at),
								textX + this.fontRendererObj.getStringWidth(m.from) + 6, ly, m.failed ? Theme.danger : 0xFF4B5563,
								false);
						ly += 11;
					}
					if (hh[2] > 0) {
						drawMedia(mx, my, m, textX, ly, textW, hh[2], top, bottom);
						ly += hh[2] + 3;
					}
					for (String line : this.wrapped.get(m)) {
						Emoji.draw(this.fontRendererObj, line, textX, ly, textCol);
						ly += 10;
					}
				}
			}
			y += h - slide;
		}
		RenderUtil.popClip();
		if (this.msgScroll > 4) {
			button(mx, my, this.rightX + this.rightW / 2.0F - 30, bottom - 18, 60, 14, "Newest", PixelIcons.DOWN, B_NORMAL,
					null, () -> this.stickToBottom = true);
		}
		drawMessageBar(mx, my, x, bottom + 4, this.winX + this.winW - 10 - x, title);
	}

	/** How tall a message's picture / voice message is drawn (0 = none). */
	/** How much to grow or shrink a picture in the chat: big ones fit in 150x100, tiny ones grow (up to 3x) so they aren't specks. */
	private static float pictureScale(int w, int h, float maxW) {
		float fit = Math.min(Math.min(maxW, 150.0F) / w, 100.0F / h);
		float grow = Math.max(1.0F, Math.min(3.0F, 64.0F / Math.max(w, h)));
		return Math.min(fit, grow);
	}

	/** The replays saved from chats this time (by message), so the card says Saved. */
	private static final java.util.Map<String, String> savedReplays = new java.util.HashMap<>();

	/** A replay a friend sent (or you sent): its length, and a button to save it to your replays. */
	private void drawReplayCard(float mx, float my, Social.Message m, float x, float y, float maxW, float h, float top, float bottom) {
		float w = Math.min(maxW, 170);
		RenderUtil.roundedRect(x, y, w, h, 7.0F, 0xFF1F2834);
		RenderUtil.circle(x + 12, y + h / 2.0F, 7.0F, Theme.accent);
		PixelIcons.PLAY.drawCentered(x + 12.5F, y + h / 2.0F, 1.0F, 0xFFFFFFFF);
		boolean plan = m.mediaKind.equals("plan");
		int secs = Math.max(1, m.mediaDur / 1000);
		this.fontRendererObj.drawString(plan ? "Build plan" : "Replay", x + 24, y + 4, 0xFFFFFFFF, false);
		this.fontRendererObj.drawString(plan ? "a ghost to build" : secs / 60 + ":" + (secs % 60 < 10 ? "0" : "") + secs % 60, x + 24, y + 14,
				0xFF9CA3AF, false);
		if (m.mediaId.isEmpty()) {
			this.fontRendererObj.drawString(m.failed ? "Didn't send" : "Sending...", x + w - 62, y + h / 2.0F - 4,
					m.failed ? Theme.danger : 0xFF9CA3AF, false);
			return;
		}
		boolean mine = m.from.equalsIgnoreCase(net.aeroclient.account.AeroAccount.getUsername());
		String saved = savedReplays.get(m.mediaId);
		String label;
		if (mine) {
			label = "Sent";
		} else if (saved != null) {
			label = "Saved";
		} else {
			Media.Item it = y + h >= top && y <= bottom ? Media.get(m.mediaId, m.mediaKind) : null;
			String act = plan ? "Show It" : "Save";
			label = it == null ? act : it.failed ? "Gone" : it.file == null ? "Getting..." : act;
		}
		float bw = 48, bx = x + w - bw - 5, by = y + 5;
		boolean can = !mine && saved == null && ("Save".equals(label) || "Show It".equals(label));
		boolean over = can && Widgets.inside(mx, my, bx, by, bw, h - 10) && my >= top && my < bottom;
		RenderUtil.roundedRect(bx, by, bw, h - 10, 5.0F, can ? (over ? Theme.accentLight : Theme.accent) : 0xFF2B3646);
		TextUtil.drawCentered(this.fontRendererObj, label, bx + bw / 2, by + (h - 10) / 2.0F - 4, can ? 0xFF0B1220 : 0xFF9CA3AF);
		if (over) {
			Widgets.handCursor();
			this.tip = plan ? "Save it to your plans and show it where it was placed" : "Save it to your replays (watch it where it was recorded)";
			hit(bx, by, bw, h - 10, () -> {
				Media.Item it = Media.get(m.mediaId, m.mediaKind);
				if (it.file == null) {
					return;
				}
				if (plan) {
					net.aeroclient.buildplan.BuildPlan p = net.aeroclient.buildplan.BuildPlan.fromBytes(it.file);
					if (p == null || !net.aeroclient.buildplan.BuildPlansModule.store(p)) {
						Toasts.error("Couldn't open that plan", "It may be from a newer Aero Client.");
						return;
					}
					savedReplays.put(m.mediaId, p.name);
					if (net.aeroclient.buildplan.BuildPlansModule.allowed()) {
						net.aeroclient.buildplan.BuildPlansModule.get().place(p, true);
						Toasts.success("Showing " + p.name, "Build along with the ghost.");
					} else {
						Toasts.success("Plan saved", "Show it in your own world or a friend's hosted world (Mods, Build Plans).");
					}
					return;
				}
				String name = net.aeroclient.replay.Replays.saveReceived(it.file, m.from);
				if (name == null) {
					Toasts.error("Couldn't save it", "That replay didn't open (it may be from a newer Aero Client).");
					return;
				}
				savedReplays.put(m.mediaId, name);
				Toasts.success("Replay saved", "Watch it in Replays (pause menu), where it was recorded.");
			});
		}
	}

	private float mediaHeight(Social.Message m, float maxW) {
		if (m.mediaKind.isEmpty()) {
			return 0;
		}
		if (m.mediaKind.equals("voice")) {
			return 18;
		}
		if (m.mediaKind.equals("replay") || m.mediaKind.equals("plan")) {
			return 26;
		}
		if (m.mediaId.isEmpty()) {
			return 40; // still uploading
		}
		int w = m.mediaW > 0 ? m.mediaW : 160, h = m.mediaH > 0 ? m.mediaH : 100;
		float scale = pictureScale(w, h, maxW);
		return Math.max(12, h * scale);
	}

	private void drawMedia(float mx, float my, Social.Message m, float x, float y, float maxW, float h, float top,
			float bottom) {
		boolean visible = y + h >= top && y <= bottom;
		if (m.mediaKind.equals("replay") || m.mediaKind.equals("plan")) {
			drawReplayCard(mx, my, m, x, y, maxW, h, top, bottom);
			return;
		}
		if (m.mediaKind.equals("voice")) {
			float w = Math.min(maxW, 130);
			RenderUtil.roundedRect(x, y, w, h, 7.0F, 0xFF1F2834);
			if (m.mediaId.isEmpty()) {
				this.fontRendererObj.drawString("Sending voice message...", x + 8, y + 5, 0xFF9CA3AF, false);
				return;
			}
			Media.Item it = Media.get(m.mediaId, "voice");
			float p = Media.voiceProgress(it);
			boolean over = Widgets.inside(mx, my, x, y, w, h) && my >= top && my < bottom;
			RenderUtil.circle(x + 9, y + h / 2.0F, 6.0F, over ? Theme.mix(Theme.accent, 0xFFFFFFFF, 0.15F) : Theme.accent);
			if (p >= 0) {
				RenderUtil.rect(x + 7, y + h / 2.0F - 2.5F, x + 8.5F, y + h / 2.0F + 2.5F, 0xFFFFFFFF);
				RenderUtil.rect(x + 9.5F, y + h / 2.0F - 2.5F, x + 11, y + h / 2.0F + 2.5F, 0xFFFFFFFF);
			} else {
				PixelIcons.PLAY.drawCentered(x + 9.5F, y + h / 2.0F, 1.0F, 0xFFFFFFFF);
			}
			// a little sound wave, filled in as it plays
			float wx = x + 20, ww = w - 50;
			for (int i = 0; i < 18; i++) {
				float bh = 2 + Math.abs((float) Math.sin(i * 1.7 + m.mediaId.hashCode() % 7)) * 7;
				float px = wx + i * ww / 18.0F;
				boolean done = p >= 0 && i / 18.0F <= p;
				RenderUtil.rect(px, y + h / 2.0F - bh / 2, px + 2, y + h / 2.0F + bh / 2, done ? Theme.accentLight : 0xFF4B5563);
			}
			int secs = Math.max(1, m.mediaDur / 1000);
			this.fontRendererObj.drawString(secs / 60 + ":" + (secs % 60 < 10 ? "0" : "") + secs % 60, x + w - 26, y + 5,
					0xFF9CA3AF, false);
			if (it.failed) {
				this.fontRendererObj.drawString("!", x + w - 6, y + 5, Theme.danger, false);
			}
			if (over) {
				Widgets.handCursor();
				this.tip = Media.canRecord() || it.voice != null ? (p >= 0 ? "Stop" : "Play") : "Voice messages play in the browser";
				hit(x, y, w, h, () -> Media.playVoice(it));
			}
			return;
		}
		int iw = m.mediaW > 0 ? m.mediaW : 160, ih = m.mediaH > 0 ? m.mediaH : 100;
		float scale = pictureScale(iw, ih, maxW);
		float w = Math.max(12, iw * scale);
		if (m.mediaId.isEmpty()) {
			RenderUtil.roundedRect(x, y, Math.max(w, 90), h, 6.0F, 0xFF1F2834);
			this.fontRendererObj.drawString(m.failed ? "Didn't send" : "Sending...", x + 8, y + h / 2.0F - 4,
					m.failed ? Theme.danger : 0xFF9CA3AF, false);
			return;
		}
		if (!visible) {
			return;
		}
		Media.Item it = Media.get(m.mediaId, m.mediaKind);
		ResourceLocation frame = it.frame();
		if (frame == null) {
			RenderUtil.roundedRect(x, y, w, h, 6.0F, 0xFF1F2834);
			this.fontRendererObj.drawString(it.failed ? "Picture gone" : "Loading...", x + 6, y + h / 2.0F - 4, 0xFF6B7585, false);
			return;
		}
		this.mc.getTextureManager().bindTexture(frame);
		GlStateManager.enableBlend();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0.0F);
		GlStateManager.scale(w / it.width, h / it.height, 1.0F);
		Gui.drawModalRectWithCustomSizedTexture(0, 0, 0, 0, it.width, it.height, it.width, it.height);
		GlStateManager.popMatrix();
		if (m.mediaKind.equals("gif")) {
			RenderUtil.roundedRect(x + 3, y + 3, 18, 9, 3.0F, 0xAA000000);
			this.fontRendererObj.drawString("GIF", x + 4.5F, y + 4, 0xFFFFFFFF, false);
		}
		if (Widgets.inside(mx, my, x, y, w, h) && my >= top && my < bottom) {
			Widgets.handCursor();
			this.tip = "Click to see it bigger";
			hit(x, y, w, h, () -> this.viewing = it);
		}
	}

	/** The bar at the bottom: your face, the message, and voice / picture / emoji / send. */
	private void drawMessageBar(float mx, float my, float x, float y, float w, String title) {
		boolean recording = Media.recording();
		float fo = hover("messagebar", this.messageField.isFocused());
		if (fo > 0.02F) {
			RenderUtil.glow(x, y, w, 20, 8, 5, Theme.withAlpha(Theme.accent, 0.28F * fo));
		}
		RenderUtil.roundedRect(x, y, w, 20, 8.0F, Theme.mix(0xFF1F2834, Theme.mix(0xFF2B3646, Theme.accent, 0.35F), fo));
		RenderUtil.roundedRect(x + 1, y + 1, w - 2, 18, 7.0F, Theme.mix(0xFF1F2834, 0xFF1A2230, fo));
		head(AeroAccount.getUsername(), x + 5, y + 5, 10);
		float iconsW = 4 * 17;
		float fx = x + 19, fw = w - 19 - iconsW - 6;
		if (recording) {
			long ms = Media.recordingMillis();
			float pulse = 0.5F + 0.5F * (float) Math.sin(System.currentTimeMillis() / 160.0D);
			RenderUtil.circle(fx + 3, y + 10, 3.0F, Widgets.fade(0xFFEF4444, 0.4F + 0.6F * pulse));
			this.fontRendererObj.drawString("Recording " + ms / 60000 + ":" + ((ms / 1000) % 60 < 10 ? "0" : "")
					+ (ms / 1000) % 60 + "  (up to 1:00)", fx + 10, y + 6, 0xFFFCA5A5, false);
		} else {
			GuiTextField f = setWidth(this.messageField, (int) fw);
			f.xPosition = (int) fx;
			f.yPosition = (int) y + 6;
			String text = f.getText();
			if (text.isEmpty()) {
				this.fontRendererObj.drawString(TextUtil.trim(this.fontRendererObj, "Message " + title, (int) fw), fx, y + 6,
						0xFF6B7585, false);
			}
			// drawn here (not by the text box) so emoji show
			int cursor = Math.min(text.length(), f.getCursorPosition());
			int caretX = Emoji.width(this.fontRendererObj, text.substring(0, cursor));
			float shift = Math.max(0, caretX - fw + 4);
			RenderUtil.pushClip(fx, y + 2, fx + fw, y + 18);
			Emoji.draw(this.fontRendererObj, text, fx - shift, y + 6, 0xFFE5E7EB);
			if (f.isFocused() && (System.currentTimeMillis() / 500) % 2 == 0) {
				RenderUtil.rect(fx - shift + caretX, y + 5, fx - shift + caretX + 1, y + 15, 0xFFE5E7EB);
			}
			RenderUtil.popClip();
			if (Widgets.inside(mx, my, fx, y, fw, 20)) {
				Widgets.textCursor();
			}
			hit(fx, y, fw, 20, () -> focusOnly(this.messageField));
		}
		float ix = x + w - iconsW - 3;
		final String chat = this.chatKey;
		if (recording) {
			button(mx, my, ix, y + 2, 16, 16, "", PixelIcons.CLOSE, B_GHOST, "Throw it away", () -> Media.stopRecording(false));
		} else {
			button(mx, my, ix, y + 2, 16, 16, "", PixelIcons.MIC, B_GHOST,
					Media.canRecord() ? "Voice message" : "Voice messages work in the browser",
					Media.canRecord() ? Media::startRecording : null);
		}
		button(mx, my, ix + 17, y + 2, 16, 16, "", PixelIcons.PICTURE, B_GHOST, "Send a picture, GIF or meme",
				recording ? null : () -> Media.pickPicture(chat));
		button(mx, my, ix + 34, y + 2, 16, 16, "", PixelIcons.SMILE, this.emojiOpen ? B_NORMAL : B_GHOST, "Emoji",
				recording ? null : () -> this.emojiOpen = !this.emojiOpen);
		button(mx, my, ix + 51, y + 2, 16, 16, "", PixelIcons.SEND,
				recording || !this.messageField.getText().trim().isEmpty() ? B_ACCENT : B_GHOST,
				recording ? "Send the voice message" : "Send (Enter)",
				recording ? () -> Media.stopRecording(true) : this::sendMessage);
		if (this.emojiOpen) {
			drawEmojiPicker(mx, my, x + w - 190, y - 4);
		}
	}

	private void drawEmojiPicker(float mx, float my, float right, float bottom) {
		float w = 190, cols = 9, cell = (w - 12) / cols;
		String[] list = Emoji.TABS[this.emojiTab];
		int rows = (int) Math.ceil(list.length / cols);
		float gridH = Math.min(5, rows) * cell;
		float h = 18 + gridH + 8;
		float x = Math.max(this.rightX + 4, right), y = bottom - h;
		RenderUtil.roundedRect(x, y, w, h, 8.0F, 0xFF2B3646);
		RenderUtil.roundedRect(x + 1, y + 1, w - 2, h - 2, 7.0F, 0xFF151B24);
		hit(x, y, w, h, () -> { }); // clicks inside don't close it
		// tabs (each shows its first emoji)
		float tw = (w - 8) / Emoji.TABS.length;
		for (int t = 0; t < Emoji.TABS.length; t++) {
			float tx = x + 4 + t * tw;
			boolean sel = t == this.emojiTab, over = Widgets.inside(mx, my, tx, y + 3, tw, 13);
			if (sel || over) {
				RenderUtil.roundedRect(tx, y + 3, tw, 13, 4.0F, sel ? 0xFF3D4A5E : 0x22FFFFFF);
			}
			Emoji.drawEmoji(Emoji.TABS[t][0], tx + tw / 2.0F - 4.5F, y + 5, 9, 1.0F);
			if (over) {
				this.tip = Emoji.TAB_NAMES[t];
				final int tt = t;
				hit(tx, y + 3, tw, 13, () -> {
					this.emojiTab = tt;
					this.pickScroll = 0;
				});
			}
		}
		// the grid (scrolls with the wheel)
		float gy = y + 18;
		int maxScrollRows = Math.max(0, rows - 5);
		int firstRow = Math.min(maxScrollRows, (int) (this.pickScroll / cell));
		RenderUtil.pushClip(x + 2, gy, x + w - 2, gy + gridH + 4);
		for (int i = firstRow * (int) cols; i < list.length && i < (firstRow + 5) * (int) cols; i++) {
			int r = i / (int) cols - firstRow, c = i % (int) cols;
			float ex = x + 6 + c * cell, ey = gy + r * cell;
			boolean over = Widgets.inside(mx, my, ex, ey, cell, cell);
			if (over) {
				RenderUtil.roundedRect(ex, ey, cell, cell, 4.0F, 0x33FFFFFF);
				final String e = list[i];
				hit(ex, ey, cell, cell, () -> {
					this.messageField.writeText(e);
					focusOnly(this.messageField);
				});
			}
			Emoji.drawEmoji(list[i], ex + (cell - 13) / 2.0F, ey + (cell - 13) / 2.0F, 13, 1.0F);
		}
		RenderUtil.popClip();
		this.emojiRows = maxScrollRows;
		this.emojiCell = cell;
		this.emojiBox = new float[] { x, y, w, h };
	}

	private int emojiRows;
	private float emojiCell;
	private float[] emojiBox;


	private void sendMessage() {
		String text = this.messageField.getText().trim();
		if (text.isEmpty() || this.chatKey == null) {
			return;
		}
		Social.send(this.chatKey, text);
		this.messageField.setText("");
		this.stickToBottom = true;
		this.emojiOpen = false;
	}

	private void friendMenu(String name) {
		boolean inMine = Party.isMember(name);
		confirm(name, new String[] { inMine ? "In your party" : "Invite to party", "Remove friend", "Block", "Report", "Cancel" },
				new Runnable[] { inMine ? null : () -> Party.invite(name, (ok, msg, j) -> say(ok ? "Invited " + name
						+ " to your party." : msg)),
				() -> confirm("Remove " + name + " from your friends?", new String[] { "Remove", "Cancel" },
						new Runnable[] { () -> Social.removeFriend(name, (ok, m, j) -> goFriends(TAB_ONLINE)), null }),
				() -> confirm("Block " + name + "? They can't message, call or find you (they aren't told).",
						new String[] { "Block", "Cancel" },
						new Runnable[] { () -> Social.block(name, (ok, m, j) -> goFriends(TAB_ONLINE)), null }),
				() -> confirm("Report " + name + "? Their last messages to you are saved for the people who run "
						+ "the server.", new String[] { "Mean or bullying", "Spam", "Something else", "Cancel" },
						new Runnable[] { () -> report(name, "Mean or bullying"), () -> report(name, "Spam"),
								() -> report(name, "Something else"), null }),
				null });
	}

	private void report(String name, String reason) {
		Social.report(name, reason, (ok, msg, j) -> {
			if (ok) {
				net.aeroclient.toast.Toasts.success("Report sent", "Thanks. You can also block " + name + ".");
			} else {
				SocialModule.notifyError(msg);
			}
		});
	}

	private void addToGroupMenu(Social.Group g) {
		List<String> can = new ArrayList<>();
		for (Social.Friend f : Social.friends) {
			if (!g.members.contains(f.name)) {
				can.add(f.name);
			}
		}
		if (can.isEmpty()) {
			confirm("All your friends are already in this group.", new String[] { "OK" }, new Runnable[] { null });
			return;
		}
		int n = Math.min(6, can.size());
		String[] labels = new String[n + 1];
		Runnable[] actions = new Runnable[n + 1];
		for (int i = 0; i < n; i++) {
			String name = can.get(i);
			labels[i] = name;
			actions[i] = () -> Social.addToGroup(g.id, name, (ok, msg, j) -> {
				if (!ok) {
					SocialModule.notifyError(msg);
				}
			});
		}
		labels[n] = "Cancel";
		confirm("Add who to " + groupTitle(g) + "?", labels, actions);
	}

	// ---------------- friends ----------------

	private void drawFriends(float mx, float my) {
		float x = this.rightX + 12, w = this.rightW - 48; // w + 24 leaves 12 px on the right too
		// tabs: Online, All, Pending, Blocked, then the green "Add Friend"
		String[] names = { "Online", "All", "Pending", "Blocked" };
		float limit = this.winX + this.winW - 26; // the close button's spot
		float tabsW = 0;
		for (int t = 0; t < names.length; t++) {
			if (t == TAB_BLOCKED && Social.blocked.isEmpty() && friendsTab != TAB_BLOCKED) {
				continue;
			}
			tabsW += this.fontRendererObj.getStringWidth(names[t]) + 12 + (t == TAB_PENDING && !Social.incoming.isEmpty() ? 10 : 3);
		}
		// narrow windows: no "Friends" title, so the tabs and Add Friend still fit before the close button
		boolean titled = x + 58 + tabsW + 20 <= limit;
		if (titled) {
			PixelIcons.USERS.draw(x, this.winY + 11, 1.0F, 0xFFD1D5DB);
			this.fontRendererObj.drawString("Friends", x + 11, this.winY + 11, 0xFFFFFFFF, false);
		}
		float tx = titled ? x + 58 : x - 4;
		List<float[]> tabs = new ArrayList<>();
		float selX = -1, selW = 0;
		for (int t = 0; t < names.length; t++) {
			if (t == TAB_BLOCKED && Social.blocked.isEmpty() && friendsTab != TAB_BLOCKED) {
				continue;
			}
			float tw = this.fontRendererObj.getStringWidth(names[t]) + 12;
			tabs.add(new float[] { tx, tw, t });
			if (friendsTab == t) {
				selX = tx;
				selW = tw;
			}
			tx += tw + (t == TAB_PENDING && !Social.incoming.isEmpty() ? 10 : 3);
		}
		// the highlight slides to the open tab
		if (selX >= 0) {
			if (this.tabPillX < 0) {
				this.tabPillX = selX;
				this.tabPillW = selW;
			}
			this.tabPillX += (selX - this.tabPillX) * 0.3F;
			this.tabPillW += (selW - this.tabPillW) * 0.3F;
			RenderUtil.roundedRect(this.tabPillX, this.winY + 7, this.tabPillW, 15, 5.0F, 0xFF29323F);
			RenderUtil.roundedRect(this.tabPillX + 4, this.winY + 20, this.tabPillW - 8, 1.5F, 0.75F, Theme.accent);
		}
		for (float[] tb : tabs) {
			final int tt = (int) tb[2];
			boolean on = friendsTab == tt;
			boolean over = Widgets.inside(mx, my, tb[0], this.winY + 7, tb[1], 15);
			float hv = hover("tab:" + tt, over && !on);
			if (hv > 0.01F) {
				RenderUtil.roundedRect(tb[0], this.winY + 7, tb[1], 15, 5.0F, Theme.withAlpha(0xFFFFFFFF, 0.06F * hv));
			}
			this.fontRendererObj.drawString(names[tt], tb[0] + 6, this.winY + 11, on ? 0xFFFFFFFF : over ? 0xFFE5E7EB : 0xFF9AA4B2,
					false);
			if (over && !on) {
				Widgets.handCursor();
			}
			hit(tb[0], this.winY + 7, tb[1], 15, () -> {
				friendsTab = tt;
				this.pageScroll = 0;
			});
			if (tt == TAB_PENDING && !Social.incoming.isEmpty()) {
				badge("pending", tb[0] + tb[1] + 3, this.winY + 7, Social.incoming.size());
			}
		}
		float addW = this.fontRendererObj.getStringWidth("Add Friend") + 30;
		if (tx + addW < limit) {
			button(mx, my, tx + 2, this.winY + 7, addW, 15, "Add Friend", PixelIcons.ADD_FRIEND, friendsTab == TAB_ADD ? B_GHOST
					: B_GREEN, null, () -> goFriends(TAB_ADD));
		} else if (tx + 20 < limit) { // just the icon when the words don't fit (it used to disappear)
			button(mx, my, tx + 2, this.winY + 7, 18, 15, "", PixelIcons.ADD_FRIEND, friendsTab == TAB_ADD ? B_GHOST : B_GREEN,
					"Add Friend", () -> goFriends(TAB_ADD));
		}
		RenderUtil.rect(this.rightX + 6, this.winY + HEAD, this.winX + this.winW - 6, this.winY + HEAD + 1, 0x12FFFFFF);

		float top = this.winY + HEAD + 4, bottom = this.winY + this.winH - 6;
		if (friendsTab != TAB_PENDING && friendsTab != TAB_ADD && !Social.incoming.isEmpty()) {
			top = requestBar(mx, my, x, top + 2, w + 24) + 2;
		}
		RenderUtil.pushClip(this.rightX + 2, top, this.winX + this.winW - 2, bottom);
		float y = top + 2 - this.pageScroll;
		switch (friendsTab) {
		case TAB_ADD:
			y = drawAddFriend(mx, my, x, y, w + 24);
			break;
		case TAB_PENDING: {
			int n = Social.incoming.size() + Social.outgoing.size();
			y = heading("PENDING - " + n, x, y, w + 24);
			if (n == 0) {
				this.fontRendererObj.drawString("No friend requests right now.", x, y + 2, 0xFF6B7585, false);
				y += 14;
			}
			for (String name : new ArrayList<>(Social.incoming)) {
				y = personRow(mx, my, x, y, w + 24, name, "Wants to be friends", top, bottom);
				float by = y - 22;
				button(mx, my, x + w + 24 - 38, by + 3, 17, 16, "", PixelIcons.CHECK, B_GREEN, "Accept",
						() -> Social.accept(name, (ok, msg, j) -> say(ok ? "You and " + name + " are friends now." : msg)));
				button(mx, my, x + w + 24 - 19, by + 3, 17, 16, "", PixelIcons.CLOSE, B_NORMAL, "Decline",
						() -> Social.decline(name, null));
			}
			for (String name : new ArrayList<>(Social.outgoing)) {
				y = personRow(mx, my, x, y, w + 24, name, "Friend request sent", top, bottom);
				button(mx, my, x + w + 24 - 19, y - 19, 17, 16, "", PixelIcons.CLOSE, B_NORMAL, "Cancel the request",
						() -> Social.cancelRequest(name, null));
			}
			break;
		}
		case TAB_BLOCKED:
			y = heading("BLOCKED - " + Social.blocked.size(), x, y, w + 24);
			for (String name : new ArrayList<>(Social.blocked)) {
				y = personRow(mx, my, x, y, w + 24, name, "Blocked", top, bottom);
				button(mx, my, x + w + 24 - 56, y - 19, 54, 16, "Unblock", null, B_NORMAL, null,
						() -> Social.unblock(name, null));
			}
			break;
		default: {
			boolean online = friendsTab == TAB_ONLINE;
			List<Social.Friend> list = new ArrayList<>();
			for (Social.Friend f : Social.friends) {
				if (!online || f.online) {
					list.add(f);
				}
			}
			y = heading((online ? "ONLINE - " : "ALL FRIENDS - ") + list.size(), x, y, w + 24);
			if (list.isEmpty() && Social.friends.isEmpty() && Social.loadedOnce()) {
				// no friends yet: a big add-friend picture and a button
				float cx = this.rightX + this.rightW / 2.0F, cy = y + 46;
				float pulse = 0.5F + 0.5F * (float) Math.sin(System.currentTimeMillis() / 650.0D);
				RenderUtil.glow(cx - 20, cy - 20, 40, 40, 20, 5 + 5 * pulse, Theme.withAlpha(Theme.accent, 0.28F));
				RenderUtil.circle(cx, cy, 20, 0xFF1A2230);
				RenderUtil.roundedOutline(cx - 20, cy - 20, 40, 40, 20, 1.0F, Theme.withAlpha(Theme.accent, 0.55F));
				PixelIcons.ADD_FRIEND.drawCentered(cx + 1, cy, 2.0F, Theme.accentLight);
				Widgets.textCentered(this.fontRendererObj, "No friends yet", cx, cy + 28, 0xFFF1F5F9, 1.0F);
				Widgets.textCentered(this.fontRendererObj, "Add someone with their name or friend code.", cx, cy + 39, 0xFF6B7585,
						1.0F);
				float bw = this.fontRendererObj.getStringWidth("Add Friend") + 34;
				button(mx, my, cx - bw / 2.0F, cy + 53, bw, 17, "Add Friend", PixelIcons.ADD_FRIEND, B_GREEN, null,
						() -> goFriends(TAB_ADD));
				y = cy + 78;
			} else if (list.isEmpty()) {
				// (not "Loading..." forever when the friends list couldn't be loaded: say why, like the chats list does)
				String empty = !Social.friends.isEmpty() ? "Nobody's online right now."
						: !Social.loadedOnce() && !Social.lastError().isEmpty() ? Social.lastError() : "Loading...";
				List<String> lines = this.fontRendererObj.listFormattedStringToWidth(empty, (int) w);
				for (String line : lines) {
					this.fontRendererObj.drawString(line, x, y + 2, 0xFF6B7585, false);
					y += 10;
				}
				y += 4;
			}
			for (Social.Friend f : list) {
				String sub = !f.status.isEmpty() && f.online ? f.status : lastSeen(f);
				if (Calls.state() != Calls.State.IDLE && Calls.peer().equalsIgnoreCase(f.name)) {
					sub = "In a call with you";
				}
				y = personRow(mx, my, x, y, w + 24, f.name, sub, top, bottom);
				float by = y - 19, rx = x + w + 24;
				final Social.Friend ff = f;
				button(mx, my, rx - 19, by, 17, 16, "...", null, B_NORMAL, "More", () -> friendMenu(ff.name));
				boolean canCall = Calls.supported() && f.online && Calls.state() == Calls.State.IDLE;
				button(mx, my, rx - 38, by, 17, 16, "", PixelIcons.PHONE, B_NORMAL,
						!Calls.supported() ? "Calls work in the browser version" : f.online ? "Voice call" : f.name + " is offline",
						canCall ? () -> Calls.askToCall(ff.name, false) : null);
				button(mx, my, rx - 57, by, 17, 16, "", PixelIcons.CHAT, B_NORMAL, "Message",
						() -> openChat(Social.dmKey(ff.name)));
			}
			break;
		}
		}
		RenderUtil.popClip();
		this.pageMax = Math.max(0, (y + this.pageScroll) - bottom + 6);
	}

	/**
	 * The friend request bar: the newest request (face, name, Accept, Decline) and how many more are waiting,
	 * shown above the Online and All lists so nobody has to go looking in Pending. Returns where it ends.
	 */
	private float requestBar(float mx, float my, float x, float y, float w) {
		final String name = Social.incoming.get(Social.incoming.size() - 1);
		int more = Social.incoming.size() - 1;
		float h = 28;
		long t = net.lax1dude.eaglercraft.EagRuntime.steadyTimeMillis();
		float glow = 0.5F + 0.5F * (float) Math.sin(t / 420.0);
		RenderUtil.roundedRect(x - 4, y, w + 8, h, 8.0F, Theme.withAlpha(Theme.accent, 0.10F + 0.05F * glow));
		RenderUtil.roundedOutline(x - 4, y, w + 8, h, 8.0F, 1.0F, Theme.withAlpha(Theme.accent, 0.35F + 0.25F * glow));
		RenderUtil.roundedRect(x - 4, y + 5, 2.5F, h - 10, 1.25F, Theme.accent);
		head(name, x + 2, y + 6, 16);
		String line = name + " wants to be friends";
		String sub = more > 0 ? "and " + more + " more friend request" + (more == 1 ? "" : "s") : "Friend request";
		float textW = w - 2 - 22 - (more > 0 ? 116 : 80);
		this.fontRendererObj.drawString(net.aeroclient.util.TextUtil.trim(this.fontRendererObj, line, (int) textW), x + 24, y + 5, 0xFFFFFFFF, false);
		this.fontRendererObj.drawString(net.aeroclient.util.TextUtil.trim(this.fontRendererObj, sub, (int) textW), x + 24, y + 16,
				Theme.accentLight, false);
		float bx = x + w + 4 - 4;
		bx -= 17;
		button(mx, my, bx, y + 6, 17, 16, "", PixelIcons.CLOSE, B_NORMAL, "Decline", () -> Social.decline(name, null));
		bx -= 48;
		button(mx, my, bx, y + 6, 46, 16, "Accept", PixelIcons.CHECK, B_GREEN, null,
				() -> Social.accept(name, (ok, msg, j) -> say(ok ? "You and " + name + " are friends now." : msg)));
		if (more > 0) {
			bx -= 36;
			button(mx, my, bx, y + 6, 34, 16, "All", null, B_NORMAL, "See every friend request", () -> goFriends(TAB_PENDING));
		}
		return y + h + 4;
	}

	/** One person in the Friends lists: face, name and a line under it. Returns the next row's y. */
	private float personRow(float mx, float my, float x, float y, float w, String name, String sub, float top, float bottom) {
		float hv = hover("person:" + name, Widgets.inside(mx, my, x - 4, y, w + 8, 22) && my >= top && my < bottom);
		if (hv > 0.01F) {
			RenderUtil.roundedRect(x - 4, y, w + 8, 22, 6.0F, Theme.withAlpha(0xFFFFFFFF, 0.07F * hv));
		}
		head(name, x, y + 3, 16);
		Social.Friend f = Social.friend(name);
		if (f != null) {
			onlineDot(x + 15, y + 18, 2.0F, f.online, 0xFF151B24, name);
		}
		this.fontRendererObj.drawString(name, x + 22, y + 3, 0xFFFFFFFF, false);
		Emoji.draw(this.fontRendererObj, Emoji.trim(this.fontRendererObj, sub, (int) w - 90), x + 22, y + 12,
				sub.equals("Online") ? Theme.success : 0xFF6B7585);
		RenderUtil.rect(x, y + 22, x + w, y + 23, 0x0AFFFFFF);
		return y + 24;
	}

	private float drawAddFriend(float mx, float my, float x, float y, float w) {
		PixelIcons.ADD_FRIEND.draw(x, y + 1, 1.0F, Theme.accentLight);
		this.fontRendererObj.drawString("ADD FRIEND", x + 16, y + 2, 0xFFFFFFFF, false);
		this.fontRendererObj.drawString(TextUtil.trim(this.fontRendererObj,
				"Type their name, or their friend code (like Sam_12345).", (int) w), x, y + 14, 0xFF8B949E, false);
		y += 28;
		float sendW = this.fontRendererObj.getStringWidth("Send Friend Request") + 14;
		textBox(mx, my, this.addField, x, y, w - sendW - 4, "Their name or friend code");
		button(mx, my, x + w - sendW, y, sendW, 16, "Send Friend Request", null, this.addField.getText().trim().isEmpty() ? B_NORMAL
				: B_ACCENT, null, this::addFriend);
		y += 20;
		if (!Social.myCode.isEmpty()) { // your own friend code, to give to friends: click to copy
			String label = "Your friend code: " + Social.myCode;
			float cw = this.fontRendererObj.getStringWidth(label) + 46;
			boolean co = Widgets.inside(mx, my, x, y, cw, 14);
			RenderUtil.roundedRect(x, y, cw, 14, 7.0F, co ? 0xFF1E293B : 0xFF121A24);
			RenderUtil.roundedOutline(x, y, cw, 14, 7.0F, 1.0F, Theme.withAlpha(Theme.accent, 0.6F));
			PixelIcons.ADD_FRIEND.draw(x + 5, y + 2, 0.85F, Theme.accentLight);
			this.fontRendererObj.drawString(label, x + 17, y + 3, 0xFFE2E8F0, false);
			this.fontRendererObj.drawString("Copy", x + cw - 6 - this.fontRendererObj.getStringWidth("Copy"), y + 3,
					co ? 0xFFFFFFFF : 0xFF8B949E, false);
			if (co) {
				Widgets.handCursor();
			}
			hit(x, y, cw, 14, () -> {
				GuiScreen.setClipboardString(Social.myCode);
				say("Copied your friend code.");
			});
			y += 18;
		}
		if (!this.addResult.isEmpty()) {
			this.fontRendererObj.drawString(TextUtil.trim(this.fontRendererObj, this.addResult, (int) w), x, y,
					this.addOk ? Theme.success : Theme.danger, false);
			y += 12;
		}
		y = heading("YOUR STATUS", x, y + 8, w);
		textBox(mx, my, this.statusField, x, y, w - 64, "What are you up to?");
		button(mx, my, x + w - 60, y, 60, 16, "Save", null, B_NORMAL, "Your friends see this under your name",
				() -> Social.setStatus(this.statusField.getText().trim(), (ok, msg, j) -> say(ok ? "Status saved." : msg)));
		y += 24;
		y = heading("GOOD TO KNOW", x, y + 4, w);
		String[] notes = { "Only friends can message you, call you or add you to group chats.",
				"Calls go through a relay, so nobody sees your IP address.",
				"Block or report anyone from the ... button.",
				"Press " + SocialModule.keyName() + " while playing to open this." };
		for (String n : notes) {
			for (String line : this.fontRendererObj.listFormattedStringToWidth(n, (int) w - 8)) {
				this.fontRendererObj.drawString(line, x + 4, y, 0xFF8B949E, false);
				y += 10;
			}
			y += 2;
		}
		return y;
	}

	private void addFriend() {
		String name = this.addField.getText().trim();
		if (name.isEmpty()) {
			this.addOk = false;
			this.addResult = "Type their name or friend code first.";
			return;
		}
		this.addOk = true;
		this.addResult = "Sending...";
		Social.addFriend(name, (ok, msg, json) -> {
			this.addOk = ok;
			if (ok) {
				this.addField.setText("");
				this.addResult = json.optBoolean("friends") ? "You and " + json.optString("name") + " are friends now!"
						: "Friend request sent to " + json.optString("name") + ".";
			} else {
				this.addResult = msg;
			}
		});
	}

	// ---------------- rename a group ----------------

	private Social.Group renaming = null;

	private void renameMenu(Social.Group g) {
		this.groupField.setText(g.name.equals("Group chat") ? "" : g.name);
		this.renaming = g;
		this.page = PAGE_RENAME;
		focusOnly(this.groupField);
	}

	private void drawRename(float mx, float my) {
		Social.Group g = this.renaming;
		if (g == null) {
			goFriends(TAB_ONLINE);
			return;
		}
		float x = this.rightX + 12, w = this.rightW - 24;
		this.fontRendererObj.drawString("Rename group", x, this.winY + 11, 0xFFFFFFFF, false);
		float y = heading("NAME", x, this.winY + HEAD + 8, w);
		textBox(mx, my, this.groupField, x, y, w, groupTitle(g));
		y += 22;
		button(mx, my, x, y, 80, 16, "Save", PixelIcons.CHECK, B_ACCENT, null, () -> {
			String name = this.groupField.getText().trim();
			Social.renameGroup(g.id, name.isEmpty() ? "Group chat" : name, (ok, msg, j) -> {
				if (!ok) {
					say(msg);
				}
			});
			this.renaming = null;
			openChat("g:" + g.id);
		});
		button(mx, my, x + 86, y, 80, 16, "Cancel", null, B_GHOST, null, () -> {
			this.renaming = null;
			openChat("g:" + g.id);
		});
	}

	// ---------------- "Create group chat" ----------------

	private void drawCreateGroup(int mouseX, int mouseY) {
		this.building.clear(); // only this window takes clicks now
		float mx = mouseX, my = mouseY;
		RenderUtil.rect(0, 0, this.width, this.height, 0x88000000);
		float w = Math.min(240, this.width - 20), h = Math.min(this.winH - 10, 260);
		float x = (this.width - w) / 2.0F, y = (this.height - h) / 2.0F;
		Widgets.panel(x, y, w, h, 10.0F, 0xFF3D4A5E, 0xFF1A222D, 0xFF141A22, 14.0F, 0, 1.0F);
		hit(x, y, w, h, () -> { });
		this.fontRendererObj.drawString("Create group chat", x + 10, y + 10, 0xFFFFFFFF, false);
		button(mx, my, x + w - 20, y + 6, 14, 14, "", PixelIcons.CLOSE, B_GHOST, "Close", () -> this.creating = false);
		textBox(mx, my, this.pickSearch, x + 10, y + 24, w - 20, "Search " + Social.friends.size() + " friends...");
		String q = this.pickSearch.getText().trim().toLowerCase();
		List<Social.Friend> list = new ArrayList<>();
		for (Social.Friend f : Social.friends) {
			if (q.isEmpty() || f.name.toLowerCase().contains(q)) {
				list.add(f);
			}
		}
		int max = Math.max(1, Social.maxGroup - 1);
		float top = y + 46, bottom = y + h - 28, rowH = 22;
		float ry = top - this.pickScroll;
		RenderUtil.pushClip(x + 2, top, x + w - 2, bottom);
		if (list.isEmpty()) {
			this.fontRendererObj.drawString(Social.friends.isEmpty() ? "Add some friends first." : "Nobody with that name.",
					x + 12, top + 6, 0xFF6B7585, false);
		}
		for (Social.Friend f : list) {
			if (ry + rowH >= top && ry <= bottom) {
				boolean on = this.picked.contains(f.name);
				boolean over = Widgets.inside(mx, my, x + 6, ry, w - 12, rowH - 2) && my >= top && my < bottom;
				if (over) {
					RenderUtil.roundedRect(x + 6, ry, w - 12, rowH - 2, 5.0F, 0x14FFFFFF);
				}
				// the tick box
				RenderUtil.roundedRect(x + 11, ry + 5, 10, 10, 2.5F, on ? 0xFF16A34A : 0xFF3D4A5E);
				if (!on) {
					RenderUtil.roundedRect(x + 12, ry + 6, 8, 8, 2.0F, 0xFF141A22);
				} else {
					PixelIcons.CHECK.drawCentered(x + 16, ry + 10, 1.0F, 0xFFFFFFFF);
				}
				head(f.name, x + 26, ry + 3, 14);
				this.fontRendererObj.drawString(f.name, x + 45, ry + 2, 0xFFFFFFFF, false);
				String sub = lastSeen(f);
				this.fontRendererObj.drawString(TextUtil.trim(this.fontRendererObj, sub, (int) w - 60), x + 45, ry + 11,
						f.online ? Theme.success : 0xFFF87171, false);
				if (over) {
					Widgets.handCursor();
					hit(x + 6, ry, w - 12, rowH - 2, () -> {
						if (this.picked.contains(f.name)) {
							this.picked.remove(f.name);
						} else if (this.picked.size() < max) {
							this.picked.add(f.name);
						} else {
							say("Groups can have " + Social.maxGroup + " people.");
						}
					});
				}
			}
			ry += rowH;
		}
		RenderUtil.popClip();
		this.pickMax = Math.max(0, (ry + this.pickScroll) - bottom);
		RenderUtil.rect(x + 8, bottom + 2, x + w - 8, bottom + 3, 0x12FFFFFF);
		this.fontRendererObj.drawString(this.picked.size() + " selected (" + (this.picked.size() + 1) + "/" + Social.maxGroup
				+ ")", x + 10, bottom + 10, 0xFF9CA3AF, false);
		boolean one = this.picked.size() == 1;
		String label = one ? "Open chat" : "Create";
		float bw = this.fontRendererObj.getStringWidth(label) + 26;
		button(mx, my, x + w - bw - 8, bottom + 6, bw, 16, label, one ? PixelIcons.CHAT : PixelIcons.PLUS, B_GREEN, null,
				this.picked.isEmpty() ? null : () -> {
					if (one) { // one friend: just their chat
						this.creating = false;
						openChat(Social.dmKey(this.picked.get(0)));
						return;
					}
					List<String> names = new ArrayList<>(this.picked);
					this.creating = false;
					// no name yet: it shows the members' names until someone renames it
					Social.createGroup("Group chat", names, (ok, msg, j) -> {
						if (ok) {
							this.openWhenLoaded = "g:" + j.optInt("id"); // the list refresh may still be on its way
						} else {
							say(msg);
						}
					});
				});
	}

	// ---------------- a picture, big ----------------

	private void drawViewer(int mouseX, int mouseY) {
		this.building.clear();
		RenderUtil.rect(0, 0, this.width, this.height, 0xCC000000);
		Media.Item it = this.viewing;
		ResourceLocation frame = it.frame();
		hit(0, 0, this.width, this.height, () -> this.viewing = null);
		if (frame == null) {
			return;
		}
		float scale = Math.min((this.width - 40.0F) / it.width, (this.height - 40.0F) / it.height);
		scale = Math.min(scale, 3.0F);
		float w = it.width * scale, h = it.height * scale;
		float x = (this.width - w) / 2.0F, y = (this.height - h) / 2.0F;
		this.mc.getTextureManager().bindTexture(frame);
		GlStateManager.enableBlend();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0.0F);
		GlStateManager.scale(scale, scale, 1.0F);
		Gui.drawModalRectWithCustomSizedTexture(0, 0, 0, 0, it.width, it.height, it.width, it.height);
		GlStateManager.popMatrix();
		Widgets.textCentered(this.fontRendererObj, "Click anywhere to close", this.width / 2.0F, this.height - 14,
				0xFF9CA3AF, 1.0F);
	}

	// ---------------- the call strip ----------------

	private void drawCallStrip(float mx, float my) {
		Calls.State s = Calls.state();
		if (s == Calls.State.IDLE) {
			return;
		}
		float x = this.rightX + 8, y = this.winY + HEAD + 3, w = this.rightW - 16;
		RenderUtil.roundedRect(x, y, w, 22, 7.0F, 0xF0101722);
		RenderUtil.roundedRect(x, y, 3, 22, 1.5F, s == Calls.State.IN_CALL ? Theme.success : Theme.accent);
		String text;
		switch (s) {
		case RINGING_IN:
			text = Calls.peer() + (Calls.kind().equals("screen") ? " wants to share their screen" : " is calling");
			break;
		case RINGING_OUT:
			text = "Calling " + Calls.peer() + "...";
			break;
		case CONNECTING:
			text = "Connecting...";
			break;
		default:
			long t = Calls.seconds();
			text = Calls.peer() + "  " + (t / 60) + ":" + (t % 60 < 10 ? "0" : "") + (t % 60);
			break;
		}
		// in a call: two little meters (your mic, your friend) and what's wrong if you can't hear each other
		if (s == Calls.State.IN_CALL) {
			String why = Calls.noMic() ? "Your microphone is off or blocked (the browser or your school can block it)."
					: Calls.soundBlocked() ? "Click anywhere in the game to turn on the sound." : "";
			float my2 = y + 24;
			RenderUtil.roundedRect(x, my2, w, why.isEmpty() ? 12 : 22, 6.0F, 0xE00C121B);
			meter(x + 6, my2 + 4, "You", Calls.noMic() ? 0 : Calls.micLevel(), Calls.muted());
			meter(x + 6 + (w - 12) / 2.0F, my2 + 4, Calls.peer(), Calls.theirLevel(), false);
			if (!why.isEmpty()) {
				this.fontRendererObj.drawString(TextUtil.trim(this.fontRendererObj, why, (int) w - 12), x + 6, my2 + 13,
						Calls.noMic() ? 0xFFF87171 : 0xFFFBBF24, false);
			}
		}
		float rx = x + w - 4;
		List<Object[]> buttons = new ArrayList<>();
		if (s == Calls.State.RINGING_IN) {
			buttons.add(new Object[] { "Answer", PixelIcons.PHONE, B_ACCENT, (Runnable) Calls::askToAnswer });
			buttons.add(new Object[] { "Decline", null, B_DANGER, (Runnable) Calls::decline });
		} else {
			if (s == Calls.State.IN_CALL || s == Calls.State.CONNECTING) {
				buttons.add(new Object[] { Calls.muted() ? "Unmute" : "Mute", PixelIcons.MIC,
						Calls.muted() ? B_DANGER : B_NORMAL, (Runnable) Calls::toggleMute });
				if (Calls.canShareScreen()) {
					buttons.add(new Object[] { Calls.sharing() ? "Stop sharing" : "Share screen", PixelIcons.SCREEN,
							Calls.sharing() ? B_ACCENT : B_NORMAL, (Runnable) Calls::askToShare });
				}
				if (Calls.watching()) {
					buttons.add(new Object[] { "Their screen", PixelIcons.RENDER, B_NORMAL, (Runnable) Calls::showScreen });
				}
			}
			buttons.add(new Object[] { "Hang up", PixelIcons.PHONE, B_DANGER, (Runnable) Calls::hangUp });
		}
		for (int i = buttons.size() - 1; i >= 0; i--) {
			Object[] b = buttons.get(i);
			String label = (String) b[0];
			boolean compact = this.narrow || buttons.size() > 3;
			float bw = compact ? 18 : this.fontRendererObj.getStringWidth(label) + 22;
			rx -= bw;
			button(mx, my, rx, y + 3, bw, 16, compact ? "" : label, (PixelIcons.Icon) b[1], (Integer) b[2], label,
					(Runnable) b[3]);
			rx -= 3;
		}
		this.fontRendererObj.drawString(TextUtil.trim(this.fontRendererObj, text, (int) (rx - x - 10)), x + 9, y + 7,
				0xFFFFFFFF, false);
	}

	/** A sound meter: a name and a bar that moves when they talk (red when muted). */
	private void meter(float x, float y, String who, float level, boolean muted) {
		String n = TextUtil.trim(this.fontRendererObj, who, 60);
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0);
		GlStateManager.scale(0.75F, 0.75F, 1);
		this.fontRendererObj.drawString(n, 0, 0, 0xFFB6C2D1, false);
		GlStateManager.popMatrix();
		float bx = x + this.fontRendererObj.getStringWidth(n) * 0.75F + 4, bw = 50;
		RenderUtil.roundedRect(bx, y + 1, bw, 4, 2.0F, 0x33FFFFFF);
		float v = Math.max(0, Math.min(1, level));
		if (muted) {
			RenderUtil.roundedRect(bx, y + 1, bw, 4, 2.0F, 0x88F87171);
		} else if (v > 0.02F) {
			RenderUtil.roundedRect(bx, y + 1, Math.max(4, bw * v), 4, 2.0F, v > 0.08F ? Theme.success : 0xFF4B7A5C);
		}
	}

	// ---------------- a question over everything ----------------

	private void drawConfirm(int mouseX, int mouseY) {
		RenderUtil.rect(0, 0, this.width, this.height, 0x99000000);
		float w = Math.min(260, this.width - 20);
		List<String> lines = this.fontRendererObj.listFormattedStringToWidth(this.confirmText, (int) w - 20);
		int n = this.confirmLabels.length;
		boolean stacked = n > 2;
		float h = 18 + lines.size() * 10 + (stacked ? n * 19 : 22) + 8;
		float x = (this.width - w) / 2.0F, y = (this.height - h) / 2.0F;
		Widgets.panel(x, y, w, h, 10.0F, 0xFF3D4A5E, 0xFF1A222D, 0xFF141A22, 12.0F, 0, 1.0F);
		for (int i = 0; i < lines.size(); i++) {
			Widgets.textCentered(this.fontRendererObj, lines.get(i), x + w / 2.0F, y + 10 + i * 10, 0xFFFFFFFF, 1.0F);
		}
		float by = y + 16 + lines.size() * 10;
		// only the answers take clicks now
		this.building.clear();
		for (int i = 0; i < n; i++) {
			String label = this.confirmLabels[i];
			Runnable action = this.confirmActions[i];
			boolean danger = label.equals("Block") || label.equals("Remove") || label.equals("Leave")
					|| label.equals("Remove friend");
			float bx, bw, yy;
			if (stacked) {
				bx = x + 14;
				bw = w - 28;
				yy = by + i * 19;
			} else {
				bw = (w - 34) / n;
				bx = x + 14 + i * (bw + 6);
				yy = by;
			}
			boolean last = action == null;
			button(mouseX, mouseY, bx, yy, bw, 16, label, null, danger ? B_DANGER : last ? B_GHOST : B_NORMAL, null, () -> {
				this.confirmText = null;
				if (action != null) {
					action.run();
				}
			});
		}
	}

	// ---------------- input ----------------

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		if (mouseButton != 0) {
			return;
		}
		if (this.openScale != 1.0F) { // still popping in: the same place as drawn
			mouseX = Math.round((mouseX - this.openCx) / this.openScale + this.openCx);
			mouseY = Math.round((mouseY - this.openCy) / this.openScale + this.openCy);
		}
		boolean overlay = this.confirmText != null || this.creating || this.viewing != null;
		boolean onField = false;
		for (GuiTextField f : this.fields) {
			if (f == this.messageField) {
				continue; // drawn by this screen (for emoji); the click just focuses it
			}
			if (Widgets.inside(mouseX, mouseY, f.xPosition - 6, f.yPosition - 4, f.getWidth() + 12, 16)
					&& (!overlay || this.creating && f == this.pickSearch)) {
				f.mouseClicked(mouseX, mouseY, mouseButton);
				onField = true;
			}
		}
		boolean insidePicker = this.emojiOpen && this.emojiBox != null
				&& Widgets.inside(mouseX, mouseY, this.emojiBox[0], this.emojiBox[1], this.emojiBox[2], this.emojiBox[3]);
		for (int i = this.hits.size() - 1; i >= 0; i--) {
			Hit h = this.hits.get(i);
			if (Widgets.inside(mouseX, mouseY, h.x, h.y, h.w, h.h)) {
				Widgets.click(1.0F);
				h.action.run();
				return;
			}
		}
		if (this.emojiOpen && !insidePicker) {
			this.emojiOpen = false;
		}
		if (!onField && !overlay) {
			focusOnly(null);
		}
		if (this.confirmText != null) {
			this.confirmText = null; // clicking outside the question closes it
		} else if (this.creating) {
			this.creating = false;
		}
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel == 0 || this.confirmText != null || this.viewing != null) {
			return;
		}
		int mx = Mouse.getEventX() * this.width / this.mc.displayWidth;
		int my = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;
		float step = wheel > 0 ? -24 : 24;
		if (this.creating) {
			this.pickScroll = Math.max(0, Math.min(this.pickMax, this.pickScroll + step));
			return;
		}
		if (this.emojiOpen && this.emojiBox != null
				&& Widgets.inside(mx, my, this.emojiBox[0], this.emojiBox[1], this.emojiBox[2], this.emojiBox[3])) {
			this.pickScroll = Math.max(0, Math.min(this.emojiRows * this.emojiCell, this.pickScroll + (wheel > 0 ? -this.emojiCell
					: this.emojiCell)));
			return;
		}
		if (mx < this.rightX) {
			this.listScroll = Math.max(0, Math.min(this.listMax, this.listScroll + step));
		} else if (this.page == PAGE_CHAT) {
			this.msgScroll = Math.max(0, Math.min(this.msgMax, this.msgScroll - step));
			this.stickToBottom = this.msgScroll <= 0;
		} else {
			this.pageScroll = Math.max(0, Math.min(this.pageMax, this.pageScroll + step));
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) { // Escape steps back one thing at a time
			if (this.viewing != null) {
				this.viewing = null;
			} else if (this.confirmText != null) {
				this.confirmText = null;
			} else if (this.creating) {
				this.creating = false;
			} else if (this.emojiOpen) {
				this.emojiOpen = false;
			} else if (Media.recording()) {
				Media.stopRecording(false);
			} else if (this.searchField.isFocused() && !this.searchField.getText().isEmpty()) {
				this.searchField.setText("");
			} else {
				this.mc.displayGuiScreen(this.parent);
			}
			return;
		}
		if (this.confirmText != null || this.viewing != null) {
			return;
		}
		if (this.creating) {
			this.pickSearch.setFocused(true);
			this.pickSearch.textboxKeyTyped(typedChar, keyCode);
			this.pickScroll = 0;
			return;
		}
		if (keyCode == 28 || keyCode == 156) { // Enter
			if (this.messageField.isFocused()) {
				sendMessage();
			} else if (this.addField.isFocused()) {
				addFriend();
			} else if (this.statusField.isFocused()) {
				Social.setStatus(this.statusField.getText().trim(), (ok, msg, j) -> say(ok ? "Status saved." : msg));
			}
			return;
		}
		for (GuiTextField f : this.fields) {
			if (f.isFocused()) {
				f.textboxKeyTyped(typedChar, keyCode);
				if (f == this.searchField) {
					this.listScroll = 0;
				}
				return;
			}
		}
		// the open key closes it again when not typing
		if (keyCode == SocialModule.openKeyCode() && this.parent == null) {
			this.mc.displayGuiScreen(null);
		}
	}

	@Override
	public void updateScreen() {
		for (GuiTextField f : this.fields) {
			f.updateCursorCounter();
		}
	}
}
