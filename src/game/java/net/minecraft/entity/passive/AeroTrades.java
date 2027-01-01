package net.minecraft.entity.passive;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionType;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapData;
import net.minecraft.world.storage.MapDecoration;

/**
 * Aero Client (Minecraft 1.20): 1.20.1's VillagerTrades for the 13 jobs. Each level has its listings; a
 * villager reaching a level gets 2 of them, picked at random (addOffersFromItemListings). Each offer has
 * 1.20's uses, villager XP and price multiplier.
 */
public final class AeroTrades {
	/** 1.20's VillagerData.NEXT_LEVEL_XP_THRESHOLDS: XP to reach levels 2-5. */
	public static final int[] NEXT_LEVEL_XP = { 0, 10, 70, 150, 250 };

	public interface Listing {
		/** The offer, or null (like a treasure map with no structure found). */
		MerchantRecipe offer(EntityVillager villager, EaglercraftRandom rand);
	}

	private static Map<String, List<List<Listing>>> table;

	private AeroTrades() {
	}

	/** Min XP of a level (1-5). */
	public static int minXp(int level) {
		return level >= 1 && level < 5 ? NEXT_LEVEL_XP[level - 1] : 0;
	}

	/** XP that reaches the next level (0 at Master). */
	public static int maxXp(int level) {
		return level >= 1 && level < 5 ? NEXT_LEVEL_XP[level] : 0;
	}

	/** A job's listings of a level (1-5), or an empty list. */
	public static List<Listing> listings(String job, int level) {
		List<List<Listing>> levels = table().get(job);
		return levels == null || level < 1 || level > levels.size() ? new ArrayList<Listing>() : levels.get(level - 1);
	}

	public static boolean hasTrades(String job) {
		return table().containsKey(job);
	}

	/** 1.20's addOffersFromItemListings(offers, listings, 2). */
	public static void addOffers(EntityVillager v, List<MerchantRecipe> into, List<Listing> listings, int count, EaglercraftRandom rand) {
		TreeSet<Integer> picked = new TreeSet<Integer>();

		if (listings.size() > count) {
			while (picked.size() < count) {
				picked.add(Integer.valueOf(rand.nextInt(listings.size())));
			}
		} else {
			for (int i = 0; i < listings.size(); ++i) {
				picked.add(Integer.valueOf(i));
			}
		}

		for (Integer i : picked) {
			MerchantRecipe r = listings.get(i.intValue()).offer(v, rand);

			if (r != null) {
				into.add(r);
			}
		}
	}

	// ---------------------------------------------------------------- the offers

	static MerchantRecipe offer(ItemStack buy, ItemStack buyB, ItemStack sell, int maxUses, int xp, float mult) {
		MerchantRecipe r = new MerchantRecipe(buy, buyB, sell, 0, maxUses);
		r.aeroXp = xp;
		r.aeroPriceMultiplier = mult;
		return r;
	}

	/** EmeraldForItems: n of an item for an emerald. */
	static Listing buy(final ItemStack item, final int maxUses, final int xp) {
		return new Listing() {
			public MerchantRecipe offer(EntityVillager v, EaglercraftRandom rand) {
				return AeroTrades.offer(item.copy(), ItemStack.field_190927_a, new ItemStack(Items.EMERALD), maxUses, xp, 0.05F);
			}
		};
	}

	static Listing buy(Item item, int n, int maxUses, int xp) {
		return buy(new ItemStack(item, n), maxUses, xp);
	}

	static Listing buy(Block block, int n, int maxUses, int xp) {
		return buy(new ItemStack(block, n), maxUses, xp);
	}

	/** ItemsForEmeralds: emeralds for items. */
	static Listing sell(final ItemStack item, final int emeralds, final int maxUses, final int xp, final float mult) {
		return new Listing() {
			public MerchantRecipe offer(EntityVillager v, EaglercraftRandom rand) {
				return AeroTrades.offer(new ItemStack(Items.EMERALD, emeralds), ItemStack.field_190927_a, item.copy(), maxUses, xp, mult);
			}
		};
	}

