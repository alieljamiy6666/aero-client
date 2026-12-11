package net.aeroclient.module.pvp;

import java.util.List;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.util.EnumParticleTypes;

/**
 * A trail of particles behind arrows while they fly, so you can follow your
 * shots. Only you see it.
 */
public class ArrowTrailsModule extends Module {

	private final ModeSetting type = add(new ModeSetting("Trail", "What the trail is made of.", "Sparkles", "Sparkles",
			"Hearts", "Flames", "Notes", "Magic", "Rainbow"));
	private final BooleanSetting everyone = add(new BooleanSetting("Everyone's Arrows", "Trails on other players' arrows too.", false));

	private int hue;

	public ArrowTrailsModule() {
		super("Arrow Trails", "Particles behind arrows while they fly. Visual only.", Category.PVP, 0);
		listen(TickEvent.class, e -> tick());
	}

	private void tick() {
		if (this.mc.world == null || this.mc.player == null || this.mc.isGamePaused()) {
			return;
		}
		List<Entity> list = this.mc.world.loadedEntityList;
		for (int i = 0; i < list.size(); i++) {
			Entity e = list.get(i);
			if (!(e instanceof EntityArrow)) {
				continue;
			}
			EntityArrow a = (EntityArrow) e;
			double dx = a.posX - a.prevPosX, dy = a.posY - a.prevPosY, dz = a.posZ - a.prevPosZ;
			boolean flying = dx * dx + dy * dy + dz * dz > 0.01D; // arrows stuck in a block don't move
			if (!flying || (!this.everyone.isOn() && a.shootingEntity != this.mc.player)
					|| a.getDistanceSqToEntity(this.mc.player) > 64.0D * 64.0D) {
				continue;
			}
			spawn(a.posX, a.posY, a.posZ);
		}
	}

	private void spawn(double x, double y, double z) {
		switch (this.type.get()) {
		case "Hearts":
			this.mc.world.spawnParticle(EnumParticleTypes.HEART, x, y, z, 0, 0, 0);
			break;
		case "Flames":
			this.mc.world.spawnParticle(EnumParticleTypes.FLAME, x, y, z, 0, 0, 0);
			break;
		case "Notes":
			this.mc.world.spawnParticle(EnumParticleTypes.NOTE, x, y, z, Math.random(), 0, 0);
			break;
		case "Magic":
			this.mc.world.spawnParticle(EnumParticleTypes.SPELL_WITCH, x, y, z, 0, 0, 0);
			break;
		case "Rainbow": {
			this.hue = (this.hue + 7) % 360;
			float h = this.hue / 360.0F * 6.0F;
			int k = (int) h;
			float f = h - k;
			float[][] c = { { 1, f, 0 }, { 1 - f, 1, 0 }, { 0, 1, f }, { 0, 1 - f, 1 }, { f, 0, 1 }, { 1, 0, 1 - f } };
			float[] rgb = c[k % 6];
			// redstone dust takes its color from the "speed" values
			this.mc.world.spawnParticle(EnumParticleTypes.REDSTONE, x, y, z, Math.max(0.001F, rgb[0]), rgb[1], rgb[2]);
			break;
		}
		default:
			this.mc.world.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, x, y, z, 0, 0, 0);
			break;
		}
	}
}
