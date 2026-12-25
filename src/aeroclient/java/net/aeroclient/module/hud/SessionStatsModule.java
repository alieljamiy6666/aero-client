package net.aeroclient.module.hud;

import net.aeroclient.event.ChatReceiveEvent;
import net.aeroclient.event.ServerJoinEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.theme.Theme;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * Counts what you did this session: kills, deaths, blocks broken and blocks
 * placed. Starts again from zero when you join a world or server (or keeps
 * counting, if you turn that off).
 *
 * Kills are counted from the server's death messages ("Steve was slain by
 * You"), so they only count on servers that show death messages in chat.
 */
public class SessionStatsModule extends TextHudModule {

	private static SessionStatsModule instance;

	private final BooleanSetting showKills = add(new BooleanSetting("Kills", "Show kills.", true));
	private final BooleanSetting showDeaths = add(new BooleanSetting("Deaths", "Show deaths.", true));
	private final BooleanSetting showKd = add(new BooleanSetting("K/D", "Show kills divided by deaths.", false));
	private final BooleanSetting showBroken = add(new BooleanSetting("Blocks Broken", "Show blocks broken.", true));
	private final BooleanSetting showPlaced = add(new BooleanSetting("Blocks Placed", "Show blocks placed.", true));
	private final BooleanSetting resetOnJoin = add(new BooleanSetting("Reset When You Join",
			"Start from zero every time you join a world or server.", true));

	private int kills, deaths, broken, placed;
	private boolean wasDead;

	public SessionStatsModule() {
		super("Session Stats", "Counts your kills, deaths and blocks broken and placed this session.", 0,
				Anchor.MIDDLE_LEFT, 0.008F, 0.0F);
		instance = this;
		listen(ServerJoinEvent.class, e -> {
			if (this.resetOnJoin.isOn()) {
				this.kills = this.deaths = this.broken = this.placed = 0;
			}
		});
		listen(TickEvent.class, e -> watchDeath());
		listen(ChatReceiveEvent.class, this::watchKill);
	}

	/** Called by the game when you break a block. */
	public static void broken() {
		net.aeroclient.stats.SessionRecap.mined();
		if (instance != null && instance.isEnabled()) {
			instance.broken++;
		}
	}

	/** Called by the game after you right-click a block with an item; counts it if a block was placed. */
	public static EnumActionResult placed(Item item, EnumActionResult result) {
		if (result == EnumActionResult.SUCCESS && item instanceof ItemBlock) {
			net.aeroclient.stats.SessionRecap.placed();
			net.aeroclient.challenges.Challenges.placed(item); // Daily Challenges and Seasonal Events
		}
		if (instance != null && instance.isEnabled() && result == EnumActionResult.SUCCESS
				&& item instanceof ItemBlock) {
			instance.placed++;
		}
		return result;
	}

	private void watchDeath() {
		if (this.mc.player == null) {
			return;
		}
		boolean dead = this.mc.player.getHealth() <= 0.0F;
		if (dead && !this.wasDead) {
			this.deaths++;
		}
		this.wasDead = dead;
	}

	/** A death message that names you as the killer counts as a kill. */
	private void watchKill(ChatReceiveEvent event) {
		if (this.mc.player == null || event.getType() == ChatType.GAME_INFO) {
			return;
		}
		String me = this.mc.player.getName();
		ITextComponent msg = event.getMessage();
		if (msg instanceof TextComponentTranslation) {
			TextComponentTranslation t = (TextComponentTranslation) msg;
			Object[] args = t.getFormatArgs();
			if (t.getKey().startsWith("death.") && args.length >= 2 && nameOf(args[1]).equals(me)
					&& !nameOf(args[0]).equals(me)) {
				this.kills++;
			}
			return;
		}
		if (event.getType() != ChatType.SYSTEM) {
			return; // plain player chat can't be a death message
		}
		// servers that send death messages as plain text: "Steve was slain by You", "... by You using ..."
		String text = msg.getUnformattedText();
		int by = text.lastIndexOf(" by " + me);
		if (by > 0 && !text.startsWith(me + " ") && !text.startsWith("<")) {
			int end = by + 4 + me.length();
			if (end == text.length() || text.startsWith(" using", end) || text.startsWith(" with", end)
					|| text.charAt(end) == '.' || text.charAt(end) == '!') {
				this.kills++;
			}
		}
	}

	private static String nameOf(Object arg) {
		if (arg instanceof ITextComponent) {
			return ((ITextComponent) arg).getUnformattedText();
		}
		return String.valueOf(arg);
	}

	@Override
	protected long refreshInterval() {
		return 250L;
	}

	@Override
	protected void refresh() {
		boolean preview = isPreview();
		int k = preview ? 7 : this.kills, d = preview ? 2 : this.deaths;
		int b = preview ? 143 : this.broken, p = preview ? 96 : this.placed;
		int line = 0;
		if (this.showKills.isOn()) {
			setLine(line++, "Kills: ", String.valueOf(k), Theme.text);
		}
		if (this.showDeaths.isOn()) {
			setLine(line++, "Deaths: ", String.valueOf(d), Theme.text);
		}
		if (this.showKd.isOn()) {
			setLine(line++, "K/D: ", d == 0 ? String.valueOf(k) : twoDecimals(k / (double) d), Theme.text);
		}
		if (this.showBroken.isOn()) {
			setLine(line++, "Broken: ", String.valueOf(b), Theme.text);
		}
		if (this.showPlaced.isOn()) {
			setLine(line++, "Placed: ", String.valueOf(p), Theme.text);
		}
		setLineCount(line);
	}
}
