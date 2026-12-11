package net.aeroclient.module.utility;

import java.util.Calendar;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.StringSetting;
import net.aeroclient.toast.Toasts;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.init.SoundEvents;

/**
 * An alarm clock in the game: at the time you set (your computer's time),
 * a pop-up and a sound remind you, like "Dinner" or "Homework". It goes off
 * once a day.
 */
public class ClockAlarmModule extends Module {

	private final StringSetting time = add(new StringSetting("Time", "When it goes off: hour:minute, like 18:30.", "18:00", 5));
	private final StringSetting label = add(new StringSetting("Label", "What the alarm is for.", "Alarm", 40));
	private final BooleanSetting sound = add(new BooleanSetting("Sound", "Play a sound (three bells).", true));

	private final Calendar calendar = Calendar.getInstance();
	private int firedDay = -1;
	private int bells;
	private int bellIn;

	public ClockAlarmModule() {
		super("Clock Alarm", "An alarm at a time you choose, like dinner time.", Category.UTILITY, 0);
		listen(TickEvent.class, e -> tick());
	}

	@Override
	protected void onEnable() {
		// don't go off straight away if the time already passed today
		this.calendar.setTimeInMillis(System.currentTimeMillis());
		int[] t = parse(this.time.get());
		int nowMin = this.calendar.get(Calendar.HOUR_OF_DAY) * 60 + this.calendar.get(Calendar.MINUTE);
		this.firedDay = t != null && nowMin > t[0] * 60 + t[1] ? this.calendar.get(Calendar.DAY_OF_YEAR) : -1;
	}

	private static int[] parse(String s) {
		try {
			String[] p = s.trim().split("[:.]");
			int h = Integer.parseInt(p[0].trim()), m = p.length > 1 ? Integer.parseInt(p[1].trim()) : 0;
			return h >= 0 && h < 24 && m >= 0 && m < 60 ? new int[] { h, m } : null;
		} catch (RuntimeException e) {
			return null;
		}
	}

	private void tick() {
		if (this.bells > 0 && --this.bellIn <= 0) {
			this.bells--;
			this.bellIn = 12;
			this.mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.BLOCK_NOTE_BELL, 1.0F));
		}
		int[] t = parse(this.time.get());
		if (t == null) {
			return;
		}
		this.calendar.setTimeInMillis(System.currentTimeMillis());
		int day = this.calendar.get(Calendar.DAY_OF_YEAR);
		if (day == this.firedDay) {
			return;
		}
		if (this.calendar.get(Calendar.HOUR_OF_DAY) == t[0] && this.calendar.get(Calendar.MINUTE) == t[1]) {
			this.firedDay = day;
			String what = this.label.get().trim().isEmpty() ? "Alarm" : this.label.get().trim();
			Toasts.info(what, "It's " + this.time.get().trim() + ".");
			if (this.sound.isOn()) {
				this.bells = 3;
				this.bellIn = 0;
			}
		}
	}
}
