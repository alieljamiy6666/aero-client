package net.aeroclient.module.pvp;

import java.util.HashMap;
import java.util.Map;

import net.aeroclient.event.ServerJoinEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.toast.Toasts;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;

/**
 * Makes totem pops easier to notice: a chat line (or pop-up) saying who
 * popped a totem and how many times, and a bigger burst of totem particles.
 * Everyone already sees totem pops; this just counts them for you.
 */
public class TotemPopModule extends Module {

	private static TotemPopModule instance;

	private final BooleanSetting chat = add(new BooleanSetting("Chat Message", "A chat line with the player and count.", true));
	private final BooleanSetting popup = add(new BooleanSetting("Pop-up", "A pop-up instead of (or as well as) chat.", false));
	private final BooleanSetting particles = add(new BooleanSetting("Extra Particles", "A bigger burst of totem particles.", true));

	private final Map<String, Integer> pops = new HashMap<>();

	public TotemPopModule() {
		super("Totem Pop Effect", "Counts totem pops and makes them easier to see.", Category.PVP, 0);
		instance = this;
		listen(ServerJoinEvent.class, e -> this.pops.clear());
	}

	/** A totem of undying was used (called by the game). */
	public static void onPop(Entity entity) {
		if (instance == null || !instance.isEnabled() || !(entity instanceof EntityPlayer)) {
			return;
		}
		instance.pop((EntityPlayer) entity);
	}

	private void pop(EntityPlayer p) {
		String name = p.getName();
		int n = this.pops.containsKey(name) ? this.pops.get(name) + 1 : 1;
		this.pops.put(name, n);
		boolean you = p == this.mc.player;
		String text = (you ? "You" : name) + " popped " + (n == 1 ? "a totem" : n + " totems");
		if (this.chat.isOn()) {
			this.mc.ingameGUI.getChatGUI().printChatMessage(new TextComponentString(
					TextFormatting.GOLD + "✦ " + TextFormatting.YELLOW + text));
		}
		if (this.popup.isOn()) {
			Toasts.info("Totem pop", text);
		}
		if (this.particles.isOn()) {
			this.mc.effectRenderer.func_191271_a(p, EnumParticleTypes.TOTEM, 30);
		}
	}
}
