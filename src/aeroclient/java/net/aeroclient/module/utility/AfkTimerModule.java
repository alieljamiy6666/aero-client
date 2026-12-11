package net.aeroclient.module.utility;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.Category;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.theme.Theme;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.init.SoundEvents;

/**
 * Shows how long you've been away from the keyboard (no keys, no moving, no
 * turning). It can chime after a while, so you know before a server that
 * kicks idle players does.
 */
public class AfkTimerModule extends TextHudModule {

	private final NumberSetting showAfter = add(new NumberSetting("Show After", "Seconds of no input before the timer shows.", 30, 5, 300, 5));
	private final NumberSetting chime = add(new NumberSetting("Chime After", "Minutes away before a chime plays (0 = never).", 0, 0, 30, 1));

	private long lastActive = System.currentTimeMillis();
	private float lastYaw, lastPitch;
	private boolean chimed;

	public AfkTimerModule() {
		super("AFK Timer", "Shows how long you've been away from the keyboard.", Category.UTILITY, 0, Anchor.TOP_CENTER,
				0.0F, 0.2F);
		listen(KeyEvent.class, e -> active());
		listen(TickEvent.class, e -> watch());
	}

	private void active() {
		this.lastActive = System.currentTimeMillis();
		this.chimed = false;
	}

	private void watch() {
		if (this.mc.player == null) {
			active();
			return;
		}
		float yaw = this.mc.player.rotationYaw, pitch = this.mc.player.rotationPitch;
		net.minecraft.client.settings.GameSettings gs = this.mc.gameSettings;
		boolean input = gs.keyBindForward.isKeyDown() || gs.keyBindBack.isKeyDown() || gs.keyBindLeft.isKeyDown()
				|| gs.keyBindRight.isKeyDown() || gs.keyBindJump.isKeyDown() || gs.keyBindAttack.isKeyDown()
				|| gs.keyBindUseItem.isKeyDown();
		if (input || yaw != this.lastYaw || pitch != this.lastPitch) {
			active(); // being pushed by water or mobs doesn't count, only your own input
		}
		this.lastYaw = yaw;
		this.lastPitch = pitch;
		int minutes = this.chime.getInt();
		if (minutes > 0 && !this.chimed && System.currentTimeMillis() - this.lastActive > minutes * 60000L) {
			this.chimed = true;
			this.mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.BLOCK_NOTE_BELL, 1.0F));
		}
	}

	@Override
	protected long refreshInterval() {
		return 250L;
	}

	@Override
	protected void refresh() {
		long seconds = isPreview() ? 192L : (System.currentTimeMillis() - this.lastActive) / 1000L;
		if (!isPreview() && seconds < this.showAfter.getInt()) {
			setLineCount(0);
			return;
		}
		long m = seconds / 60L, s = seconds % 60L;
		setLine(0, "AFK: ", m + ":" + (s < 10 ? "0" : "") + s, Theme.accentLight);
		setLineCount(1);
	}
}
