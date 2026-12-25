package net.aeroclient.module.cosmetics;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.minecraft.util.EnumParticleTypes;

/** A trail of particles behind you as you walk, run or fly. Only you see it. */
public class TrailsModule extends Module {

	private static TrailsModule instance;

	public static final String[] TRAILS = { "Hearts", "Notes", "Sparkles", "Flames", "Rainbow", "Magic", "Clouds", "Ender" };

	private final ModeSetting trail = add(new ModeSetting("Trail", "What your trail is made of.", "Rainbow", TRAILS));
	private final NumberSetting amount = add(new NumberSetting("Amount", "How thick the trail is.", 2, 1, 5, 1));

	private int hue;

	public TrailsModule() {
		super("Trails", "Particles behind you as you move. Only you see them.", Category.COSMETICS, 0);
		instance = this;
		listen(TickEvent.class, e -> tick());
	}

	public static String current() {
		return instance != null && instance.isEnabled() ? instance.trail.get() : null;
	}

	public static void choose(String name) {
		if (instance == null) {
			return;
		}
		if (name != null) {
			instance.trail.set(name);
		}
		instance.setEnabled(name != null);
	}

	private void tick() {
		if (net.aeroclient.replay.ReplayViewer.active()) {
			return; // (no trail while watching a replay)
		}
		if (this.mc.player == null || this.mc.world == null || this.mc.isGamePaused() || this.mc.player.isInvisible()) {
			return;
		}
		double dx = this.mc.player.posX - this.mc.player.prevPosX, dz = this.mc.player.posZ - this.mc.player.prevPosZ;
		double dy = this.mc.player.posY - this.mc.player.prevPosY;
		if (dx * dx + dy * dy + dz * dz < 0.0025D) {
			return; // standing still
		}
		for (int i = 0; i < this.amount.getInt(); i++) {
			double x = this.mc.player.posX - dx * Math.random() + (Math.random() - 0.5D) * 0.4D;
			double y = this.mc.player.posY + 0.1D + Math.random() * 0.3D;
			double z = this.mc.player.posZ - dz * Math.random() + (Math.random() - 0.5D) * 0.4D;
			spawn(x, y, z);
		}
	}

	private void spawn(double x, double y, double z) {
		switch (this.trail.get()) {
		case "Hearts":
			this.mc.world.spawnParticle(EnumParticleTypes.HEART, x, y + 0.3D, z, 0, 0, 0);
			break;
		case "Notes":
			this.mc.world.spawnParticle(EnumParticleTypes.NOTE, x, y + 0.3D, z, Math.random(), 0, 0);
			break;
		case "Sparkles":
			this.mc.world.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, x, y, z, 0, 0.02D, 0);
			break;
		case "Flames":
			this.mc.world.spawnParticle(EnumParticleTypes.FLAME, x, y, z, 0, 0.01D, 0);
			break;
		case "Magic":
			this.mc.world.spawnParticle(EnumParticleTypes.SPELL_WITCH, x, y, z, 0, 0, 0);
			break;
		case "Clouds":
			this.mc.world.spawnParticle(EnumParticleTypes.CLOUD, x, y, z, 0, 0.01D, 0);
			break;
		case "Ender":
			this.mc.world.spawnParticle(EnumParticleTypes.PORTAL, x, y, z, (Math.random() - 0.5D), Math.random() * 0.5D,
					(Math.random() - 0.5D));
			break;
		default: { // Rainbow
			this.hue = (this.hue + 11) % 360;
			float h = this.hue / 360.0F * 6.0F;
			int k = (int) h;
			float f = h - k;
			float[][] c = { { 1, f, 0 }, { 1 - f, 1, 0 }, { 0, 1, f }, { 0, 1 - f, 1 }, { f, 0, 1 }, { 1, 0, 1 - f } };
			float[] rgb = c[k % 6];
			this.mc.world.spawnParticle(EnumParticleTypes.REDSTONE, x, y, z, Math.max(0.001F, rgb[0]), rgb[1], rgb[2]);
			break;
		}
		}
	}
}