	static Listing sell(ItemStack item, int emeralds, int maxUses, int xp) {
		return sell(item, emeralds, maxUses, xp, 0.05F);
	}

	static Listing sell(Item item, int emeralds, int n, int maxUses, int xp) {
		return sell(new ItemStack(item, n), emeralds, maxUses, xp, 0.05F);
	}

	static Listing sell(Item item, int emeralds, int n, int xp) {
		return sell(new ItemStack(item, n), emeralds, 12, xp, 0.05F);
	}

	static Listing sell(Block block, int emeralds, int n, int maxUses, int xp) {
		return sell(new ItemStack(block, n), emeralds, maxUses, xp, 0.05F);
	}

	/** ItemsAndEmeraldsToItems: items and emeralds for other items. */
	static Listing swap(final ItemStack from, final int emeralds, final ItemStack to, final int maxUses, final int xp) {
		return new Listing() {
			public MerchantRecipe offer(EntityVillager v, EaglercraftRandom rand) {
				return AeroTrades.offer(new ItemStack(Items.EMERALD, emeralds), from.copy(), to.copy(), maxUses, xp, 0.05F);
			}
		};
	}

	/** EnchantedItemForEmeralds: enchanted at 5-19 levels, for its cost plus the levels. */
	static Listing enchanted(final Item item, final int baseCost, final int maxUses, final int xp, final float mult) {
		return new Listing() {
			public MerchantRecipe offer(EntityVillager v, EaglercraftRandom rand) {
				int levels = 5 + rand.nextInt(15);
				ItemStack stack = EnchantmentHelper.addRandomEnchantment(rand, new ItemStack(item), levels, false);
				return AeroTrades.offer(new ItemStack(Items.EMERALD, Math.min(baseCost + levels, 64)), ItemStack.field_190927_a, stack,
						maxUses, xp, mult);
			}
		};
	}

