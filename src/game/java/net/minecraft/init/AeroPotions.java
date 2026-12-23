package net.minecraft.init;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionAero;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionType;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): the status effects 1.12 doesn't have, what they
 * change, and the potions of them.
 * <ul>
 * <li>Conduit Power (a conduit): no air used under water, mining faster (like
 * Haste), and seeing under water as if it were light (by how well the eyes have
 * got used to the water).</li>
 * <li>Dolphin's Grace (swimming near dolphins): much faster swimming.</li>
 * <li>Darkness (wardens and sculk shriekers): the world goes dark around you,
 * pulsing, with black fog 15 blocks away.</li>
 * <li>The Potion of the Turtle Master (awkward potion + turtle shell):
 * Slowness IV and Resistance III; longer with redstone, stronger with
 * glowstone.</li>
 * </ul>
 */
public class AeroPotions {
	public static Potion CONDUIT_POWER, DOLPHINS_GRACE, DARKNESS;
	public static PotionType TURTLE_MASTER, LONG_TURTLE_MASTER, STRONG_TURTLE_MASTER;

	/** Called at the end of {@link Potion#registerPotions()}. */
	public static void register() {
		CONDUIT_POWER = new PotionAero("conduit_power", false, 1950417).setPotionName("effect.conduitPower").setBeneficial();
		Potion.REGISTRY.register(29, new ResourceLocation("conduit_power"), CONDUIT_POWER);
		DOLPHINS_GRACE = new PotionAero("dolphins_grace", false, 8954814).setPotionName("effect.dolphinsGrace").setBeneficial();
		Potion.REGISTRY.register(30, new ResourceLocation("dolphins_grace"), DOLPHINS_GRACE);
		// (31 and 32 are 1.20's Bad Omen and Hero of the Village)
		DARKNESS = new PotionAero("darkness", true, 2696993).setPotionName("effect.darkness");
		Potion.REGISTRY.register(33, new ResourceLocation("darkness"), DARKNESS);
	}

	/** Called at the end of {@link PotionType#registerPotionTypes()}, before its registry is checked. */
	public static void registerTypes() {
		TURTLE_MASTER = PotionType.aeroRegister("turtle_master", new PotionType("turtle_master",
				new PotionEffect(MobEffects.SLOWNESS, 400, 3), new PotionEffect(MobEffects.RESISTANCE, 400, 2)));
		LONG_TURTLE_MASTER = PotionType.aeroRegister("long_turtle_master", new PotionType("turtle_master",
				new PotionEffect(MobEffects.SLOWNESS, 800, 3), new PotionEffect(MobEffects.RESISTANCE, 800, 2)));
		STRONG_TURTLE_MASTER = PotionType.aeroRegister("strong_turtle_master", new PotionType("turtle_master",
				new PotionEffect(MobEffects.SLOWNESS, 400, 5), new PotionEffect(MobEffects.RESISTANCE, 400, 3)));
	}

	/** Water Breathing or Conduit Power: no air used under water (1.20's MobEffectUtil.hasWaterBreathing). */
	public static boolean hasWaterBreathing(EntityLivingBase entity) {
		return entity.isPotionActive(MobEffects.WATER_BREATHING) || CONDUIT_POWER != null && entity.isPotionActive(CONDUIT_POWER);
	}

	/** Haste or Conduit Power (1.20's MobEffectUtil.hasDigSpeed). */
	public static boolean hasDigSpeed(EntityLivingBase entity) {
		return entity.isPotionActive(MobEffects.HASTE) || CONDUIT_POWER != null && entity.isPotionActive(CONDUIT_POWER);
	}

	/** The stronger of Haste's and Conduit Power's levels (MobEffectUtil.getDigSpeedAmplification). */
	public static int digSpeedAmplifier(EntityLivingBase entity) {
		int a = 0, b = 0;

		if (entity.isPotionActive(MobEffects.HASTE)) {
			a = entity.getActivePotionEffect(MobEffects.HASTE).getAmplifier();
		}

		if (CONDUIT_POWER != null && entity.isPotionActive(CONDUIT_POWER)) {
			b = entity.getActivePotionEffect(CONDUIT_POWER).getAmplifier();
		}

		return Math.max(a, b);
	}

	/** How much an entity keeps of its speed each tick in water (Dolphin's Grace: 0.96). */
	public static float waterSlowDown(EntityLivingBase entity, float slowDown) {
		return DOLPHINS_GRACE != null && entity.isPotionActive(DOLPHINS_GRACE) ? 0.96F : slowDown;
	}
}
