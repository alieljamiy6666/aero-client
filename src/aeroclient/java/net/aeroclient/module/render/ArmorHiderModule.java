package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;

/**
 * Hides pieces of armor on players so you can show off your skin. It only
 * changes what you see: the armor is still worn and still protects. Mobs keep
 * their armor drawn.
 */
public class ArmorHiderModule extends Module {

	private static ArmorHiderModule instance;

	private final ModeSetting who = add(new ModeSetting("Who", "Hide armor on just you, or on every player.", "Only Me",
			"Only Me", "Everyone"));
	private final BooleanSetting helmet = add(new BooleanSetting("Helmet", "Hide helmets.", true));
	private final BooleanSetting chestplate = add(new BooleanSetting("Chestplate", "Hide chestplates.", true));
	private final BooleanSetting leggings = add(new BooleanSetting("Leggings", "Hide leggings.", true));
	private final BooleanSetting boots = add(new BooleanSetting("Boots", "Hide boots.", true));

	public ArmorHiderModule() {
		super("Armor Hider", "Hides armor pieces so your skin shows. Only you see the change.", Category.RENDER, 0);
		instance = this;
	}

	/** True if this armor slot shouldn't be drawn on this entity. */
	public static boolean hide(EntityLivingBase entity, EntityEquipmentSlot slot) {
		if (instance == null || !instance.isEnabled() || !(entity instanceof EntityPlayer)) {
			return false;
		}
		if ("Only Me".equals(instance.who.get()) && entity != instance.mc.player) {
			return false;
		}
		switch (slot) {
		case HEAD:
			return instance.helmet.isOn();
		case CHEST:
			return instance.chestplate.isOn();
		case LEGS:
			return instance.leggings.isOn();
		case FEET:
			return instance.boots.isOn();
		default:
			return false;
		}
	}
}
