package net.aeroclient.module.hud;

import java.util.Map;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.theme.Theme;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;

/**
 * Shows what's in your hand: its name (in its rarity color), how worn out it
 * is, and its enchantments, without opening your inventory. Hidden when your
 * hand is empty.
 */
public class HeldItemInfoModule extends TextHudModule {

	private static final int YELLOW = 0xFFFACC15;
	private static final int MAX_ENCHANTS = 5;

	private final BooleanSetting durability = add(new BooleanSetting("Show Durability",
			"Show how many uses the item has left.", true));
	private final BooleanSetting enchants = add(new BooleanSetting("Show Enchantments",
			"List the item's enchantments.", true));

	private ItemStack shownStack = null;
	private int shownDamage = -1, shownCount = -1;
	private boolean shownDurability, shownEnchants;
	private final String[] labels = new String[2 + MAX_ENCHANTS + 1];
	private final String[] lines = new String[labels.length];
	private final int[] colors = new int[lines.length];
	private int lineCount = 0;

	public HeldItemInfoModule() {
		super("Held Item Info", "Shows the name, durability and enchantments of what you're holding.", 0,
				Anchor.BOTTOM_RIGHT, 0.008F, 0.12F);
	}

	@Override
	protected long refreshInterval() {
		return 100L;
	}

	@Override
	protected void refresh() {
		if (isPreview() || this.mc.player == null) {
			setLine(0, "", TextFormatting.AQUA + "Diamond Sword", Theme.text);
			setLine(1, "Durability: ", "1290 / 1561", Theme.success);
			setLine(2, "", "Sharpness V", Theme.textFaded);
			setLine(3, "", "Unbreaking III", Theme.textFaded);
			setLineCount(4);
			return;
		}
		ItemStack stack = this.mc.player.getHeldItemMainhand();
		if (stack == null || stack.func_190926_b()) {
			this.shownStack = null;
			setLineCount(0);
			return;
		}
		boolean dur = this.durability.isOn(), ench = this.enchants.isOn();
		int damage = stack.getItemDamage(), count = stack.func_190916_E();
		if (stack != this.shownStack || damage != this.shownDamage || count != this.shownCount
				|| dur != this.shownDurability || ench != this.shownEnchants) {
			this.shownStack = stack;
			this.shownDamage = damage;
			this.shownCount = count;
			this.shownDurability = dur;
			this.shownEnchants = ench;
			build(stack, dur, ench);
		}
		for (int i = 0; i < this.lineCount; i++) {
			setLine(i, this.labels[i], this.lines[i], this.colors[i]);
		}
		setLineCount(this.lineCount);
	}

	private void build(ItemStack stack, boolean dur, boolean ench) {
		int n = 0;
		String name = stack.getRarity().rarityColor + stack.getDisplayName();
		if (stack.func_190916_E() > 1) {
			name += TextFormatting.GRAY + " x" + stack.func_190916_E();
		}
		this.labels[n] = "";
		this.lines[n] = name;
		this.colors[n++] = Theme.text;
		if (dur && stack.isItemStackDamageable()) {
			int max = stack.getMaxDamage(), left = max - stack.getItemDamage();
			float share = max <= 0 ? 1.0F : left / (float) max;
			this.labels[n] = "Durability: ";
			this.lines[n] = left + " / " + max;
			this.colors[n++] = share > 0.5F ? Theme.success : (share > 0.2F ? YELLOW : Theme.danger);
		}
		if (ench) {
			Map<Enchantment, Integer> map = EnchantmentHelper.getEnchantments(stack);
			int shown = 0;
			for (Map.Entry<Enchantment, Integer> e : map.entrySet()) {
				if (shown == MAX_ENCHANTS) {
					this.labels[n] = "";
					this.lines[n] = "+" + (map.size() - MAX_ENCHANTS) + " more";
					this.colors[n++] = Theme.textFaded;
					break;
				}
				this.labels[n] = "";
				this.lines[n] = e.getKey().getTranslatedName(e.getValue());
				this.colors[n++] = Theme.textFaded;
				shown++;
			}
		}
		this.lineCount = n;
	}
}
