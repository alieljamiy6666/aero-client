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
}
