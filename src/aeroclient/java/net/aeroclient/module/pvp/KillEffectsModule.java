package net.aeroclient.module.pvp;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.pvp.HitTracker;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;

/**
 * A little celebration where something you defeated was: a lightning flash,
 * a burst of hearts, flames or fireworks. Only you see it; nothing is hurt or
 * set on fire.
 */
public class KillEffectsModule extends Module {

	private final ModeSetting effect = add(new ModeSetting("Effect", "What happens where it was.", "Lightning",
			"Lightning", "Hearts", "Flames", "Fireworks", "Smoke"));
	private final BooleanSetting playersOnly = add(new BooleanSetting("Players Only", "Only for players, not mobs.", false));

	public KillEffectsModule() {
		super("Kill Effects", "A lightning flash or burst where something you defeated was. Visual only.", Category.PVP, 0);
		HitTracker.addListener(new HitTracker.Listener() {
			@Override
			public void onKill(EntityLivingBase target) {
				if (isEnabled() && (!playersOnly.isOn() || target instanceof EntityPlayer)) {
					show(target);
				}
			}
		});
	}

	private void show(EntityLivingBase t) {
		switch (this.effect.get()) {
		case "Lightning": {
			// a bolt that's only a picture: "effect only" bolts never set fires or hurt anything
			EntityLightningBolt bolt = new EntityLightningBolt(this.mc.world, t.posX, t.posY, t.posZ, true);
			this.mc.world.addWeatherEffect(bolt);
			// on the client a bolt is silent, so add a soft crack (not the 10000-volume thunder)
			this.mc.getSoundHandler().playSound(PositionedSoundRecord.func_194007_a(SoundEvents.ENTITY_LIGHTNING_IMPACT,
					1.0F, 0.6F));
			break;
		}
		case "Hearts":
			burst(t, EnumParticleTypes.HEART, 14, 0.12D);
			break;
		case "Flames":
			burst(t, EnumParticleTypes.FLAME, 30, 0.1D);
			break;
		case "Fireworks":
			burst(t, EnumParticleTypes.FIREWORKS_SPARK, 40, 0.25D);
			this.mc.getSoundHandler().playSound(PositionedSoundRecord.func_194007_a(SoundEvents.ENTITY_FIREWORK_TWINKLE,
					1.0F, 0.5F));
			break;
		default:
			burst(t, EnumParticleTypes.CLOUD, 24, 0.08D);
			break;
		}
	}

	private void burst(EntityLivingBase t, EnumParticleTypes p, int n, double speed) {
		for (int i = 0; i < n; i++) {
			this.mc.world.spawnParticle(p, t.posX + (Math.random() - 0.5D) * t.width, t.posY + Math.random() * t.height,
					t.posZ + (Math.random() - 0.5D) * t.width, (Math.random() - 0.5D) * speed, Math.random() * speed,
					(Math.random() - 0.5D) * speed);
		}
	}
}