	/** EnchantBookForEmeralds: a random tradeable enchantment (not Soul Speed or Swift Sneak) on a book. */
	static Listing book(final int xp) {
		return new Listing() {
			public MerchantRecipe offer(EntityVillager v, EaglercraftRandom rand) {
				List<Enchantment> all = new ArrayList<Enchantment>();

				for (Enchantment e : Enchantment.REGISTRY) {
					ResourceLocation id = Enchantment.REGISTRY.getNameForObject(e);
					String n = id == null ? "" : id.getResourcePath();

					if (!n.equals("soul_speed") && !n.equals("swift_sneak")) {
						all.add(e);
					}
				}

				Enchantment e = all.get(rand.nextInt(all.size()));
				int lvl = e.getMinLevel() + rand.nextInt(e.getMaxLevel() - e.getMinLevel() + 1);
				ItemStack book = ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(e, lvl));
				int cost = 2 + rand.nextInt(5 + lvl * 10) + 3 * lvl;

				if (e.isTreasureEnchantment()) {
					cost *= 2;
				}

				return AeroTrades.offer(new ItemStack(Items.EMERALD, Math.min(cost, 64)), new ItemStack(Items.BOOK), book, 12, xp, 0.2F);
			}
		};
	}

	/** SuspiciousStewForEmerald. */
	static Listing stew(final Potion effect, final int ticks, final int xp) {
		return new Listing() {
			public MerchantRecipe offer(EntityVillager v, EaglercraftRandom rand) {
				ItemStack stew = new ItemStack(net.minecraft.item.AeroItems.SUSPICIOUS_STEW);
				net.minecraft.item.ItemSuspiciousStew.addEffect(stew, effect, ticks);
				return AeroTrades.offer(new ItemStack(Items.EMERALD), ItemStack.field_190927_a, stew, 12, xp, 0.05F);
			}
		};
	}

	/** EmeraldsForVillagerTypeItem: the fisherman buys a boat of his biome's wood. */
	static Listing boat(final int maxUses, final int xp) {
		return new Listing() {
			public MerchantRecipe offer(EntityVillager v, EaglercraftRandom rand) {
				// plains, desert, jungle, savanna, snow, swamp, taiga
				Item[] boats = { Items.BOAT, Items.JUNGLE_BOAT, Items.JUNGLE_BOAT, Items.ACACIA_BOAT, Items.SPRUCE_BOAT, Items.DARK_OAK_BOAT,
						Items.SPRUCE_BOAT };
				return AeroTrades.offer(new ItemStack(boats[v.aeroType()]), ItemStack.field_190927_a, new ItemStack(Items.EMERALD), maxUses,
						xp, 0.05F);
			}
		};
	}

	/** TippedArrowForItemsAndEmeralds: 5 arrows and 2 emeralds for 5 arrows of a random brewable potion. */
	static Listing tippedArrows(final int maxUses, final int xp) {
		return new Listing() {
			public MerchantRecipe offer(EntityVillager v, EaglercraftRandom rand) {
				List<PotionType> types = new ArrayList<PotionType>();

				for (PotionType t : PotionType.REGISTRY) {
					if (!t.getEffects().isEmpty() && net.minecraft.potion.PotionHelper.aeroIsBrewable(t)) {
						types.add(t);
					}
				}

				if (types.isEmpty()) {
					return null;
				}

				ItemStack arrows = PotionUtils.addPotionToItemStack(new ItemStack(Items.TIPPED_ARROW, 5), types.get(rand.nextInt(types.size())));
				return AeroTrades.offer(new ItemStack(Items.EMERALD, 2), new ItemStack(Items.ARROW, 5), arrows, maxUses, xp, 0.05F);
			}
		};
	}

	/** DyedArmorForEmeralds: leather armor in 1-3 random dyes mixed (1.20's DyeableLeatherItem.dyeArmor). */
	static Listing dyed(final Item item, final int emeralds, final int maxUses, final int xp) {
		return new Listing() {
			public MerchantRecipe offer(EntityVillager v, EaglercraftRandom rand) {
				List<EnumDyeColor> dyes = new ArrayList<EnumDyeColor>();
				dyes.add(EnumDyeColor.byMetadata(rand.nextInt(16)));

				if (rand.nextFloat() > 0.7F) {
					dyes.add(EnumDyeColor.byMetadata(rand.nextInt(16)));
				}

				if (rand.nextFloat() > 0.8F) {
					dyes.add(EnumDyeColor.byMetadata(rand.nextInt(16)));
				}

				int[] sum = new int[3];
				int bright = 0;

				for (EnumDyeColor d : dyes) {
					float[] c = d.func_193349_f();
					int r = (int) (c[0] * 255.0F), g = (int) (c[1] * 255.0F), b = (int) (c[2] * 255.0F);
					bright += Math.max(r, Math.max(g, b));
					sum[0] += r;
					sum[1] += g;
					sum[2] += b;
				}

				int n = dyes.size();
				int r = sum[0] / n, g = sum[1] / n, b = sum[2] / n;
				float avg = (float) bright / (float) n;
				float max = (float) Math.max(r, Math.max(g, b));
				r = (int) ((float) r * avg / max);
				g = (int) ((float) g * avg / max);
				b = (int) ((float) b * avg / max);
				int color = (r << 16) + (g << 8) + b;
				ItemStack stack = new ItemStack(item);

				if (item instanceof ItemArmor) {
					((ItemArmor) item).setColor(stack, color);
				} else if (item == net.minecraft.item.AeroItems.LEATHER_HORSE_ARMOR) {
					net.minecraft.item.ItemLeatherHorseArmor.setColor(stack, color);
				}

				return AeroTrades.offer(new ItemStack(Items.EMERALD, emeralds), ItemStack.field_190927_a, stack, maxUses, xp, 0.2F);
			}
		};
	}

	/** TreasureMapForEmeralds: an explorer map to the nearest structure, or nothing. */
	static Listing map(final int emeralds, final String structure, final MapDecoration.Type icon, final int maxUses, final int xp) {
		return new Listing() {
			public MerchantRecipe offer(EntityVillager v, EaglercraftRandom rand) {
				World world = v.world;

				if (world.isRemote) {
					return null;
				}

				BlockPos pos = world.func_190528_a(structure, new BlockPos(v), true);

				if (pos == null) {
					return null;
				}

				ItemStack map = ItemMap.func_190906_a(world, (double) pos.getX(), (double) pos.getZ(), (byte) 2, true, true);
				ItemMap.func_190905_a(world, map);
				MapData.func_191094_a(map, pos, "+", icon);
				map.func_190924_f("filled_map." + structure.toLowerCase());
				return AeroTrades.offer(new ItemStack(Items.EMERALD, emeralds), new ItemStack(Items.COMPASS), map, maxUses, xp, 0.2F);
			}
		};
	}

	// ---------------------------------------------------------------- items

	static ItemStack dye(EnumDyeColor c) {
		switch (c) {
		case WHITE:
			return new ItemStack(net.minecraft.item.AeroItems.WHITE_DYE);
		case BLUE:
			return new ItemStack(net.minecraft.item.AeroItems.BLUE_DYE);
		case BLACK:
			return new ItemStack(net.minecraft.item.AeroItems.BLACK_DYE);
		case BROWN:
			return new ItemStack(net.minecraft.item.AeroItems.BROWN_DYE);
		default:
			return new ItemStack(Items.DYE, 1, c.getDyeDamage());
		}
	}

	static ItemStack n(ItemStack s, int count) {
		ItemStack c = s.copy();
		c.func_190920_e(count);
		return c;
	}

	static ItemStack item(Block b) {
		return new ItemStack(b);
	}

	static ItemStack item(Block b, int meta) {
		return new ItemStack(b, 1, meta);
	}

	static ItemStack item(Item i, int meta) {
		return new ItemStack(i, 1, meta);
	}

	@SafeVarargs
	static List<Listing> level(Listing... l) {
		List<Listing> out = new ArrayList<Listing>();

		for (Listing x : l) {
			if (x != null) {
				out.add(x);
			}
		}

		return out;
	}

	static List<List<Listing>> levels(List<Listing> a, List<Listing> b, List<Listing> c, List<Listing> d, List<Listing> e) {
		List<List<Listing>> out = new ArrayList<List<Listing>>();
		out.add(a);
		out.add(b);
		out.add(c);
		out.add(d);
		out.add(e);
		return out;
	}

	private static synchronized Map<String, List<List<Listing>>> table() {
		if (table == null) {
			table = build();
		}

		return table;
	}

	private static Map<String, List<List<Listing>>> build() {
		Map<String, List<List<Listing>>> m = new HashMap<String, List<List<Listing>>>();
		Item pumpkin = Item.getItemFromBlock(net.minecraft.block.AeroBlocks16.PUMPKIN);
		Item bell = net.minecraft.block.AeroBlocks11.BELL == null ? null : Item.getItemFromBlock(net.minecraft.block.AeroBlocks11.BELL);
		EnumDyeColor[] colors = EnumDyeColor.values();

		m.put("farmer", levels(
				level(buy(Items.WHEAT, 20, 16, 2), buy(Items.POTATO, 26, 16, 2), buy(Items.CARROT, 22, 16, 2), buy(Items.BEETROOT, 15, 16, 2),
						sell(Items.BREAD, 1, 6, 16, 1)),
				level(buy(pumpkin, 6, 12, 10), sell(Items.PUMPKIN_PIE, 1, 4, 5), sell(Items.APPLE, 1, 4, 16, 5)),
				level(sell(Items.COOKIE, 3, 18, 10), buy(Blocks.MELON_BLOCK, 4, 12, 20)),
				level(sell(Items.CAKE, 1, 1, 12, 15), stew(MobEffects.NIGHT_VISION, 100, 15), stew(MobEffects.JUMP_BOOST, 160, 15),
						stew(MobEffects.WEAKNESS, 140, 15), stew(MobEffects.BLINDNESS, 120, 15), stew(MobEffects.POISON, 280, 15),
						stew(MobEffects.SATURATION, 7, 15)),
				level(sell(Items.GOLDEN_CARROT, 3, 3, 30), sell(Items.SPECKLED_MELON, 4, 3, 30))));

		m.put("fisherman", levels(
				level(buy(Items.STRING, 20, 16, 2), buy(Items.COAL, 10, 16, 2),
						swap(new ItemStack(Items.FISH, 6, 0), 1, new ItemStack(Items.COOKED_FISH, 6, 0), 16, 1),
						sell(net.minecraft.item.AeroItems.COD_BUCKET, 3, 1, 16, 1)),
				level(buy(new ItemStack(Items.FISH, 15, 0), 16, 10),
						swap(new ItemStack(Items.FISH, 6, 1), 1, new ItemStack(Items.COOKED_FISH, 6, 1), 16, 5),
						sell(Item.getItemFromBlock(net.minecraft.block.AeroBlocks.CAMPFIRE), 2, 1, 5)),
				level(buy(new ItemStack(Items.FISH, 13, 1), 16, 20), enchanted(Items.FISHING_ROD, 3, 3, 10, 0.2F)),
				level(buy(new ItemStack(Items.FISH, 6, 2), 12, 30)),
				level(buy(new ItemStack(Items.FISH, 4, 3), 12, 30), boat(12, 30))));

		List<Listing> sh2 = level(buy(n(dye(EnumDyeColor.WHITE), 12), 16, 10),
				buy(n(dye(EnumDyeColor.GRAY), 12), 16, 10), buy(n(dye(EnumDyeColor.BLACK), 12), 16, 10),
				buy(n(dye(EnumDyeColor.LIGHT_BLUE), 12), 16, 10), buy(n(dye(EnumDyeColor.LIME), 12), 16, 10));
		List<Listing> sh3 = level(buy(n(dye(EnumDyeColor.YELLOW), 12), 16, 20), buy(n(dye(EnumDyeColor.SILVER), 12), 16, 20),
				buy(n(dye(EnumDyeColor.ORANGE), 12), 16, 20), buy(n(dye(EnumDyeColor.RED), 12), 16, 20),
				buy(n(dye(EnumDyeColor.PINK), 12), 16, 20));
		List<Listing> sh4 = level(buy(n(dye(EnumDyeColor.BROWN), 12), 16, 30), buy(n(dye(EnumDyeColor.PURPLE), 12), 16, 30),
				buy(n(dye(EnumDyeColor.BLUE), 12), 16, 30), buy(n(dye(EnumDyeColor.GREEN), 12), 16, 30),
				buy(n(dye(EnumDyeColor.MAGENTA), 12), 16, 30), buy(n(dye(EnumDyeColor.CYAN), 12), 16, 30));

		for (EnumDyeColor c : colors) {
			sh2.add(sell(new ItemStack(Blocks.WOOL, 1, c.getMetadata()), 1, 16, 5));
		}

		for (EnumDyeColor c : colors) {
			sh2.add(sell(new ItemStack(Blocks.CARPET, 4, c.getMetadata()), 1, 16, 5));
		}

		for (EnumDyeColor c : colors) {
			sh3.add(sell(new ItemStack(Items.BED, 1, c.getMetadata()), 3, 12, 10));
		}

		for (EnumDyeColor c : colors) {
			sh4.add(sell(new ItemStack(Items.BANNER, 1, c.getDyeDamage()), 3, 12, 15));
		}

		m.put("shepherd", levels(
				level(buy(new ItemStack(Blocks.WOOL, 18, EnumDyeColor.WHITE.getMetadata()), 16, 2),
						buy(new ItemStack(Blocks.WOOL, 18, EnumDyeColor.BROWN.getMetadata()), 16, 2),
						buy(new ItemStack(Blocks.WOOL, 18, EnumDyeColor.BLACK.getMetadata()), 16, 2),
						buy(new ItemStack(Blocks.WOOL, 18, EnumDyeColor.GRAY.getMetadata()), 16, 2), sell(Items.SHEARS, 2, 1, 1)),
				sh2, sh3, sh4, level(sell(Items.PAINTING, 2, 3, 30))));

		m.put("fletcher", levels(
				level(buy(Items.STICK, 32, 16, 2), sell(Items.ARROW, 1, 16, 1), swap(new ItemStack(Blocks.GRAVEL, 10), 1, new ItemStack(Items.FLINT, 10), 12, 1)),
				level(buy(Items.FLINT, 26, 12, 10), sell(Items.BOW, 2, 1, 5)),
				level(buy(Items.STRING, 14, 16, 20), sell(net.minecraft.item.AeroItems.CROSSBOW, 3, 1, 10)),
				level(buy(Items.FEATHER, 24, 16, 30), enchanted(Items.BOW, 2, 3, 15, 0.05F)),
				level(buy(Blocks.TRIPWIRE_HOOK, 8, 12, 30), enchanted(net.minecraft.item.AeroItems.CROSSBOW, 3, 3, 15, 0.05F), tippedArrows(12, 30))));

		m.put("librarian", levels(
				level(buy(Items.PAPER, 24, 16, 2), book(1), sell(Blocks.BOOKSHELF, 9, 1, 12, 1)),
				level(buy(Items.BOOK, 4, 12, 10), book(5), sell(Item.getItemFromBlock(net.minecraft.block.AeroBlocks.LANTERN), 1, 1, 5)),
				level(buy(new ItemStack(Items.DYE, 5, EnumDyeColor.BLACK.getDyeDamage()), 12, 20), book(10), sell(Blocks.GLASS, 1, 4, 12, 10)),
				level(buy(Items.WRITABLE_BOOK, 2, 12, 30), book(15), sell(Items.CLOCK, 5, 1, 15), sell(Items.COMPASS, 4, 1, 15)),
				level(sell(Items.NAME_TAG, 20, 1, 30))));

		List<Listing> ca4 = level(sell(Items.ITEM_FRAME, 7, 1, 15));

		for (EnumDyeColor c : colors) {
			ca4.add(sell(new ItemStack(Items.BANNER, 1, c.getDyeDamage()), 3, 12, 15));
		}

		m.put("cartographer", levels(
				level(buy(Items.PAPER, 24, 16, 2), sell(Items.MAP, 7, 1, 1)),
				level(buy(Blocks.GLASS_PANE, 11, 16, 10), map(13, "Monument", MapDecoration.Type.MONUMENT, 12, 5)),
				level(buy(Items.COMPASS, 1, 12, 20), map(14, "Mansion", MapDecoration.Type.MANSION, 12, 10)),
				ca4,
				level(sell(net.minecraft.item.AeroItems.GLOBE_BANNER_PATTERN, 8, 1, 30))));

		m.put("cleric", levels(
				level(buy(Items.ROTTEN_FLESH, 32, 16, 2), sell(Items.REDSTONE, 1, 2, 1)),
				level(buy(Items.GOLD_INGOT, 3, 12, 10), sell(new ItemStack(Items.DYE, 1, EnumDyeColor.BLUE.getDyeDamage()), 1, 12, 5)),
				level(buy(Items.RABBIT_FOOT, 2, 12, 20), sell(Blocks.GLOWSTONE, 4, 1, 12, 10)),
				level(buy(net.minecraft.item.AeroItems.SCUTE, 4, 12, 30), buy(Items.GLASS_BOTTLE, 9, 12, 30), sell(Items.ENDER_PEARL, 5, 1, 15)),
				level(buy(Items.NETHER_WART, 22, 12, 30), sell(Items.EXPERIENCE_BOTTLE, 3, 1, 30))));

		m.put("armorer", levels(
				level(buy(Items.COAL, 15, 16, 2), sell(new ItemStack(Items.IRON_LEGGINGS), 7, 12, 1, 0.2F),
						sell(new ItemStack(Items.IRON_BOOTS), 4, 12, 1, 0.2F), sell(new ItemStack(Items.IRON_HELMET), 5, 12, 1, 0.2F),
						sell(new ItemStack(Items.IRON_CHESTPLATE), 9, 12, 1, 0.2F)),
				level(buy(Items.IRON_INGOT, 4, 12, 10), bell == null ? null : sell(new ItemStack(bell), 36, 12, 5, 0.2F),
						sell(new ItemStack(Items.CHAINMAIL_BOOTS), 1, 12, 5, 0.2F), sell(new ItemStack(Items.CHAINMAIL_LEGGINGS), 3, 12, 5, 0.2F)),
				level(buy(Items.LAVA_BUCKET, 1, 12, 20), buy(Items.DIAMOND, 1, 12, 20), sell(new ItemStack(Items.CHAINMAIL_HELMET), 1, 12, 10, 0.2F),
						sell(new ItemStack(Items.CHAINMAIL_CHESTPLATE), 4, 12, 10, 0.2F), sell(new ItemStack(Items.SHIELD), 5, 12, 10, 0.2F)),
				level(enchanted(Items.DIAMOND_LEGGINGS, 14, 3, 15, 0.2F), enchanted(Items.DIAMOND_BOOTS, 8, 3, 15, 0.2F)),
				level(enchanted(Items.DIAMOND_HELMET, 8, 3, 30, 0.2F), enchanted(Items.DIAMOND_CHESTPLATE, 16, 3, 30, 0.2F))));

		m.put("weaponsmith", levels(
				level(buy(Items.COAL, 15, 16, 2), sell(new ItemStack(Items.IRON_AXE), 3, 12, 1, 0.2F), enchanted(Items.IRON_SWORD, 2, 3, 1, 0.05F)),
				level(buy(Items.IRON_INGOT, 4, 12, 10), bell == null ? null : sell(new ItemStack(bell), 36, 12, 5, 0.2F)),
				level(buy(Items.FLINT, 24, 12, 20)),
				level(buy(Items.DIAMOND, 1, 12, 30), enchanted(Items.DIAMOND_AXE, 12, 3, 15, 0.2F)),
				level(enchanted(Items.DIAMOND_SWORD, 8, 3, 30, 0.2F))));

		m.put("toolsmith", levels(
				level(buy(Items.COAL, 15, 16, 2), sell(new ItemStack(Items.STONE_AXE), 1, 12, 1, 0.2F),
						sell(new ItemStack(Items.STONE_SHOVEL), 1, 12, 1, 0.2F), sell(new ItemStack(Items.STONE_PICKAXE), 1, 12, 1, 0.2F),
						sell(new ItemStack(Items.STONE_HOE), 1, 12, 1, 0.2F)),
				level(buy(Items.IRON_INGOT, 4, 12, 10), bell == null ? null : sell(new ItemStack(bell), 36, 12, 5, 0.2F)),
				level(buy(Items.FLINT, 30, 12, 20), enchanted(Items.IRON_AXE, 1, 3, 10, 0.2F), enchanted(Items.IRON_SHOVEL, 2, 3, 10, 0.2F),
						enchanted(Items.IRON_PICKAXE, 3, 3, 10, 0.2F), sell(new ItemStack(Items.DIAMOND_HOE), 4, 3, 10, 0.2F)),
				level(buy(Items.DIAMOND, 1, 12, 30), enchanted(Items.DIAMOND_AXE, 12, 3, 15, 0.2F), enchanted(Items.DIAMOND_SHOVEL, 5, 3, 15, 0.2F)),
				level(enchanted(Items.DIAMOND_PICKAXE, 13, 3, 30, 0.2F))));

		m.put("butcher", levels(
				level(buy(Items.CHICKEN, 14, 16, 2), buy(Items.PORKCHOP, 7, 16, 2), buy(Items.RABBIT, 4, 16, 2), sell(Items.RABBIT_STEW, 1, 1, 1)),
				level(buy(Items.COAL, 15, 16, 2), sell(Items.COOKED_PORKCHOP, 1, 5, 16, 5), sell(Items.COOKED_CHICKEN, 1, 8, 16, 5)),
				level(buy(Items.MUTTON, 7, 16, 20), buy(Items.BEEF, 10, 16, 20)),
				level(buy(net.minecraft.block.AeroOceanBlocks.DRIED_KELP_BLOCK, 10, 12, 30)),
				level(buy(net.minecraft.item.AeroItems.SWEET_BERRIES, 10, 12, 30))));

		m.put("leatherworker", levels(
				level(buy(Items.LEATHER, 6, 16, 2), dyed(Items.LEATHER_LEGGINGS, 3, 12, 1), dyed(Items.LEATHER_CHESTPLATE, 7, 12, 1)),
				level(buy(Items.FLINT, 26, 12, 10), dyed(Items.LEATHER_HELMET, 5, 12, 5), dyed(Items.LEATHER_BOOTS, 4, 12, 5)),
				level(buy(Items.RABBIT_HIDE, 9, 12, 20), dyed(Items.LEATHER_CHESTPLATE, 7, 12, 10)),
				level(buy(net.minecraft.item.AeroItems.SCUTE, 4, 12, 30),
						net.minecraft.item.AeroItems.LEATHER_HORSE_ARMOR == null ? null : dyed(net.minecraft.item.AeroItems.LEATHER_HORSE_ARMOR, 6, 12, 15)),
				level(sell(Items.SADDLE, 6, 1, 12, 30), dyed(Items.LEATHER_HELMET, 5, 12, 30))));

		Block[] glazed = { Blocks.WHITE_GLAZED_TERRACOTTA, Blocks.ORANGE_GLAZED_TERRACOTTA, Blocks.MAGENTA_GLAZED_TERRACOTTA,
				Blocks.LIGHT_BLUE_GLAZED_TERRACOTTA, Blocks.YELLOW_GLAZED_TERRACOTTA, Blocks.LIME_GLAZED_TERRACOTTA,
				Blocks.PINK_GLAZED_TERRACOTTA, Blocks.GRAY_GLAZED_TERRACOTTA, Blocks.SILVER_GLAZED_TERRACOTTA, Blocks.CYAN_GLAZED_TERRACOTTA,
				Blocks.PURPLE_GLAZED_TERRACOTTA, Blocks.BLUE_GLAZED_TERRACOTTA, Blocks.BROWN_GLAZED_TERRACOTTA, Blocks.GREEN_GLAZED_TERRACOTTA,
				Blocks.RED_GLAZED_TERRACOTTA, Blocks.BLACK_GLAZED_TERRACOTTA };
		List<Listing> ma4 = level(buy(Items.QUARTZ, 12, 12, 30));

		for (EnumDyeColor c : colors) {
			ma4.add(sell(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, c.getMetadata()), 1, 12, 15));
		}

		for (EnumDyeColor c : colors) {
			ma4.add(sell(new ItemStack(glazed[c.getMetadata()]), 1, 12, 15));
		}

		m.put("mason", levels(
				level(buy(Items.CLAY_BALL, 10, 16, 2), sell(Items.BRICK, 1, 10, 16, 1)),
				level(buy(new ItemStack(Blocks.STONE, 20, 0), 16, 10), sell(new ItemStack(Blocks.STONEBRICK, 4, 3), 1, 16, 5)),
				level(buy(new ItemStack(Blocks.STONE, 16, 1), 16, 20), buy(new ItemStack(Blocks.STONE, 16, 5), 16, 20),
						buy(new ItemStack(Blocks.STONE, 16, 3), 16, 20),
						net.minecraft.block.AeroBlocks11b.DRIPSTONE_BLOCK == null ? null
								: sell(new ItemStack(net.minecraft.block.AeroBlocks11b.DRIPSTONE_BLOCK, 4), 1, 16, 10),
						sell(new ItemStack(Blocks.STONE, 4, 6), 1, 16, 10), sell(new ItemStack(Blocks.STONE, 4, 4), 1, 16, 10),
						sell(new ItemStack(Blocks.STONE, 4, 2), 1, 16, 10)),
				ma4,
				level(sell(new ItemStack(Blocks.QUARTZ_BLOCK, 1, 2), 1, 12, 30), sell(new ItemStack(Blocks.QUARTZ_BLOCK, 1, 0), 1, 12, 30))));

		return m;
	}
}
