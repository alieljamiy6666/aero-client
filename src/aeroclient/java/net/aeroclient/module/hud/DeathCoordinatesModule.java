package net.aeroclient.module.hud;

import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.config.ConfigManager;
import net.aeroclient.event.TickEvent;
import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.theme.Theme;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;

/**
 * Remembers where you last died, so you can go back for your items: it says
 * so in chat when you die, and shows the spot (and how far away it is) on the
 * HUD. It's remembered for each world and server separately, even after
 * restarting the game.
 */
public class DeathCoordinatesModule extends TextHudModule {

	private final BooleanSetting chat = add(new BooleanSetting("Chat Message",
			"Say where you died in chat (only you see it).", true));
	private final BooleanSetting distance = add(new BooleanSetting("Show Distance",
			"Show how far away the spot is.", true));

	private boolean wasDead = false;
	private String deathWorld = null; // which world or server it was in
	private int deathX, deathY, deathZ, deathDim;
	private long deathTime;

	private String spotText = "", infoText = "";
	private long shownDist = -1L, shownMinutes = -1L;
	private boolean spotDirty = true;

	public DeathCoordinatesModule() {
		super("Death Coordinates", "Remembers where you last died, so you can get your things back.", 0,
				Anchor.TOP_LEFT, 0.008F, 0.67F);
		listen(TickEvent.class, e -> watchDeath());
	}

	/** Which world or server you're in, so each one keeps its own spot. */
	private String worldKey() {
		ServerData data = this.mc.getCurrentServerData();
		if (data != null && data.serverIP != null) {
			return "server:" + data.serverIP.toLowerCase();
		}
		return AeroClient.singleplayerWorld == null ? null : "world:" + AeroClient.singleplayerWorld;
	}

	private void watchDeath() {
		if (this.mc.player == null || this.mc.world == null) {
			this.wasDead = false;
			return;
		}
		boolean dead = this.mc.player.getHealth() <= 0.0F;
		if (dead && !this.wasDead) {
			this.deathWorld = worldKey();
			this.deathX = MathHelper.floor(this.mc.player.posX);
			this.deathY = MathHelper.floor(this.mc.player.posY);
			this.deathZ = MathHelper.floor(this.mc.player.posZ);
			this.deathDim = this.mc.player.dimension;
			this.deathTime = System.currentTimeMillis();
			this.spotDirty = true;
			ConfigManager.markDirty();
			if (this.chat.isOn() && this.mc.ingameGUI != null) {
				TextComponentString msg = new TextComponentString("You died at " + this.deathX + ", " + this.deathY
						+ ", " + this.deathZ + " in the " + dimName(this.deathDim) + ".");
				msg.getStyle().setColor(TextFormatting.AQUA);
				this.mc.ingameGUI.getChatGUI().printChatMessage(msg);
			}
		}
		this.wasDead = dead;
	}

	private static String dimName(int dim) {
		return dim == -1 ? "Nether" : (dim == 1 ? "End" : "Overworld");
	}

	@Override
	protected long refreshInterval() {
		return 250L;
	}

	@Override
	protected void refresh() {
		if (isPreview()) {
			setLine(0, "Died at: ", "-214 / 31 / 1088", Theme.text);
			setLine(1, "", "Overworld, 86 blocks away", Theme.textFaded);
			setLineCount(2);
			this.spotDirty = true;
			return;
		}
		String key = worldKey();
		if (this.deathWorld == null || key == null || !key.equals(this.deathWorld) || this.mc.player == null) {
			setLineCount(0); // no death here yet
			return;
		}
		if (this.spotDirty) {
			this.spotDirty = false;
			this.spotText = this.deathX + " / " + this.deathY + " / " + this.deathZ;
			this.shownDist = -2L;
			this.shownMinutes = -2L;
		}
		setLine(0, "Died at: ", this.spotText, Theme.text);
		long dist = -1L;
		if (this.distance.isOn() && this.mc.player.dimension == this.deathDim) {
			double dx = this.mc.player.posX - (this.deathX + 0.5D), dz = this.mc.player.posZ - (this.deathZ + 0.5D);
			dist = Math.round(Math.sqrt(dx * dx + dz * dz));
		}
		long minutes = (System.currentTimeMillis() - this.deathTime) / 60000L;
		if (dist != this.shownDist || minutes != this.shownMinutes) {
			this.shownDist = dist;
			this.shownMinutes = minutes;
			String when = minutes < 1L ? "just now" : (minutes < 60L ? minutes + " min ago" : (minutes / 60L) + " h ago");
			this.infoText = dimName(this.deathDim) + ", " + (dist >= 0L ? dist + " blocks away" : when);
		}
		setLine(1, "", this.infoText, Theme.textFaded);
		setLineCount(2);
	}

	@Override
	public void saveExtra(JSONObject json) {
		super.saveExtra(json);
		if (this.deathWorld != null) {
			JSONObject d = new JSONObject();
			d.put("world", this.deathWorld);
			d.put("x", this.deathX);
			d.put("y", this.deathY);
			d.put("z", this.deathZ);
			d.put("dim", this.deathDim);
			d.put("time", this.deathTime);
			json.put("lastDeath", d);
		}
	}

	@Override
	public void loadExtra(JSONObject json) {
		super.loadExtra(json);
		JSONObject d = json.optJSONObject("lastDeath");
		if (d != null && d.optString("world", null) != null) {
			this.deathWorld = d.optString("world", null);
			this.deathX = d.optInt("x", 0);
			this.deathY = d.optInt("y", 0);
			this.deathZ = d.optInt("z", 0);
			this.deathDim = d.optInt("dim", 0);
			this.deathTime = d.optLong("time", System.currentTimeMillis());
			this.spotDirty = true;
		}
	}
}
