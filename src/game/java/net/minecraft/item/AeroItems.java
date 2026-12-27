package net.minecraft.item;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client: registers the Netherite items and the item forms of the
 * Minecraft 26.3 blocks. New plain items use IDs 454-466 (right after
 * vanilla's last item, 453). Block items share their block's ID (512+).
 */
public final class AeroItems {

	public static final int FIRST_ITEM_ID = 454;
	/** Minecraft 1.20 batch 16: 1.14's leather horse armor (item 2059). */
	public static Item LEATHER_HORSE_ARMOR;
	public static final int LAST_ITEM_ID = 511;

	/** Minecraft 1.20 batch 2 (items 508-511). */
	public static Item NETHERITE_UPGRADE_TEMPLATE, RAW_COPPER, COPPER_INGOT, AMETHYST_SHARD;
	/**
	 * Minecraft 1.20 batch 3. Items 454-511 are all used, so these take 2000+
	 * (below vanilla's records at 2256, and far above every block ID).
	 */
	public static Item HONEYCOMB, HONEY_BOTTLE, SPYGLASS;
	/** Minecraft 1.20's separate dyes (items 2003-2006). */
	public static ItemAeroDye BLUE_DYE, WHITE_DYE, BLACK_DYE, BROWN_DYE;
	/** Minecraft 1.20: the glow squid's glow ink sac (item 2007): makes sign text glow. */
	public static Item GLOW_INK_SAC;
	/** Minecraft 1.20 batch 5: the glow item frame (2008) and the bamboo rafts (2009, 2010). */
	public static Item GLOW_ITEM_FRAME, BAMBOO_RAFT, BAMBOO_CHEST_RAFT;
	/** Minecraft 1.20 batch 6 (items 2011-2017). */
	public static Item CROSSBOW, GLOW_BERRIES, MUSIC_DISC_PIGSTEP, PIGLIN_BANNER_PATTERN, WARPED_FUNGUS_ON_A_STICK;
	/** Batch 8: the Relic disc, axolotl and tropical fish buckets. */
	public static Item MUSIC_DISC_RELIC, AXOLOTL_BUCKET, TROPICAL_FISH_BUCKET, COD_BUCKET, SALMON_BUCKET, PUFFERFISH_BUCKET, TRIDENT,
			NAUTILUS_SHELL, DRIED_KELP, TADPOLE_BUCKET;
	public static Item MANGROVE_BOAT, CHERRY_BOAT;
	/** Batch 10 (part 2): turtles, dolphins, the conduit (2039-2043). */
	public static Item TURTLE_HELMET, SCUTE, HEART_OF_THE_SEA;
	/** Batch 10 (part 3): suspicious stew (2042), found in shipwrecks. */
	public static Item SUSPICIOUS_STEW;
	/** Batch 11 (part 1): raw iron (2043), raw gold (2044), sweet berries (2045). */
	public static Item RAW_IRON, RAW_GOLD, SWEET_BERRIES;
	/** Batch 11 (part 1): banner patterns (2046-2050) for the loom. */
	/** Batch 11 (part 2): the powder snow bucket (2051) and goat horn (2052). */
	public static Item POWDER_SNOW_BUCKET, GOAT_HORN;
	public static Item ECHO_SHARD, RECOVERY_COMPASS, DISC_FRAGMENT_5, MUSIC_DISC_5, MUSIC_DISC_OTHERSIDE;
	public static Item DEBUG_STICK;
	public static Item PHANTOM_MEMBRANE;
	public static Item FLOWER_BANNER_PATTERN, CREEPER_BANNER_PATTERN, SKULL_BANNER_PATTERN, MOJANG_BANNER_PATTERN,
			GLOBE_BANNER_PATTERN;
	/** Batch 10: the chest boats, by EntityBoat.Type ordinal (oak to dark oak, mangrove, cherry). */
	public static final Item[] CHEST_BOATS = new Item[8];

	/** The 20 pottery sherds of Minecraft 1.20 (item "<name>_pottery_sherd"), in ID order from 470. */
	public static final String[] SHERDS = { "angler", "archer", "arms_up", "blade", "brewer", "burn", "danger",
			"explorer", "friend", "heart", "heartbreak", "howl", "miner", "mourner", "plenty", "prize", "sheaf",
			"shelter", "skull", "snort" };
	private static final Map<String, Item> SHERD_ITEMS = new HashMap<String, Item>();
	private static final Map<Item, String> SHERD_NAMES = new HashMap<Item, String>();

	private static final Set<Item> FIREPROOF = new HashSet<Item>();
	private static final Map<Item, Item> DIAMOND_TO_NETHERITE = new HashMap<Item, Item>();
	private static final Set<Item> CUSTOM = new HashSet<Item>();

	private AeroItems() {
	}

	/** Called at the end of {@link Item#registerItems()}. */
	static void registerItems() {
		// ---- Block items ----
		Item.registerItemBlock(AeroBlocks.ANCIENT_DEBRIS);
		Item.registerItemBlock(AeroBlocks.NETHERITE_BLOCK);
		Item.registerItemBlock(AeroBlocks.POPLAR_LOG);
		Item.registerItemBlock(AeroBlocks.STRIPPED_POPLAR_LOG);
		Item.registerItemBlock(AeroBlocks.POPLAR_PLANKS);
		Item.registerItemBlock(AeroBlocks.POPLAR_STAIRS);
		Item.registerItemBlock(AeroBlocks.POPLAR_SLAB, (new ItemSlab(AeroBlocks.POPLAR_SLAB, AeroBlocks.POPLAR_SLAB,
				AeroBlocks.DOUBLE_POPLAR_SLAB)).setUnlocalizedName("poplarSlab"));
		Item.registerItemBlock(AeroBlocks.POPLAR_FENCE);
		Item.registerItemBlock(AeroBlocks.POPLAR_FENCE_GATE);
		Item.registerItemBlock(AeroBlocks.POPLAR_TRAPDOOR);
		Item.registerItemBlock(AeroBlocks.POPLAR_BUTTON);
		Item.registerItemBlock(AeroBlocks.POPLAR_PRESSURE_PLATE);
		Item.registerItemBlock(AeroBlocks.POPLAR_SAPLING);
		Item.registerItemBlock(AeroBlocks.RED_POPLAR_LEAVES);
		Item.registerItemBlock(AeroBlocks.ORANGE_POPLAR_LEAVES);
		Item.registerItemBlock(AeroBlocks.YELLOW_POPLAR_LEAVES);
		Item.registerItemBlock(AeroBlocks.RED_SHRUB);
		Item.registerItemBlock(AeroBlocks.SHELF_MUSHROOM);
		Item.registerItemBlock(AeroBlocks.CUSHION, (new ItemCloth(AeroBlocks.CUSHION)).setUnlocalizedName("cushion"));

		for (int i = 0; i < 16; ++i) {
			Item.registerItemBlock(AeroBlocks.WOOL_STAIRS[i]);
		}

		for (int i = 0; i < 16; ++i) {
			Item.registerItemBlock(AeroBlocks.CONCRETE_STAIRS[i]);
		}

		Item.registerItemBlock(AeroBlocks.WOOL_SLAB, (new ItemSlab(AeroBlocks.WOOL_SLAB, AeroBlocks.WOOL_SLAB,
				AeroBlocks.DOUBLE_WOOL_SLAB)).setUnlocalizedName("woolSlab"));
		Item.registerItemBlock(AeroBlocks.WOOL_SLAB2, (new ItemSlab(AeroBlocks.WOOL_SLAB2, AeroBlocks.WOOL_SLAB2,
				AeroBlocks.DOUBLE_WOOL_SLAB2)).setUnlocalizedName("woolSlab"));
		Item.registerItemBlock(AeroBlocks.CONCRETE_SLAB, (new ItemSlab(AeroBlocks.CONCRETE_SLAB,
				AeroBlocks.CONCRETE_SLAB, AeroBlocks.DOUBLE_CONCRETE_SLAB)).setUnlocalizedName("concreteSlab"));
		Item.registerItemBlock(AeroBlocks.CONCRETE_SLAB2, (new ItemSlab(AeroBlocks.CONCRETE_SLAB2,
				AeroBlocks.CONCRETE_SLAB2, AeroBlocks.DOUBLE_CONCRETE_SLAB2)).setUnlocalizedName("concreteSlab"));

		// ---- Netherite (IDs 454-464) ----
		Item.registerItem(454, "netherite_ingot",
				(new Item()).setUnlocalizedName("netheriteIngot").setCreativeTab(CreativeTabs.MATERIALS));
		Item.registerItem(455, "netherite_scrap",
				(new Item()).setUnlocalizedName("netheriteScrap").setCreativeTab(CreativeTabs.MATERIALS));
		Item.registerItem(456, "netherite_sword",
				(new ItemSword(Item.ToolMaterial.NETHERITE)).setUnlocalizedName("swordNetherite"));
		Item.registerItem(457, "netherite_shovel",
				(new ItemSpade(Item.ToolMaterial.NETHERITE)).setUnlocalizedName("shovelNetherite"));
		Item.registerItem(458, "netherite_pickaxe",
				(new ItemPickaxe(Item.ToolMaterial.NETHERITE)).setUnlocalizedName("pickaxeNetherite"));
		Item.registerItem(459, "netherite_axe",
				(new ItemAxe(Item.ToolMaterial.NETHERITE)).setUnlocalizedName("hatchetNetherite"));
		Item.registerItem(460, "netherite_hoe",
				(new ItemHoe(Item.ToolMaterial.NETHERITE)).setUnlocalizedName("hoeNetherite"));
		Item.registerItem(461, "netherite_helmet",
				(new ItemArmor(ItemArmor.ArmorMaterial.NETHERITE, 3, EntityEquipmentSlot.HEAD))
						.setUnlocalizedName("helmetNetherite"));
		Item.registerItem(462, "netherite_chestplate",
				(new ItemArmor(ItemArmor.ArmorMaterial.NETHERITE, 3, EntityEquipmentSlot.CHEST))
						.setUnlocalizedName("chestplateNetherite"));
		Item.registerItem(463, "netherite_leggings",
				(new ItemArmor(ItemArmor.ArmorMaterial.NETHERITE, 3, EntityEquipmentSlot.LEGS))
						.setUnlocalizedName("leggingsNetherite"));
		Item.registerItem(464, "netherite_boots",
				(new ItemArmor(ItemArmor.ArmorMaterial.NETHERITE, 3, EntityEquipmentSlot.FEET))
						.setUnlocalizedName("bootsNetherite"));

		// ---- 26.3 items (IDs 465-466) ----
		ItemDoor poplarDoor = (ItemDoor) (new ItemDoor(AeroBlocks.POPLAR_DOOR)).setUnlocalizedName("doorPoplar");
		Item.registerItem(465, "poplar_door", poplarDoor);
		AeroBlocks.POPLAR_DOOR.setDoorItem(poplarDoor);
		Item.registerItem(466, "straw_bed", (new ItemStrawBed()).setUnlocalizedName("strawBed"));

		// ---- Poplar wood + Minecraft 1.20 Cherry and Bamboo ----
		Item.registerItemBlock(AeroBlocks.POPLAR_WOOD);
		Item.registerItemBlock(AeroBlocks.STRIPPED_POPLAR_WOOD);
		Item.registerItemBlock(AeroBlocks.PINK_PETALS);
		int doorId = 467;
		for (AeroBlocks.WoodSet set : new AeroBlocks.WoodSet[] { AeroBlocks.CHERRY, AeroBlocks.BAMBOO }) {
			for (Block block : set.itemBlocks()) {
				Item.registerItemBlock(block);
			}
			Item.registerItemBlock(set.slab, (new ItemSlab(set.slab, set.slab, set.doubleSlab))
					.setUnlocalizedName(set.slab.getUnlocalizedName().substring(5)));
			if (set.mosaicSlab != null) {
				Item.registerItemBlock(set.mosaicSlab, (new ItemSlab(set.mosaicSlab, set.mosaicSlab,
						set.doubleMosaicSlab)).setUnlocalizedName(set.mosaicSlab.getUnlocalizedName().substring(5)));
			}
			String door = set.name + "_door";
			ItemDoor item = (ItemDoor) (new ItemDoor(set.door))
					.setUnlocalizedName(set.door.getUnlocalizedName().substring(5));
			Item.registerItem(doorId++, door, item);
			set.door.setDoorItem(item);
		}

		// ---- Minecraft 1.20 archaeology (items 469-491) ----
		Item.registerItemBlock(AeroBlocks.SUSPICIOUS_SAND);
		Item.registerItemBlock(AeroBlocks.SUSPICIOUS_GRAVEL);
		Item.registerItemBlock(AeroBlocks.DECORATED_POT,
				(new ItemDecoratedPot(AeroBlocks.DECORATED_POT)).setUnlocalizedName("decoratedPot"));
		Item.registerItemBlock(AeroBlocks.TORCHFLOWER);
		Item.registerItemBlock(AeroBlocks.PITCHER_PLANT);
		Item.registerItemBlock(AeroBlocks.CHISELED_BOOKSHELF);
		for (int i = 0; i < AeroBlocks.HANGING_SIGNS.length; ++i) {
			Item.registerItemBlock(AeroBlocks.HANGING_SIGNS[i],
					(new ItemHangingSign(AeroBlocks.HANGING_SIGNS[i], AeroBlocks.WALL_HANGING_SIGNS[i]))
							.setMaxStackSize(16).setCreativeTab(CreativeTabs.DECORATIONS));
		}
		Item.registerItemBlock(AeroBlocks.BAMBOO_STALK, (new ItemBamboo(AeroBlocks.BAMBOO_STALK)).setUnlocalizedName("bamboo"));
		// Minecraft 1.20 batch 7: the signs of the other woods, glow lichen, dripleaves, respawn anchor
		for (int i = 0; i < net.minecraft.block.AeroWoodSigns.WOODS.length; ++i) {
			Item.registerItemBlock(net.minecraft.block.AeroWoodSigns.STANDING[i],
					(new ItemSign(net.minecraft.block.AeroWoodSigns.STANDING[i], net.minecraft.block.AeroWoodSigns.WALL[i]))
							.setUnlocalizedName("sign." + net.minecraft.block.AeroWoodSigns.WOODS[i]));
		}
		Item.registerItemBlock(net.minecraft.block.BlockGlowLichen.BLOCKS[0],
				(new ItemGlowLichen(net.minecraft.block.BlockGlowLichen.BLOCKS[0])).setUnlocalizedName("glowLichen"));
		Item.registerItemBlock(net.minecraft.block.BlockDripleaf.BIG_DRIPLEAF);
		Item.registerItemBlock(net.minecraft.block.BlockDripleaf.SMALL_DRIPLEAF);
		Item.registerItemBlock(net.minecraft.block.AeroBlocks120c.RESPAWN_ANCHOR);
		Item.registerItemBlock(net.minecraft.block.AeroBlocks120c.INFESTED_DEEPSLATE);
		Item.registerItemBlock(net.minecraft.block.AeroBlocks120c.REINFORCED_DEEPSLATE);
		Item.registerItem(469, "brush", (new ItemBrush()).setUnlocalizedName("brush"));
		SHERD_ITEMS.clear();
		for (int i = 0; i < SHERDS.length; ++i) {
			Item sherd = (new Item()).setUnlocalizedName("potterySherd." + SHERDS[i])
					.setCreativeTab(CreativeTabs.MATERIALS);
			Item.registerItem(470 + i, SHERDS[i] + "_pottery_sherd", sherd);
			SHERD_ITEMS.put(SHERDS[i], sherd);
		}
		Item.registerItem(490, "torchflower_seeds", (new ItemSeeds(AeroBlocks.TORCHFLOWER_CROP, Blocks.FARMLAND))
				.setUnlocalizedName("torchflowerSeeds"));
		Item.registerItem(491, "pitcher_pod",
				(new ItemSeeds(AeroBlocks.PITCHER_CROP, Blocks.FARMLAND)).setUnlocalizedName("pitcherPod"));

		// ---- Minecraft 1.20 armor trims (items 492-507) ----
		for (int i = 0; i < AeroTrims.PATTERNS.length; ++i) {
			String p = AeroTrims.PATTERNS[i];
			Item.registerItem(492 + i, p + "_armor_trim_smithing_template",
					(new ItemSmithingTemplate(p)).setUnlocalizedName("smithingTemplate"));
		}
		for (Item item : Item.REGISTRY) {
			if (item instanceof ItemArmor) {
				item.addPropertyOverride(new ResourceLocation("trim_type"), AeroTrims.TRIM_TYPE);
			}
		}

		// ---- Minecraft 1.20: smithing, copper, amethyst (items 508-511 + blocks 644-691) ----
		NETHERITE_UPGRADE_TEMPLATE = (new ItemSmithingTemplate(null)).setUnlocalizedName("smithingTemplate");
		Item.registerItem(508, "netherite_upgrade_smithing_template", NETHERITE_UPGRADE_TEMPLATE);
		RAW_COPPER = (new Item()).setUnlocalizedName("rawCopper").setCreativeTab(CreativeTabs.MATERIALS);
		Item.registerItem(509, "raw_copper", RAW_COPPER);
		COPPER_INGOT = (new Item()).setUnlocalizedName("copperIngot").setCreativeTab(CreativeTabs.MATERIALS);
		Item.registerItem(510, "copper_ingot", COPPER_INGOT);
		AMETHYST_SHARD = (new Item()).setUnlocalizedName("amethystShard").setCreativeTab(CreativeTabs.MATERIALS);
		Item.registerItem(511, "amethyst_shard", AMETHYST_SHARD);

		for (Block block : AeroBlocks.ITEM_BLOCKS_120B) {
			Block dbl = AeroBlocks.SLAB_DOUBLES.get(block);

			if (dbl != null) {
				net.minecraft.block.BlockSlab half = (net.minecraft.block.BlockSlab) block;
				Item.registerItemBlock(half, (new ItemSlab(half, half, (net.minecraft.block.BlockSlab) dbl))
						.setUnlocalizedName(half.getUnlocalizedName().substring(5)));
			} else {
				Item.registerItemBlock(block);
			}
		}

		// ---- Minecraft 1.20 batch 16: the plain shulker box's and the light's items ----
		Item.registerItemBlock(net.minecraft.block.AeroBlocks16.SHULKER_BOX,
				new ItemShulkerBox(net.minecraft.block.AeroBlocks16.SHULKER_BOX));
		Item.registerItemBlock(net.minecraft.block.AeroBlocks16.LIGHT,
				new net.minecraft.block.AeroBlocks16.ItemLight(net.minecraft.block.AeroBlocks16.LIGHT));

		// ---- Minecraft 1.20 batch 3: honey and the spyglass (items 2000-2002) ----
		HONEYCOMB = (new ItemHoneycomb()).setUnlocalizedName("honeycomb");
		Item.registerItem(2000, "honeycomb", HONEYCOMB);
		HONEY_BOTTLE = (new ItemHoneyBottle()).setUnlocalizedName("honeyBottle").setContainerItem(Items.GLASS_BOTTLE);
		Item.registerItem(2001, "honey_bottle", HONEY_BOTTLE);
		SPYGLASS = (new ItemSpyglass()).setUnlocalizedName("spyglass");
		Item.registerItem(2002, "spyglass", SPYGLASS);
		BLUE_DYE = dye(2003, "blue_dye", EnumDyeColor.BLUE);
		WHITE_DYE = dye(2004, "white_dye", EnumDyeColor.WHITE);
		BLACK_DYE = dye(2005, "black_dye", EnumDyeColor.BLACK);
		BROWN_DYE = dye(2006, "brown_dye", EnumDyeColor.BROWN);
		GLOW_INK_SAC = (new Item()).setUnlocalizedName("glowInkSac").setCreativeTab(CreativeTabs.MATERIALS);
		Item.registerItem(2007, "glow_ink_sac", GLOW_INK_SAC);
		GLOW_ITEM_FRAME = new ItemHangingEntity(net.minecraft.entity.item.EntityGlowItemFrame.class)
				.setUnlocalizedName("glowItemFrame");
		Item.registerItem(2008, "glow_item_frame", GLOW_ITEM_FRAME);
		BAMBOO_RAFT = new ItemBambooRaft(false);
		Item.registerItem(2009, "bamboo_raft", BAMBOO_RAFT);
		BAMBOO_CHEST_RAFT = new ItemBambooRaft(true);
		Item.registerItem(2010, "bamboo_chest_raft", BAMBOO_CHEST_RAFT);

		// ---- batch 5: candles and scaffolding have their own placing rules ----
		for (net.minecraft.block.BlockCandle candle : AeroBlocks.CANDLES) {
			Item.registerItemBlock(candle, new ItemCandle(candle));
		}

		Item.registerItemBlock(AeroBlocks.SCAFFOLDING, new ItemScaffolding(AeroBlocks.SCAFFOLDING));

		// ---- batch 6: the Nether woods (doors 2015, 2016), crossbow, glow berries, Pigstep, snout pattern ----
		int netherDoor = 2015;
		for (AeroBlocks.WoodSet set : new AeroBlocks.WoodSet[] { AeroBlocks.CRIMSON, AeroBlocks.WARPED }) {
			for (Block block : set.itemBlocks()) {
				Item.registerItemBlock(block);
			}
			Item.registerItemBlock(set.slab, (new ItemSlab(set.slab, set.slab, set.doubleSlab))
					.setUnlocalizedName(set.slab.getUnlocalizedName().substring(5)));
			ItemDoor item = (ItemDoor) (new ItemDoor(set.door))
					.setUnlocalizedName(set.door.getUnlocalizedName().substring(5));
			Item.registerItem(netherDoor++, set.name + "_door", item);
			set.door.setDoorItem(item);
		}

		CROSSBOW = new ItemCrossbow();
		Item.registerItem(2011, "crossbow", CROSSBOW);
		GLOW_BERRIES = new ItemAero120b.GlowBerries();
		Item.registerItem(2012, "glow_berries", GLOW_BERRIES);
		MUSIC_DISC_PIGSTEP = new ItemAero120b.Record("pigstep", net.minecraft.init.AeroSounds.MUSIC_DISC_PIGSTEP);
		Item.registerItem(2013, "music_disc_pigstep", MUSIC_DISC_PIGSTEP);
		PIGLIN_BANNER_PATTERN = new ItemAero120b.BannerPattern("piglin").setUnlocalizedName("bannerPattern");
		Item.registerItem(2014, "piglin_banner_pattern", PIGLIN_BANNER_PATTERN);
		WARPED_FUNGUS_ON_A_STICK = new ItemAero120b.WarpedFungusOnAStick();
		Item.registerItem(2017, "warped_fungus_on_a_stick", WARPED_FUNGUS_ON_A_STICK);

		// ---- batch 8: the axolotl and tropical fish buckets, the Relic disc ----
		AXOLOTL_BUCKET = new ItemMobBucket(net.minecraft.entity.passive.EntityAxolotl::new,
				net.minecraft.init.AeroSounds.BUCKET_EMPTY_AXOLOTL).setUnlocalizedName("axolotlBucket");
		Item.registerItem(2018, "axolotl_bucket", AXOLOTL_BUCKET);
		TROPICAL_FISH_BUCKET = new ItemMobBucket(net.minecraft.entity.passive.EntityTropicalFish::new,
				net.minecraft.init.AeroSounds.BUCKET_EMPTY_FISH).setUnlocalizedName("tropicalFishBucket");
		Item.registerItem(2019, "tropical_fish_bucket", TROPICAL_FISH_BUCKET);
		MUSIC_DISC_RELIC = new ItemAero120b.Record("relic", net.minecraft.init.AeroSounds.MUSIC_DISC_RELIC);
		Item.registerItem(2020, "music_disc_relic", MUSIC_DISC_RELIC);

		// ---- batch 9: the cod, salmon and pufferfish buckets ----
		COD_BUCKET = new ItemMobBucket(net.minecraft.entity.passive.EntityCod::new,
				net.minecraft.init.AeroSounds.BUCKET_EMPTY_FISH).setUnlocalizedName("codBucket");
		Item.registerItem(2021, "cod_bucket", COD_BUCKET);
		SALMON_BUCKET = new ItemMobBucket(net.minecraft.entity.passive.EntitySalmon::new,
				net.minecraft.init.AeroSounds.BUCKET_EMPTY_FISH).setUnlocalizedName("salmonBucket");
		Item.registerItem(2022, "salmon_bucket", SALMON_BUCKET);
		PUFFERFISH_BUCKET = new ItemMobBucket(net.minecraft.entity.passive.EntityPufferfish::new,
				net.minecraft.init.AeroSounds.BUCKET_EMPTY_FISH).setUnlocalizedName("pufferfishBucket");
		Item.registerItem(2023, "pufferfish_bucket", PUFFERFISH_BUCKET);
		// ---- batch 9: the trident and the nautilus shell (drowned) ----
		TRIDENT = new ItemTrident().setUnlocalizedName("trident");
		Item.registerItem(2024, "trident", TRIDENT);
		NAUTILUS_SHELL = new Item().setUnlocalizedName("nautilusShell").setCreativeTab(CreativeTabs.MATERIALS);
		Item.registerItem(2025, "nautilus_shell", NAUTILUS_SHELL);
		// ---- batch 9: the ocean blocks' items, dried kelp ----
		for (int i = 0; i < 5; ++i) {
			Item.registerItemBlock(net.minecraft.block.AeroOceanBlocks.CORAL_BLOCKS[i]);
			Item.registerItemBlock(net.minecraft.block.AeroOceanBlocks.DEAD_CORAL_BLOCKS[i]);
			Item.registerItemBlock(net.minecraft.block.AeroOceanBlocks.CORALS[i]);
			Item.registerItemBlock(net.minecraft.block.AeroOceanBlocks.DEAD_CORALS[i]);
			Item.registerItemBlock(net.minecraft.block.AeroOceanBlocks.CORAL_FANS[i],
					new ItemAeroOcean.CoralFan(net.minecraft.block.AeroOceanBlocks.CORAL_FANS[i],
							net.minecraft.block.AeroOceanBlocks.CORAL_WALL_FANS[i]));
			Item.registerItemBlock(net.minecraft.block.AeroOceanBlocks.DEAD_CORAL_FANS[i],
					new ItemAeroOcean.CoralFan(net.minecraft.block.AeroOceanBlocks.DEAD_CORAL_FANS[i],
							net.minecraft.block.AeroOceanBlocks.DEAD_CORAL_WALL_FANS[i]));
		}

		Item.registerItemBlock(net.minecraft.block.AeroOceanBlocks.SEA_PICKLE,
				new ItemAeroOcean.SeaPickle(net.minecraft.block.AeroOceanBlocks.SEA_PICKLE));
		Item.registerItemBlock(net.minecraft.block.AeroOceanBlocks.SEAGRASS);
		Item.registerItemBlock(net.minecraft.block.AeroOceanBlocks.KELP);
		Item.registerItemBlock(net.minecraft.block.AeroOceanBlocks.DRIED_KELP_BLOCK);
		Item.registerItemBlock(net.minecraft.block.AeroOceanBlocks.BLUE_ICE);
		// (1.20: 1 hunger, eaten in 0.8 seconds)
		DRIED_KELP = new ItemFood(1, 0.3F, false) {
			public int getMaxItemUseDuration(ItemStack stack) {
				return 16;
			}
		}.setUnlocalizedName("driedKelp");
		Item.registerItem(2026, "dried_kelp", DRIED_KELP);

		// ---- batch 9: mangrove wood (door 2027), mud, roots, froglights, frogspawn, the tadpole bucket (2028) ----
		AeroBlocks.WoodSet mangrove = AeroBlocks.MANGROVE;
		for (Block block : mangrove.itemBlocks()) {
			Item.registerItemBlock(block);
		}
		Item.registerItemBlock(mangrove.slab, (new ItemSlab(mangrove.slab, mangrove.slab, mangrove.doubleSlab))
				.setUnlocalizedName(mangrove.slab.getUnlocalizedName().substring(5)));
		ItemDoor mangroveDoor = (ItemDoor) (new ItemDoor(mangrove.door))
				.setUnlocalizedName(mangrove.door.getUnlocalizedName().substring(5));
		Item.registerItem(2027, "mangrove_door", mangroveDoor);
		mangrove.door.setDoorItem(mangroveDoor);
		for (Block block : net.minecraft.block.AeroMangroveBlocks.plainItemBlocks()) {
			Item.registerItemBlock(block);
		}
		Item.registerItemBlock(net.minecraft.block.AeroMangroveBlocks.FROGSPAWN,
				new ItemAeroOcean.Frogspawn(net.minecraft.block.AeroMangroveBlocks.FROGSPAWN));
		TADPOLE_BUCKET = new ItemMobBucket(net.minecraft.entity.passive.EntityTadpole::new,
				net.minecraft.init.AeroSounds.BUCKET_EMPTY_TADPOLE).setUnlocalizedName("tadpoleBucket");
		Item.registerItem(2028, "tadpole_bucket", TADPOLE_BUCKET);

		// ---- batch 10: mangrove and cherry boats (2029, 2030), chest boats (2031-2038) ----
		MANGROVE_BOAT = new ItemBoat(net.minecraft.entity.item.EntityBoat.Type.MANGROVE);
		Item.registerItem(2029, "mangrove_boat", MANGROVE_BOAT);
		CHERRY_BOAT = new ItemBoat(net.minecraft.entity.item.EntityBoat.Type.CHERRY);
		Item.registerItem(2030, "cherry_boat", CHERRY_BOAT);
		for (net.minecraft.entity.item.EntityBoat.Type wood : net.minecraft.entity.item.EntityBoat.Type.values()) {
			CHEST_BOATS[wood.ordinal()] = new ItemChestBoat(wood);
			Item.registerItem(2031 + wood.ordinal(), wood.getName() + "_chest_boat", CHEST_BOATS[wood.ordinal()]);
		}

		// ---- batch 10 (part 2): the turtle shell (2039), scute (2040), heart of the sea (2041) ----
		TURTLE_HELMET = new ItemArmor(ItemArmor.ArmorMaterial.TURTLE, 5, net.minecraft.inventory.EntityEquipmentSlot.HEAD)
				.setUnlocalizedName("turtleHelmet");
		Item.registerItem(2039, "turtle_helmet", TURTLE_HELMET);
		TURTLE_HELMET.addPropertyOverride(new ResourceLocation("trim_type"), AeroTrims.TRIM_TYPE);
		SCUTE = new Item().setUnlocalizedName("scute").setCreativeTab(CreativeTabs.MATERIALS);
		Item.registerItem(2040, "scute", SCUTE);
		HEART_OF_THE_SEA = new Item() {
			public EnumRarity getRarity(ItemStack stack) {
				return EnumRarity.UNCOMMON;
			}
		}.setUnlocalizedName("heartOfTheSea").setCreativeTab(CreativeTabs.MATERIALS);
		Item.registerItem(2041, "heart_of_the_sea", HEART_OF_THE_SEA);
		SUSPICIOUS_STEW = new ItemSuspiciousStew().setUnlocalizedName("suspiciousStew");
		Item.registerItem(2042, "suspicious_stew", SUSPICIOUS_STEW);
		Item.registerItemBlock(net.minecraft.block.AeroOceanBlocks.TURTLE_EGG,
				new ItemAeroOcean.TurtleEgg(net.minecraft.block.AeroOceanBlocks.TURTLE_EGG));
		Item.registerItemBlock(net.minecraft.block.AeroOceanBlocks.CONDUIT,
				new ItemBlock(net.minecraft.block.AeroOceanBlocks.CONDUIT) {
					public EnumRarity getRarity(ItemStack stack) {
						return EnumRarity.RARE;
					}
				});

		// ---- batch 11 (part 1) ----
		RAW_IRON = new Item().setUnlocalizedName("rawIron").setCreativeTab(CreativeTabs.MATERIALS);
		Item.registerItem(2043, "raw_iron", RAW_IRON);
		RAW_GOLD = new Item().setUnlocalizedName("rawGold").setCreativeTab(CreativeTabs.MATERIALS);
		Item.registerItem(2044, "raw_gold", RAW_GOLD);
		SWEET_BERRIES = new ItemSweetBerries();
		Item.registerItem(2045, "sweet_berries", SWEET_BERRIES);
		FLOWER_BANNER_PATTERN = bannerPattern(2046, "flower", EnumRarity.COMMON);
		CREEPER_BANNER_PATTERN = bannerPattern(2047, "creeper", EnumRarity.UNCOMMON);
		SKULL_BANNER_PATTERN = bannerPattern(2048, "skull", EnumRarity.UNCOMMON);
		MOJANG_BANNER_PATTERN = bannerPattern(2049, "mojang", EnumRarity.EPIC);
		GLOBE_BANNER_PATTERN = bannerPattern(2050, "globe", EnumRarity.COMMON);
		POWDER_SNOW_BUCKET = new ItemPowderSnowBucket().setContainerItem(Items.BUCKET);
		Item.registerItem(2051, "powder_snow_bucket", POWDER_SNOW_BUCKET);
		GOAT_HORN = new ItemGoatHorn();
		Item.registerItem(2052, "goat_horn", GOAT_HORN);

		// ---- batch 11 (part 3): the Deep Dark ----
		Item.registerItemBlock(net.minecraft.block.BlockSculk.Vein.VEINS[0],
				(new ItemGlowLichen(net.minecraft.block.BlockSculk.Vein.VEINS[0])).setUnlocalizedName("sculkVein"));
		ECHO_SHARD = new Item().setUnlocalizedName("echoShard").setCreativeTab(CreativeTabs.MATERIALS);
		Item.registerItem(2053, "echo_shard", ECHO_SHARD);
		RECOVERY_COMPASS = new ItemRecoveryCompass();
		Item.registerItem(2054, "recovery_compass", RECOVERY_COMPASS);
		DISC_FRAGMENT_5 = new ItemRecoveryCompass.DiscFragment().setUnlocalizedName("discFragment5");
		Item.registerItem(2055, "disc_fragment_5", DISC_FRAGMENT_5);
		MUSIC_DISC_5 = new ItemAero120b.Record("5", net.minecraft.init.AeroSounds.MUSIC_DISC_5);
		Item.registerItem(2056, "music_disc_5", MUSIC_DISC_5);
		MUSIC_DISC_OTHERSIDE = new ItemAero120b.Record("otherside", net.minecraft.init.AeroSounds.MUSIC_DISC_OTHERSIDE);
		Item.registerItem(2057, "music_disc_otherside", MUSIC_DISC_OTHERSIDE);
		// batch 11 (part 4): phantoms
		PHANTOM_MEMBRANE = new Item().setUnlocalizedName("phantomMembrane").setCreativeTab(CreativeTabs.BREWING);
		Item.registerItem(2058, "phantom_membrane", PHANTOM_MEMBRANE);
		// batch 16: 1.14's leather horse armor
		LEATHER_HORSE_ARMOR = new ItemLeatherHorseArmor();
		Item.registerItem(2059, "leather_horse_armor", LEATHER_HORSE_ARMOR);
		// batch 17 (part 4): 1.13's debug stick (Operator Utilities)
		DEBUG_STICK = new ItemDebugStick();
		Item.registerItem(2060, "debug_stick", DEBUG_STICK);
	}

	/** A banner pattern item (1.20: "Banner Pattern", its pattern's name below, stacks of 1). */
	private static Item bannerPattern(int id, String pattern, final EnumRarity rarity) {
		Item item = new ItemAero120b.BannerPattern(pattern) {
			public EnumRarity getRarity(ItemStack stack) {
				return rarity;
			}
		}.setUnlocalizedName("bannerPattern");
		Item.registerItem(id, pattern + "_banner_pattern", item);
		return item;
	}

	/** The chest boat item of a wood. */
	public static Item chestBoatOf(net.minecraft.entity.item.EntityBoat.Type wood) {
		return CHEST_BOATS[wood.ordinal()];
	}

	private static ItemAeroDye dye(int id, String name, EnumDyeColor color) {
		ItemAeroDye item = (ItemAeroDye) new ItemAeroDye(color).setUnlocalizedName("aeroDye." + color.getUnlocalizedName());
		Item.registerItem(id, name, item);
		return item;
	}

	/** A pottery sherd by its short name ("angler"), or null. */
	public static Item sherd(String name) {
		return SHERD_ITEMS.get(name);
	}

	/**
	 * What a Decorated Pot side made of {@code item} shows: "brick" for a brick,
	 * the sherd's short name ("angler") for a sherd, or null if it can't be a side.
	 */
	public static String sherdName(Item item) {
		if (item == Items.BRICK) {
			return "brick";
		}

		if (SHERD_NAMES.isEmpty()) {
			for (Map.Entry<String, Item> e : SHERD_ITEMS.entrySet()) {
				SHERD_NAMES.put(e.getValue(), e.getKey());
			}
		}

		return SHERD_NAMES.get(item);
	}

	/** Called once {@link Items} is ready (end of Bootstrap). */
	public static void init() {
		FIREPROOF.clear();
		DIAMOND_TO_NETHERITE.clear();
		CUSTOM.clear();

		Item[] netherite = { Items.NETHERITE_INGOT, Items.NETHERITE_SCRAP, Items.NETHERITE_SWORD,
				Items.NETHERITE_SHOVEL, Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_HOE,
				Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS,
				Item.getItemFromBlock(Blocks.NETHERITE_BLOCK), Item.getItemFromBlock(Blocks.ANCIENT_DEBRIS) };

		for (Item item : netherite) {
			FIREPROOF.add(item);
		}

		DIAMOND_TO_NETHERITE.put(Items.DIAMOND_SWORD, Items.NETHERITE_SWORD);
		DIAMOND_TO_NETHERITE.put(Items.DIAMOND_SHOVEL, Items.NETHERITE_SHOVEL);
		DIAMOND_TO_NETHERITE.put(Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE);
		DIAMOND_TO_NETHERITE.put(Items.DIAMOND_AXE, Items.NETHERITE_AXE);
		DIAMOND_TO_NETHERITE.put(Items.DIAMOND_HOE, Items.NETHERITE_HOE);
		DIAMOND_TO_NETHERITE.put(Items.DIAMOND_HELMET, Items.NETHERITE_HELMET);
		DIAMOND_TO_NETHERITE.put(Items.DIAMOND_CHESTPLATE, Items.NETHERITE_CHESTPLATE);
		DIAMOND_TO_NETHERITE.put(Items.DIAMOND_LEGGINGS, Items.NETHERITE_LEGGINGS);
		DIAMOND_TO_NETHERITE.put(Items.DIAMOND_BOOTS, Items.NETHERITE_BOOTS);

		for (Item item : Item.REGISTRY) {
			int id = Item.getIdFromItem(item);

			if ((id >= FIRST_ITEM_ID && id <= LAST_ITEM_ID) || id >= AeroBlocks.FIRST_ID && id < 2256
					|| (item instanceof ItemBlock && AeroBlocks.isCustom(((ItemBlock) item).getBlock()))) {
				CUSTOM.add(item);
			}
		}
	}

	/** Netherite items (and ancient debris) don't burn in fire or lava. */
	public static boolean isFireproof(Item item) {
		return FIREPROOF.contains(item);
	}

	/** true for every item added by Aero Client (singleplayer-only content). */
	public static boolean isCustom(Item item) {
		return CUSTOM.contains(item);
	}

	/** The Netherite version of a diamond tool/armor piece, or null. */
	public static Item netheriteUpgradeOf(Item diamond) {
		return DIAMOND_TO_NETHERITE.get(diamond);
	}

	/**
	 * Cosmetic "Netherite Skin" for multiplayer: which item to DRAW instead of a
	 * diamond item. Covers tools, armor, the diamond itself and diamond blocks.
	 * Returns the same item when there is no swap.
	 */
	public static Item netheriteSkinOf(Item item) {
		Item swap = DIAMOND_TO_NETHERITE.get(item);

		if (swap != null) {
			return swap;
		} else if (item == Items.DIAMOND) {
			return Items.NETHERITE_INGOT;
		} else if (item == Item.getItemFromBlock(Blocks.DIAMOND_BLOCK)) {
			return Item.getItemFromBlock(Blocks.NETHERITE_BLOCK);
		}

		return item;
	}

	/** Lets other code use the same "is this new content?" rule for blocks. */
	public static boolean isCustom(Block block) {
		return AeroBlocks.isCustom(block);
	}
}
