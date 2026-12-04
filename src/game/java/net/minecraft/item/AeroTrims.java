package net.minecraft.item;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.init.Items;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;

/**
 * Aero Client (Minecraft 1.20): armor trims. An armor piece is trimmed in the
 * Smithing Table (template + armor + material, see AeroSmithing) and keeps
 * its trim in NBT exactly like 1.20: {Trim:{pattern:"minecraft:coast",
 * material:"minecraft:iron"}}.
 *
 * The trim is drawn on the armor you wear from textures made of Mojang's 1.20
 * trim patterns colored with each material's palette
 * (textures/trims/models/armor/PATTERN[_leggings]_MATERIAL.png), and on the item
 * icon through the "trim_type" item property, like 1.20's item models.
 * Trim material on matching armor (iron on iron, gold on gold, diamond on
 * diamond, netherite on netherite) uses the darker palette, like 1.20.
 * All 10 materials of 1.20, copper and amethyst included.
 */
public final class AeroTrims {

	/** The 16 patterns of 1.20 (template item: PATTERN_armor_trim_smithing_template), in ID order. */
	public static final String[] PATTERNS = { "coast", "dune", "eye", "host", "raiser", "rib", "sentry", "shaper",
			"silence", "snout", "spire", "tide", "vex", "ward", "wayfinder", "wild" };

	/** Trim materials: name, 1.20 item model index, tooltip color. */
	public static final String[] MATERIALS = { "quartz", "iron", "netherite", "redstone", "copper", "gold",
			"emerald", "diamond", "lapis", "amethyst" };
	private static final float[] INDEX = { 0.1F, 0.2F, 0.3F, 0.4F, 0.5F, 0.6F, 0.7F, 0.8F, 0.9F, 1.0F };
	private static final TextFormatting[] COLOR = { TextFormatting.WHITE, TextFormatting.GRAY,
			TextFormatting.DARK_GRAY, TextFormatting.DARK_RED, TextFormatting.RED, TextFormatting.GOLD,
			TextFormatting.DARK_GREEN, TextFormatting.AQUA, TextFormatting.BLUE, TextFormatting.DARK_PURPLE };

	private static final Map<String, ResourceLocation> TEXTURES = new HashMap<String, ResourceLocation>();

	public static final IItemPropertyGetter TRIM_TYPE = new IItemPropertyGetter() {
		public float apply(ItemStack stack, @Nullable net.minecraft.world.World worldIn,
				@Nullable net.minecraft.entity.EntityLivingBase entityIn) {
			int m = materialIndex(stack);
			return m < 0 ? 0.0F : INDEX[m];
		}
	};

	private AeroTrims() {
	}

	private static int indexOf(String[] list, String name) {
		for (int i = 0; i < list.length; ++i) {
			if (list[i].equals(name)) {
				return i;
			}
		}

		return -1;
	}

	private static String strip(String id) {
		return id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
	}

	/** The trim material an ingredient stands for, or null. */
	@Nullable
	public static String materialOf(ItemStack stack) {
		Item item = stack.getItem();

		if (item == Items.QUARTZ) {
			return "quartz";
		} else if (item == Items.IRON_INGOT) {
			return "iron";
		} else if (item == Items.NETHERITE_INGOT) {
			return "netherite";
		} else if (item == Items.REDSTONE) {
			return "redstone";
		} else if (item == Items.GOLD_INGOT) {
			return "gold";
		} else if (item == Items.EMERALD) {
			return "emerald";
		} else if (item == Items.DIAMOND) {
			return "diamond";
		} else if (item == Items.DYE && stack.getMetadata() == 4) {
			return "lapis";
		} else if (item == AeroItems.COPPER_INGOT) {
			return "copper";
		} else if (item == AeroItems.AMETHYST_SHARD) {
			return "amethyst";
		}

		return null;
	}

	/** Pattern of an armor piece's trim, or null if it has none. */
	@Nullable
	public static String pattern(ItemStack stack) {
		NBTTagCompound trim = stack.getSubCompound("Trim");

		if (trim == null) {
			return null;
		}

		String p = strip(trim.getString("pattern"));
		return indexOf(PATTERNS, p) >= 0 && materialIndex(stack) >= 0 ? p : null;
	}

	/** Index into MATERIALS of an armor piece's trim, or -1. */
	public static int materialIndex(ItemStack stack) {
		NBTTagCompound trim = stack.getSubCompound("Trim");
		return trim == null ? -1 : indexOf(MATERIALS, strip(trim.getString("material")));
	}

	public static ItemStack withTrim(ItemStack armor, String pattern, String material) {
		ItemStack out = armor.copy();
		out.func_190920_e(1);
		NBTTagCompound trim = new NBTTagCompound();
		trim.setString("pattern", "minecraft:" + pattern);
		trim.setString("material", "minecraft:" + material);
		out.setTagInfo("Trim", trim);
		return out;
	}

	/** iron on iron armor (etc.) uses the darker palette, like 1.20. */
	private static String paletteFor(String material, ItemArmor armor) {
		ItemArmor.ArmorMaterial m = armor.getArmorMaterial();
		boolean same = "iron".equals(material) && m == ItemArmor.ArmorMaterial.IRON
				|| "gold".equals(material) && m == ItemArmor.ArmorMaterial.GOLD
				|| "diamond".equals(material) && m == ItemArmor.ArmorMaterial.DIAMOND
				|| "netherite".equals(material) && m == ItemArmor.ArmorMaterial.NETHERITE;
		return same ? material + "_darker" : material;
	}

	/** The trim texture to draw over worn armor, or null if the piece has no trim. */
	@Nullable
	public static ResourceLocation armorTexture(ItemStack stack, ItemArmor armor, boolean legs) {
		String pattern = pattern(stack);

		if (pattern == null || materialIndex(stack) < 0) {
			return null;
		}

		String key = "textures/trims/models/armor/" + pattern + (legs ? "_leggings_" : "_")
				+ paletteFor(MATERIALS[materialIndex(stack)], armor) + ".png";
		ResourceLocation tex = TEXTURES.get(key);

		if (tex == null) {
			tex = new ResourceLocation(key);
			TEXTURES.put(key, tex);
		}

		return tex;
	}

	private static String title(String name) {
		StringBuilder b = new StringBuilder();

		for (String w : name.split("_")) {
			b.append(b.length() > 0 ? " " : "").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}

		return b.toString();
	}

	/** 1.20's tooltip lines for a trimmed armor piece. */
	public static void addTooltip(ItemStack stack, List<String> tooltip) {
		String pattern = pattern(stack);

		int m = materialIndex(stack);

		if (pattern != null && m >= 0) {
			tooltip.add(TextFormatting.GRAY + "Upgrade:");
			tooltip.add(" " + COLOR[m] + title(pattern) + " Armor Trim");
			tooltip.add(" " + COLOR[m] + title(MATERIALS[m]) + " Material");
		}
	}

	public static String patternTitle(String pattern) {
		return title(pattern);
	}
}
