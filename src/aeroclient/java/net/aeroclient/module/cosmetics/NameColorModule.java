package net.aeroclient.module.cosmetics;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.util.text.TextFormatting;

/**
 * A color for your own name in the Tab list and above your head (turn on
 * Nametags' "Show Own" to see it in third person). Rainbow makes it
 * shimmer. Only you see it.
 */
public class NameColorModule extends Module {

	private static NameColorModule instance;

	public static final String[] COLORS = { "Rainbow", "Aqua", "Gold", "Green", "Light Purple", "Red", "Yellow", "Blue" };
	private static final TextFormatting[] RAINBOW = { TextFormatting.RED, TextFormatting.GOLD, TextFormatting.YELLOW,
			TextFormatting.GREEN, TextFormatting.AQUA, TextFormatting.BLUE, TextFormatting.LIGHT_PURPLE };

	private final ModeSetting color = add(new ModeSetting("Color", "Your name's color.", "Rainbow", COLORS));

	public NameColorModule() {
		super("Name Color", "A color (or rainbow) for your own name. Only you see it.", Category.COSMETICS, 0);
		instance = this;
	}

	public static String current() {
		return instance != null && instance.isEnabled() ? instance.color.get() : null;
	}

	public static void choose(String name) {
		if (instance == null) {
			return;
		}
		if (name != null) {
			instance.color.set(name);
		}
		instance.setEnabled(name != null);
	}

	/** Your name in your color; anyone else's name unchanged. */
	public static String recolor(String plainName, String shown) {
		String c = current();
		Minecraft mc = Minecraft.getMinecraft();
		if (c == null || mc.player == null || plainName == null || !plainName.equals(mc.player.getName())) {
			return shown;
		}
		return paint(plainName, c);
	}

	/** Paints a name in a color, or a moving rainbow. */
	public static String paint(String name, String color) {
		if (!"Rainbow".equals(color)) {
			TextFormatting f;
			switch (color) {
			case "Aqua":
				f = TextFormatting.AQUA;
				break;
			case "Gold":
				f = TextFormatting.GOLD;
				break;
			case "Green":
				f = TextFormatting.GREEN;
				break;
			case "Light Purple":
				f = TextFormatting.LIGHT_PURPLE;
				break;
			case "Red":
				f = TextFormatting.RED;
				break;
			case "Yellow":
				f = TextFormatting.YELLOW;
				break;
			default:
				f = TextFormatting.BLUE;
				break;
			}
			return f + name + TextFormatting.RESET;
		}
		int shift = (int) (Minecraft.getSystemTime() / 120L);
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < name.length(); i++) {
			sb.append(RAINBOW[Math.floorMod(i - shift, RAINBOW.length)]).append(name.charAt(i));
		}
		return sb.append(TextFormatting.RESET).toString();
	}
}
