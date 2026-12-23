package net.minecraft.enchantment;

import net.minecraft.inventory.EntityEquipmentSlot;

/** Aero Client: the Minecraft 1.20 enchantments 1.12 doesn't have, with 1.20's numbers. */
public final class EnchantmentAero120 {
	private EnchantmentAero120() {
	}

	/** Soul Speed: faster on soul sand and soul soil (see EntityLivingBase). */
	public static class SoulSpeed extends Enchantment {
		public SoulSpeed() {
			super(Enchantment.Rarity.VERY_RARE, EnumEnchantmentType.ARMOR_FEET,
					new EntityEquipmentSlot[] { EntityEquipmentSlot.FEET });
			this.setName("soulSpeed");
		}

		public int getMinEnchantability(int level) {
			return level * 10;
		}

		public int getMaxEnchantability(int level) {
			return this.getMinEnchantability(level) + 15;
		}

		public boolean isTreasureEnchantment() {
			return true;
		}

		public boolean isDiscoverable() {
			return false;
		}

		public int getMaxLevel() {
			return 3;
		}
	}

	/**
	 * Swift Sneak (ancient cities only): sneaking at 30% of walking speed plus
	 * 15% per level (1.20's SwiftSneakEnchantment).
	 */
	public static class SwiftSneak extends Enchantment {
		public SwiftSneak() {
			super(Enchantment.Rarity.VERY_RARE, EnumEnchantmentType.ARMOR_LEGS,
					new EntityEquipmentSlot[] { EntityEquipmentSlot.LEGS });
			this.setName("swiftSneak");
		}

		public int getMinEnchantability(int level) {
			return level * 25;
		}

		public int getMaxEnchantability(int level) {
			return this.getMinEnchantability(level) + 50;
		}

		public boolean isTreasureEnchantment() {
			return true;
		}

		public boolean isDiscoverable() {
			return false;
		}

		public int getMaxLevel() {
			return 3;
		}
	}

	/** Multishot: three arrows (or rockets) for one. */
	public static class Multishot extends Enchantment {
		public Multishot() {
			super(Enchantment.Rarity.RARE, EnumEnchantmentType.CROSSBOW,
					new EntityEquipmentSlot[] { EntityEquipmentSlot.MAINHAND });
			this.setName("multishot");
		}

		public int getMinEnchantability(int level) {
			return 20;
		}

		public int getMaxEnchantability(int level) {
			return 50;
		}

		public int getMaxLevel() {
			return 1;
		}

		protected boolean canApplyTogether(Enchantment ench) {
			return super.canApplyTogether(ench) && !(ench instanceof Piercing);
		}
	}

	/** Quick Charge: 5 ticks less to load per level. */
	public static class QuickCharge extends Enchantment {
		public QuickCharge() {
			super(Enchantment.Rarity.UNCOMMON, EnumEnchantmentType.CROSSBOW,
					new EntityEquipmentSlot[] { EntityEquipmentSlot.MAINHAND });
			this.setName("quickCharge");
		}

		public int getMinEnchantability(int level) {
			return 12 + (level - 1) * 20;
		}

		public int getMaxEnchantability(int level) {
			return 50;
		}

		public int getMaxLevel() {
			return 3;
		}
	}

	/** Piercing: arrows go through one more mob per level. */
	public static class Piercing extends Enchantment {
		public Piercing() {
			super(Enchantment.Rarity.COMMON, EnumEnchantmentType.CROSSBOW,
					new EntityEquipmentSlot[] { EntityEquipmentSlot.MAINHAND });
			this.setName("piercing");
		}

		public int getMinEnchantability(int level) {
			return 1 + (level - 1) * 10;
		}

		public int getMaxEnchantability(int level) {
			return 50;
		}

		public int getMaxLevel() {
			return 4;
		}

		protected boolean canApplyTogether(Enchantment ench) {
			return super.canApplyTogether(ench) && !(ench instanceof Multishot);
		}
	}

	/** Loyalty: a thrown trident flies back to its thrower (1.20: 5 + 7 per level to 50). */
	public static class Loyalty extends Enchantment {
		public Loyalty() {
			super(Enchantment.Rarity.UNCOMMON, EnumEnchantmentType.TRIDENT,
					new EntityEquipmentSlot[] { EntityEquipmentSlot.MAINHAND });
			this.setName("loyalty");
		}

		public int getMinEnchantability(int level) {
			return 5 + level * 7;
		}

		public int getMaxEnchantability(int level) {
			return 50;
		}

		public int getMaxLevel() {
			return 3;
		}
	}

	/** Impaling: 2.5 more damage per level to water animals (1.20 Java). */
	public static class Impaling extends Enchantment {
		public Impaling() {
			super(Enchantment.Rarity.RARE, EnumEnchantmentType.TRIDENT,
					new EntityEquipmentSlot[] { EntityEquipmentSlot.MAINHAND });
			this.setName("impaling");
		}

		public int getMinEnchantability(int level) {
			return 1 + (level - 1) * 8;
		}

		public int getMaxEnchantability(int level) {
			return this.getMinEnchantability(level) + 20;
		}

		public int getMaxLevel() {
			return 5;
		}

		public float calcDamageByCreature(int level, net.minecraft.entity.EnumCreatureAttribute creatureType) {
			return creatureType == net.minecraft.entity.EnumCreatureAttribute.WATER ? (float) level * 2.5F : 0.0F;
		}
	}

	/** Riptide: in water or rain the trident launches its thrower instead of flying off. */
	public static class Riptide extends Enchantment {
		public Riptide() {
			super(Enchantment.Rarity.RARE, EnumEnchantmentType.TRIDENT,
					new EntityEquipmentSlot[] { EntityEquipmentSlot.MAINHAND });
			this.setName("riptide");
		}

		public int getMinEnchantability(int level) {
			return 10 + level * 7;
		}

		public int getMaxEnchantability(int level) {
			return 50;
		}

		public int getMaxLevel() {
			return 3;
		}

		protected boolean canApplyTogether(Enchantment ench) {
			return super.canApplyTogether(ench) && !(ench instanceof Loyalty) && !(ench instanceof Channeling);
		}
	}

	/** Channeling: in a thunderstorm a thrown trident calls down lightning on what it hits. */
	public static class Channeling extends Enchantment {
		public Channeling() {
			super(Enchantment.Rarity.VERY_RARE, EnumEnchantmentType.TRIDENT,
					new EntityEquipmentSlot[] { EntityEquipmentSlot.MAINHAND });
			this.setName("channeling");
		}

		public int getMinEnchantability(int level) {
			return 25;
		}

		public int getMaxEnchantability(int level) {
			return 50;
		}

		public int getMaxLevel() {
			return 1;
		}
	}

	public static int level(String name, net.minecraft.item.ItemStack stack) {
		Enchantment e = Enchantment.getEnchantmentByLocation(name);
		return e == null ? 0 : EnchantmentHelper.getEnchantmentLevel(e, stack);
	}
}
