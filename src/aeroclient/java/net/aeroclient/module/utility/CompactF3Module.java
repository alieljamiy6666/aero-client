package net.aeroclient.module.utility;

import java.util.ArrayList;
import java.util.List;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;

/**
 * A shorter F3 screen with just the useful lines: FPS, position, the block
 * and chunk you're in, which way you're facing, the biome, light, and the
 * block you're looking at. The right side (computer details) can be hidden
 * too.
 */
public class CompactF3Module extends Module {

	private static CompactF3Module instance;

	private static final String[] KEEP = { "XYZ:", "Block:", "Chunk:", "Facing:", "Biome:", "Light:", "Looking at:",
			"Chunk-relative:" };

	private final BooleanSetting right = add(new BooleanSetting("Right Side", "Keep the computer details on the right.", false));
	private final BooleanSetting chunk = add(new BooleanSetting("Chunk Line", "Keep the \"Chunk:\" line.", true));

	public CompactF3Module() {
		super("Compact F3", "A shorter F3 screen with just the useful lines.", Category.UTILITY, 0);
		instance = this;
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	/** The F3 lines on the left; when on, only the useful ones. */
	public static List<String> left(List<String> vanilla) {
		if (!on()) {
			return vanilla;
		}
		List<String> out = new ArrayList<>();
		if (vanilla.size() > 1) {
			out.add(vanilla.get(1)); // "60 fps (12 chunk updates)..."
		}
		for (String s : vanilla) {
			if (s == null) {
				continue;
			}
			for (String k : KEEP) {
				if (s.startsWith(k) && (instance.chunk.isOn() || !k.equals("Chunk:"))) {
					out.add(s);
					break;
				}
			}
		}
		return out;
	}

	/** True if the vanilla help lines under the left side should be left out. */
	public static boolean hideHelp() {
		return on();
	}

	/** True if the right side should be left out. */
	public static boolean hideRight() {
		return on() && !instance.right.isOn();
	}
}
