package net.aeroclient.module.utility;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.toast.Toasts;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.init.SoundEvents;

/**
 * A friendly reminder to take a short break after a while of playing: stand
 * up, stretch, drink some water and rest your eyes.
 */
public class BreakReminderModule extends Module {

	private static final String[] TIPS = { "Stand up and stretch for a minute.", "Drink some water.",
			"Look at something far away to rest your eyes.", "Roll your shoulders and take a deep breath.",
			"Take a short walk, the game will wait." };

	private final NumberSetting every = add(new NumberSetting("Every", "Minutes of playing between reminders.", 60, 15, 180, 5));
	private final BooleanSetting sound = add(new BooleanSetting("Sound", "Play a soft chime with the reminder.", true));

	private long playedMs;
	private long lastTick;
	private int tip;

	public BreakReminderModule() {
		super("Break Reminder", "Reminds you to take a short break after a while.", Category.UTILITY, 0);
		listen(TickEvent.class, e -> tick());
	}

	@Override
	protected void onEnable() {
		this.playedMs = 0L;
		this.lastTick = 0L;
	}

	private void tick() {
		long now = System.currentTimeMillis();
		if (this.mc.player == null || this.mc.isGamePaused()) {
			this.lastTick = 0L; // menus and pause don't count
			return;
		}
		if (this.lastTick != 0L) {
			long d = now - this.lastTick;
			if (d > 0L && d < 5000L) {
				this.playedMs += d;
			}
		}
		this.lastTick = now;
		if (this.playedMs >= this.every.getInt() * 60000L) {
			this.playedMs = 0L;
			long minutes = this.every.getInt();
			String played = minutes >= 60 && minutes % 60 == 0 ? (minutes / 60) + (minutes == 60 ? " hour" : " hours")
					: minutes + " minutes";
			Toasts.info("Time for a short break", "You've played for " + played + ". " + TIPS[this.tip++ % TIPS.length]);
			if (this.sound.isOn()) {
				this.mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.BLOCK_NOTE_CHIME, 1.0F));
			}
		}
	}
}
