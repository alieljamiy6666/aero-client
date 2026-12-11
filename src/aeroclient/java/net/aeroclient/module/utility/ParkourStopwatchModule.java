package net.aeroclient.module.utility;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.Category;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.theme.Theme;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBasePressurePlate;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;

/**
 * A stopwatch for parkour and races. Step off a pressure plate to start it
 * and onto another to stop it, or use your own keys. It remembers your best
 * time until you close the game.
 */
public class ParkourStopwatchModule extends TextHudModule {

	private static final int IDLE = 0, READY = 1, RUNNING = 2, STOPPED = 3;

	private final BooleanSetting plates = add(new BooleanSetting("Pressure Plates",
			"Start when you step off a pressure plate, stop on the next one.", true));
	private final KeybindSetting startKey = add(new KeybindSetting("Start/Stop Key", "Starts or stops the stopwatch.", 0));
	private final KeybindSetting resetKey = add(new KeybindSetting("Reset Key", "Sets the stopwatch back to zero.", 0));

	private int state = IDLE;
	private long startedAt, elapsed, best;
	private boolean newBest;
	private boolean leftSinceStop;
	private final BlockPos feet = new BlockPos();

	public ParkourStopwatchModule() {
		super("Parkour Stopwatch", "A stopwatch for parkour: pressure plates start and stop it.", Category.UTILITY, 0,
				Anchor.TOP_CENTER, 0.0F, 0.12F);
		listen(TickEvent.class, e -> tick());
		listen(KeyEvent.class, e -> {
			if (!e.isPressed() || e.isRepeat() || e.getKey() == 0 || this.mc.currentScreen != null) {
				return;
			}
			if (e.getKey() == this.startKey.getKey()) {
				if (this.state == RUNNING) {
					stop();
				} else {
					start();
				}
			} else if (e.getKey() == this.resetKey.getKey()) {
				this.state = IDLE;
				this.elapsed = 0L;
				this.newBest = false;
			}
		});
	}

	private void start() {
		this.state = RUNNING;
		this.startedAt = Minecraft.getSystemTime();
		this.newBest = false;
	}

	private void stop() {
		this.elapsed = Minecraft.getSystemTime() - this.startedAt;
		this.state = STOPPED;
		this.leftSinceStop = false;
		this.newBest = this.best == 0L || this.elapsed < this.best;
		if (this.newBest) {
			this.best = this.elapsed;
		}
	}

	private void tick() {
		if (this.mc.player == null || !this.plates.isOn()) {
			return;
		}
		this.feet.setPos(this.mc.player.posX, this.mc.player.posY + 0.05D, this.mc.player.posZ);
		Block b = this.mc.world.getBlockState(this.feet).getBlock();
		boolean onPlate = b instanceof BlockBasePressurePlate;
		if (this.state == STOPPED && !onPlate) {
			this.leftSinceStop = true;
		}
		// after a finish, the time stays up until you step off the plate and onto one again
		if ((this.state == IDLE || (this.state == STOPPED && this.leftSinceStop)) && onPlate) {
			this.state = READY;
			this.elapsed = 0L;
		} else if (this.state == READY && !onPlate) {
			start();
		} else if (this.state == RUNNING && onPlate && Minecraft.getSystemTime() - this.startedAt > 1000L) {
			stop();
		}
	}

	@Override
	protected long refreshInterval() {
		return 50L;
	}

	@Override
	protected void refresh() {
		long t = isPreview() ? 12340L : this.state == RUNNING ? Minecraft.getSystemTime() - this.startedAt : this.elapsed;
		int color = this.state == RUNNING ? Theme.accentLight : this.state == STOPPED && this.newBest ? Theme.success : Theme.text;
		String label = this.state == READY ? "Ready: " : "Time: ";
		setLine(0, label, format(t), color);
		if (this.best > 0L || isPreview()) {
			setLine(1, "Best: ", format(isPreview() ? 11800L : this.best), Theme.textFaded);
			setLineCount(2);
		} else {
			setLineCount(1);
		}
	}

	/** 12.34s, or 1:02.34 over a minute. */
	static String format(long ms) {
		long cs = ms / 10L, s = cs / 100L, m = s / 60L;
		String hund = (cs % 100L < 10L ? "0" : "") + cs % 100L;
		if (m > 0L) {
			return m + ":" + (s % 60L < 10L ? "0" : "") + s % 60L + "." + hund;
		}
		return s + "." + hund + "s";
	}
}
