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
	public static Potion CONDUIT_POWER, DOLPHINS_GRACE, DARKNESS, SLOW_FALLING, BAD_OMEN, HERO_OF_THE_VILLAGE;
	public static PotionType TURTLE_MASTER, LONG_TURTLE_MASTER, STRONG_TURTLE_MASTER, SLOW_FALLING_TYPE, LONG_SLOW_FALLING;

	/** Called at the end of {@link Potion#registerPotions()}. */
	public static void register() {
		CONDUIT_POWER = new PotionAero("conduit_power", false, 1950417).setPotionName("effect.conduitPower").setBeneficial();
		Potion.REGISTRY.register(29, new ResourceLocation("conduit_power"), CONDUIT_POWER);
		DOLPHINS_GRACE = new PotionAero("dolphins_grace", false, 8954814).setPotionName("effect.dolphinsGrace").setBeneficial();
		Potion.REGISTRY.register(30, new ResourceLocation("dolphins_grace"), DOLPHINS_GRACE);
		// batch 11 (part 4): Slow Falling (phantom membranes), Bad Omen and Hero of the Village (raids)
		SLOW_FALLING = new PotionAero("slow_falling", false, 16773073).setPotionName("effect.slowFalling").setBeneficial();
		Potion.REGISTRY.register(28, new ResourceLocation("slow_falling"), SLOW_FALLING);
		BAD_OMEN = new PotionAero("bad_omen", false, 745784).setPotionName("effect.badOmen");
		Potion.REGISTRY.register(31, new ResourceLocation("bad_omen"), BAD_OMEN);
		HERO_OF_THE_VILLAGE = new PotionAero("hero_of_the_village", false, 4521796).setPotionName("effect.heroOfTheVillage")
				.setBeneficial();
		Potion.REGISTRY.register(32, new ResourceLocation("hero_of_the_village"), HERO_OF_THE_VILLAGE);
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
		SLOW_FALLING_TYPE = PotionType.aeroRegister("slow_falling",
				new PotionType("slow_falling", new PotionEffect(SLOW_FALLING, 1800)));
		LONG_SLOW_FALLING = PotionType.aeroRegister("long_slow_falling",
				new PotionType("slow_falling", new PotionEffect(SLOW_FALLING, 4800)));
	}

	/**
	 * 1.20's gravity for a falling living thing: 0.08 a tick, or 0.01 with Slow
	 * Falling while going down (which also stops fall damage building up).
	 */
	public static double gravity(EntityLivingBase e) {
		if (SLOW_FALLING != null && e.motionY <= 0.0D && e.isPotionActive(SLOW_FALLING)) {
			e.fallDistance = 0.0F;
			return 0.01D;
		}

		return 0.08D;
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
