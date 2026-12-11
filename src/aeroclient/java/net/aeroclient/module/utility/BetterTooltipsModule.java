package net.aeroclient.module.utility;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;

/**
 * More useful item tooltips: durability as numbers, what each enchantment
 * does (hold Shift), how expensive the item has got to repair in an anvil,
 * and the item's ID.
 */
public class BetterTooltipsModule extends Module {

	private static BetterTooltipsModule instance;

	private static final Map<String, String> ENCHANTS = new HashMap<>();

	static {
		ENCHANTS.put("enchantment.protect.all", "Less damage from most things");
		ENCHANTS.put("enchantment.protect.fire", "Less fire damage, and you burn for less time");
		ENCHANTS.put("enchantment.protect.fall", "Less fall damage");
		ENCHANTS.put("enchantment.protect.explosion", "Less explosion damage and knockback");
		ENCHANTS.put("enchantment.protect.projectile", "Less damage from arrows and fireballs");
		ENCHANTS.put("enchantment.oxygen", "Breathe longer underwater");
		ENCHANTS.put("enchantment.waterWorker", "Mine at normal speed underwater");
		ENCHANTS.put("enchantment.thorns", "Hurts whatever hits you");
		ENCHANTS.put("enchantment.waterWalker", "Move faster underwater");
		ENCHANTS.put("enchantment.frostWalker", "Freezes water you walk over");
		ENCHANTS.put("enchantment.binding_curse", "Can't be taken off once you wear it");
		ENCHANTS.put("enchantment.damage.all", "More damage");
		ENCHANTS.put("enchantment.damage.undead", "More damage to zombies and skeletons");
		ENCHANTS.put("enchantment.damage.arthropods", "More damage to spiders");
		ENCHANTS.put("enchantment.knockback", "Knocks things back farther");
		ENCHANTS.put("enchantment.fire", "Sets what you hit on fire");
		ENCHANTS.put("enchantment.lootBonus", "Mobs drop more loot");
		ENCHANTS.put("enchantment.sweeping", "Stronger sweep attacks");
		ENCHANTS.put("enchantment.digging", "Mines faster");
		ENCHANTS.put("enchantment.untouching", "Blocks drop themselves (Silk Touch)");
		ENCHANTS.put("enchantment.durability", "Lasts longer before breaking");
		ENCHANTS.put("enchantment.lootBonusDigger", "More drops from ores");
		ENCHANTS.put("enchantment.arrowDamage", "Arrows do more damage");
		ENCHANTS.put("enchantment.arrowKnockback", "Arrows knock back farther");
		ENCHANTS.put("enchantment.arrowFire", "Arrows set things on fire");
		ENCHANTS.put("enchantment.arrowInfinite", "Shoot without using arrows (you need one)");
		ENCHANTS.put("enchantment.lootBonusFishing", "Better things when fishing");
		ENCHANTS.put("enchantment.fishingSpeed", "Fish bite sooner");
		ENCHANTS.put("enchantment.mending", "XP you pick up repairs it");
		ENCHANTS.put("enchantment.vanishing_curse", "Disappears when you die");
	}

	private final BooleanSetting durability = add(new BooleanSetting("Durability", "Show durability as numbers.", true));
	private final BooleanSetting enchants = add(new BooleanSetting("Enchantment Info", "What each enchantment does (hold Shift).", true));
	private final BooleanSetting repair = add(new BooleanSetting("Repair Cost", "How much an anvil will cost (it grows each time).", true));
	private final BooleanSetting itemId = add(new BooleanSetting("Item ID", "The item's ID, like minecraft:diamond_sword.", false));

	public BetterTooltipsModule() {
		super("Better Tooltips", "Durability numbers, enchantment info and more in item tooltips.", Category.UTILITY, 0);
		instance = this;
		enabledByDefault();
	}

	/** Adds the extra lines to an item's tooltip. */
	public static void addLines(ItemStack stack, List<String> list, boolean advanced) {
		if (instance == null || !instance.isEnabled() || stack == null || stack.func_190926_b()) {
			return;
		}
		if (instance.durability.isOn() && !advanced && stack.isItemStackDamageable()) {
			int max = stack.getMaxDamage(), left = max - stack.getItemDamage();
			float pct = left / (float) max;
			TextFormatting c = pct > 0.5F ? TextFormatting.GREEN : pct > 0.2F ? TextFormatting.YELLOW : TextFormatting.RED;
			list.add(TextFormatting.GRAY + "Durability: " + c + left + TextFormatting.GRAY + " / " + max);
		}
		if (instance.enchants.isOn()) {
			NBTTagList tags = stack.getItem() == Items.ENCHANTED_BOOK ? ItemEnchantedBook.getEnchantments(stack)
					: stack.getEnchantmentTagList();
			if (tags != null && tags.tagCount() > 0) {
				if (GuiScreen.isShiftKeyDown()) {
					for (int i = 0; i < tags.tagCount(); i++) {
						Enchantment e = Enchantment.getEnchantmentByID(tags.getCompoundTagAt(i).getShort("id"));
						String text = e == null ? null : ENCHANTS.get(e.getName());
						if (text != null) {
							list.add(TextFormatting.DARK_AQUA + e.getTranslatedName(tags.getCompoundTagAt(i).getShort("lvl"))
									.replace(TextFormatting.GRAY.toString(), "") + TextFormatting.DARK_GRAY + ": " + text);
						}
					}
				} else {
					list.add(TextFormatting.DARK_GRAY + "Hold Shift for enchantment info");
				}
			}
		}
		if (instance.repair.isOn() && stack.getRepairCost() > 0) {
			list.add(TextFormatting.DARK_GRAY + "Anvil cost: " + stack.getRepairCost() + " more levels");
		}
		if (instance.itemId.isOn() && !advanced) {
			ResourceLocation id = Item.REGISTRY.getNameForObject(stack.getItem());
			if (id != null) {
				list.add(TextFormatting.DARK_GRAY + id.toString());
			}
		}
	}
}
