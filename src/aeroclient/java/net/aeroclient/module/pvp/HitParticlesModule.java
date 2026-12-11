package net.aeroclient.module.pvp;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.pvp.HitTracker;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumParticleTypes;

/**
 * Extra particles where your hits land, like crit sparks or hearts. Only you
 * see them, and they don't change damage.
 */
public class HitParticlesModule extends Module {

	private final ModeSetting type = add(new ModeSetting("Particles", "Which particles burst out on a hit.", "Crit",
			"Crit", "Magic", "Hearts", "Flames", "Notes", "Sparks"));
	private final NumberSetting amount = add(new NumberSetting("Amount", "How many (1 is a normal crit).", 1.0, 0.5, 4.0, 0.5));

	public HitParticlesModule() {
		super("Custom Hit Particles", "Extra particles where your hits land. Visual only.", Category.PVP, 0);
		HitTracker.addListener(new HitTracker.Listener() {
			@Override
			public void onHit(EntityLivingBase target) {
				if (isEnabled()) {
					burst(target);
				}
			}
		});
	}

	private void burst(EntityLivingBase t) {
		String type = this.type.get();
		if ("Crit".equals(type) || "Magic".equals(type)) {
			EnumParticleTypes p = "Crit".equals(type) ? EnumParticleTypes.CRIT : EnumParticleTypes.CRIT_MAGIC;
			for (int i = 0; i < Math.round(this.amount.get()); i++) {
				this.mc.effectRenderer.emitParticleAtEntity(t, p);
			}
			return;
		}
		EnumParticleTypes p = "Hearts".equals(type) ? EnumParticleTypes.HEART
				: "Flames".equals(type) ? EnumParticleTypes.FLAME
						: "Notes".equals(type) ? EnumParticleTypes.NOTE : EnumParticleTypes.FIREWORKS_SPARK;
		int n = (int) Math.round(6 * this.amount.get());
		for (int i = 0; i < n; i++) {
			double x = t.posX + (Math.random() - 0.5D) * t.width * 1.5D;
			double y = t.posY + t.height * (0.3D + Math.random() * 0.7D);
			double z = t.posZ + (Math.random() - 0.5D) * t.width * 1.5D;
			double s = p == EnumParticleTypes.NOTE ? Math.random() : 0.08D;
			this.mc.world.spawnParticle(p, x, y, z, (Math.random() - 0.5D) * s, Math.random() * 0.08D,
					(Math.random() - 0.5D) * s);
		}
	}
}
