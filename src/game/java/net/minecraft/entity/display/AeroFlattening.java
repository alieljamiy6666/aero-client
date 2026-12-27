package net.minecraft.entity.display;

import java.util.HashMap;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import com.google.common.base.Optional;

import net.lax1dude.eaglercraft.EagRuntime;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 16): 1.20's block names and states (as
 * in block displays' block_state) as the blocks here. Old blocks 1.13
 * renamed or split (grass_block, oak_planks, white_wool...) come from a table
 * made from the client's structure converter (assets/minecraft/aero/
 * flattening.json); the rest go by name. The 1.20 properties these blocks
 * also have (facing, axis, half...) are applied by name.
 */
public final class AeroFlattening {
	private static Map<String, Object[]> table;

	private AeroFlattening() {
	}

	private static synchronized Map<String, Object[]> table() {
		if (table == null) {
			table = new HashMap<String, Object[]>();

			try {
				String text = EagRuntime.getResourceString("/assets/minecraft/aero/flattening.json");

				if (text != null) {
					JSONObject j = new JSONObject(text);

					for (String k : j.keySet()) {
						JSONArray a = j.getJSONArray(k);
						table.put(k, new Object[] { a.getString(0), a.getJSONObject(1) });
					}
				}
			} catch (Exception e) {
				// (no table: names only)
			}
		}

		return table;
	}

	/** A 1.20 block name's entry: {1.12 name, its JSONObject of properties}, or null if it's the same here. */
	public static Object[] lookup(String name120) {
		return table().get(name120.startsWith("minecraft:") ? name120.substring(10) : name120);
	}

	/** A 1.20 block state compound {Name, Properties} as a block state here (air if unknown). */
	public static IBlockState state(NBTTagCompound tag) {
		String name = tag.getString("Name");
		String n = name.startsWith("minecraft:") ? name.substring(10) : name;
		Object[] t = table().get(n);
		Block b = Block.REGISTRY.getObject(new ResourceLocation(t != null ? (String) t[0] : n));

		if (b == null || b == Blocks.AIR && !n.equals("air") && !n.equals("cave_air") && !n.equals("void_air")) {
			return Blocks.AIR.getDefaultState();
		}

		IBlockState s = b.getDefaultState();

		if (t != null) {
			JSONObject p = (JSONObject) t[1];

			for (String k : p.keySet()) {
				s = with(s, k, p.getString(k));
			}
		}

		NBTTagCompound props = tag.getCompoundTag("Properties");

		for (String k : props.getKeySet()) {
			s = with(s, k, props.getString(k));
		}

		return s;
	}

	/**
	 * What 1.20's block display draws for a block drawn by its block entity (ENTITYBLOCK_ANIMATED) whose item 1.12
	 * can't make from the block: a bed, in the color its 1.20 name has. Null: the block's own way (chests,
	 * shulker boxes...).
	 */
	public static ItemStack animatedItem(IBlockState s, String name120) {
		if (s.getBlock() instanceof BlockBed) {
			return new ItemStack(Items.BED, 1, color(name120.replace("_bed", "")).getMetadata());
		}

		return null;
	}

	private static EnumDyeColor color(String name) {
		String n = name.equals("light_gray") ? "silver" : name;

		for (EnumDyeColor c : EnumDyeColor.values()) {
			if (c.getName().equals(n)) {
				return c;
			}
		}

		return EnumDyeColor.RED; // (1.12's "bed": the red one)
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static IBlockState with(IBlockState s, String key, String value) {
		for (IProperty p : s.getPropertyNames()) {
			if (p.getName().equals(key)) {
				Optional v = p.parseValue(value);
				return v.isPresent() ? s.withProperty(p, (Comparable) v.get()) : s;
			}
		}

		return s;
	}
}
