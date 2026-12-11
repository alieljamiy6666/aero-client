package net.aeroclient.module.utility;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.toast.Toasts;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;

/**
 * Warns you before your tools or armor break: a pop-up and a sound when
 * something you're holding or wearing gets low on durability. Each item
 * warns once (and again if it gets really low).
 */
public class DurabilityWarningModule extends Module {

	private static final EntityEquipmentSlot[] SLOTS = { EntityEquipmentSlot.MAINHAND, EntityEquipmentSlot.OFFHAND,
			EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET };

	private final NumberSetting percent = add(new NumberSetting("Warn At", "Warn when durability is below this (%).", 10, 1, 50, 1));
	private final BooleanSetting sound = add(new BooleanSetting("Sound", "Play a sound with the warning.", true));

	/** The warning level each item has had (1 = low, 2 = almost broken), so switching slots doesn't warn again. */
	private final java.util.Map<String, Integer> warned = new java.util.HashMap<>();

	public DurabilityWarningModule() {
		super("Durability Warning", "Warns you before your tools or armor break.", Category.UTILITY, 0);
		enabledByDefault();
		listen(TickEvent.class, e -> check());
	}

	private void check() {
		if (this.mc.player == null || this.mc.player.ticksExisted % 10 != 0) {
			return;
		}
		for (EntityEquipmentSlot slot : SLOTS) {
			ItemStack stack = this.mc.player.getItemStackFromSlot(slot);
			if (stack.func_190926_b() || !stack.isItemStackDamageable()) { // func_190926_b() = isEmpty()
				continue;
			}
			int max = stack.getMaxDamage();
			int left = max - stack.getItemDamage();
			float pct = left * 100.0F / max;
			int level = pct <= Math.max(2.0F, this.percent.getFloat() / 3.0F) ? 2 : pct <= this.percent.getFloat() ? 1 : 0;
			String key = stack.getItem().getUnlocalizedName() + "|" + stack.getDisplayName() + "|" + max;
			Integer before = this.warned.get(key);
			int was = before == null ? 0 : before.intValue();
			if (level != was) {
				if (this.warned.size() > 64) {
					this.warned.clear();
				}
				this.warned.put(key, Integer.valueOf(level));
				if (level > was) {
					warn(stack, left, level == 2);
				}
			}
		}
	}

	private void warn(ItemStack stack, int left, boolean critical) {
		String title = (critical ? "Almost broken: " : "Low durability: ") + stack.getDisplayName();
		String text = left + (left == 1 ? " use left" : " uses left") + (critical ? ". Repair or swap it now!" : ".");
		if (critical) {
			Toasts.error(title, text);
		} else {
			Toasts.info(title, text);
		}
		if (this.sound.isOn()) {
			this.mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(
					critical ? SoundEvents.ENTITY_ITEM_BREAK : SoundEvents.BLOCK_NOTE_BASS, critical ? 1.2F : 0.8F));
		}
	}
}
