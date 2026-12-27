package net.minecraft.client.renderer;

import java.util.List;
import java.util.Map;

import com.google.common.collect.Lists;

import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockAeroSapling;
import net.minecraft.client.renderer.block.statemap.StateMap;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;

/**
 * Aero Client: tells the 1.12 renderer which JSON model every Netherite and
 * Minecraft 26.3 block/item uses. The JSON files themselves are made by
 * tools/generate_aero_assets.py, and the names here must match it.
 *
 * Three places have to agree or an item shows up purple-and-black:
 * 1. {@link #registerStateMappers}  - block state -> blockstates/*.json variant
 * 2. {@link #addVariantNames}       - which item models ModelBakery loads
 * 3. {@link #registerItemModels}    - item + metadata -> the loaded item model
 */
public final class AeroModels {

	private AeroModels() {
	}

	/** Called at the end of {@link BlockModelShapes#registerAllBlocks()}. */
	static void registerStateMappers(BlockModelShapes shapes) {
		// (batch 12) 1.12's cut sandstone already uses the blockstate file "smooth_sandstone"
		shapes.registerBlockWithStateMapper(net.minecraft.block.AeroBlocks12.SMOOTH_SANDSTONE,
				new net.minecraft.client.renderer.block.statemap.StateMapperBase() {
					protected net.minecraft.client.renderer.block.model.ModelResourceLocation getModelResourceLocation(
							net.minecraft.block.state.IBlockState state) {
						return new net.minecraft.client.renderer.block.model.ModelResourceLocation("aero_smooth_sandstone", "normal");
					}
				});
		// (batch 14) and its red sandstone's "smooth_red_sandstone"
		shapes.registerBlockWithStateMapper(net.minecraft.block.AeroBlocks14.SMOOTH_RED_SANDSTONE,
				new net.minecraft.client.renderer.block.statemap.StateMapperBase() {
					protected net.minecraft.client.renderer.block.model.ModelResourceLocation getModelResourceLocation(
							net.minecraft.block.state.IBlockState state) {
						return new net.minecraft.client.renderer.block.model.ModelResourceLocation("aero_smooth_red_sandstone", "normal");
					}
				});
		StateMap leaves = (new StateMap.Builder()).ignore(BlockLeaves.CHECK_DECAY, BlockLeaves.DECAYABLE).build();
		// (batch 8) the water in a waterlogged block isn't part of its model
		shapes.registerBlockWithStateMapper(net.minecraft.block.BlockDripleaf.BIG_DRIPLEAF_STEM,
				(new StateMap.Builder()).ignore(net.minecraft.block.AeroWaterlogging.WATERLOGGED).build());
		shapes.registerBlockWithStateMapper(net.minecraft.block.BlockDripleaf.SMALL_DRIPLEAF,
				(new StateMap.Builder()).ignore(net.minecraft.block.AeroWaterlogging.WATERLOGGED).build());
		shapes.registerBlockWithStateMapper(AeroBlocks.RED_POPLAR_LEAVES, leaves);
		shapes.registerBlockWithStateMapper(AeroBlocks.ORANGE_POPLAR_LEAVES, leaves);
		shapes.registerBlockWithStateMapper(AeroBlocks.YELLOW_POPLAR_LEAVES, leaves);
		shapes.registerBlockWithStateMapper(AeroBlocks.POPLAR_SAPLING,
				(new StateMap.Builder()).ignore(BlockAeroSapling.STAGE).build());
		shapes.registerBlockWithStateMapper(AeroBlocks.CHERRY.leaves, leaves);
		shapes.registerBlockWithStateMapper(AeroBlocks.CHERRY.sapling,
				(new StateMap.Builder()).ignore(BlockAeroSapling.STAGE).build());
		for (AeroBlocks.WoodSet set : new AeroBlocks.WoodSet[] { AeroBlocks.CHERRY, AeroBlocks.BAMBOO }) {
			shapes.registerBlockWithStateMapper(set.fenceGate,
					(new StateMap.Builder()).ignore(BlockFenceGate.POWERED).build());
			shapes.registerBlockWithStateMapper(set.door, (new StateMap.Builder()).ignore(BlockDoor.POWERED).build());
		}
		shapes.registerBlockWithStateMapper(AeroBlocks.POPLAR_FENCE_GATE,
				(new StateMap.Builder()).ignore(BlockFenceGate.POWERED).build());
		shapes.registerBlockWithStateMapper(AeroBlocks.POPLAR_DOOR,
				(new StateMap.Builder()).ignore(BlockDoor.POWERED).build());
		shapes.registerBlockWithStateMapper(AeroBlocks.STRAW_BED,
				(new StateMap.Builder()).ignore(BlockBed.OCCUPIED).build());
		// Minecraft 1.20: scaffolding looks the same at every distance (only "bottom" changes it)
		shapes.registerBlockWithStateMapper(AeroBlocks.SCAFFOLDING,
				(new StateMap.Builder()).ignore(net.minecraft.block.BlockScaffolding.DISTANCE).build());
		// batch 6: Nether woods, azalea leaves, and the vines (their age doesn't show)
		for (AeroBlocks.WoodSet set : new AeroBlocks.WoodSet[] { AeroBlocks.CRIMSON, AeroBlocks.WARPED }) {
			shapes.registerBlockWithStateMapper(set.fenceGate,
					(new StateMap.Builder()).ignore(BlockFenceGate.POWERED).build());
			shapes.registerBlockWithStateMapper(set.door, (new StateMap.Builder()).ignore(BlockDoor.POWERED).build());
		}
		shapes.registerBlockWithStateMapper(AeroBlocks.AZALEA_LEAVES, leaves);
		shapes.registerBlockWithStateMapper(AeroBlocks.FLOWERING_AZALEA_LEAVES, leaves);
		StateMap noAge = (new StateMap.Builder()).ignore(net.minecraft.block.BlockGrowingPlant.AGE).build();
		for (Block vine : new Block[] { AeroBlocks.WEEPING_VINES, AeroBlocks.WEEPING_VINES_PLANT,
				AeroBlocks.TWISTING_VINES, AeroBlocks.TWISTING_VINES_PLANT, AeroBlocks.CAVE_VINES,
				AeroBlocks.CAVE_VINES_PLANT }) {
			shapes.registerBlockWithStateMapper(vine, noAge);
		}
		// batch 9: mangroves (the propagule's sapling stage doesn't show)
		shapes.registerBlockWithStateMapper(AeroBlocks.MANGROVE.fenceGate,
				(new StateMap.Builder()).ignore(BlockFenceGate.POWERED).build());
		shapes.registerBlockWithStateMapper(AeroBlocks.MANGROVE.door, (new StateMap.Builder()).ignore(BlockDoor.POWERED).build());
		shapes.registerBlockWithStateMapper(AeroBlocks.MANGROVE.leaves, leaves);
		shapes.registerBlockWithStateMapper(net.minecraft.block.AeroMangroveBlocks.MANGROVE_PROPAGULE,
				(new StateMap.Builder()).ignore(net.minecraft.block.BlockMangrove.Propagule.STAGE).build());
		// batch 9: kelp's age doesn't change how it looks
		shapes.registerBlockWithStateMapper(net.minecraft.block.AeroOceanBlocks.KELP, noAge);
		shapes.registerBlockWithStateMapper(net.minecraft.block.AeroOceanBlocks.KELP_PLANT, noAge);
	}

	private static String colorName(int meta) {
		return EnumDyeColor.byMetadata(meta).getName();
	}

	/** Called from ModelBakery: item models for items that use metadata. */
	public static void addVariantNames(Map<Item, List<String>> variantNames) {
		variantNames.put(Item.getItemFromBlock(net.minecraft.block.AeroBlocks12.SMOOTH_SANDSTONE),
				java.util.Collections.singletonList("aero_smooth_sandstone")); // (batch 12)
		variantNames.put(Item.getItemFromBlock(net.minecraft.block.AeroBlocks14.SMOOTH_RED_SANDSTONE),
				java.util.Collections.singletonList("aero_smooth_red_sandstone")); // (batch 14)
		List<String> lights = Lists.newArrayList();

		for (int i = 0; i < 16; ++i) {
			lights.add("light_" + (i < 10 ? "0" : "") + i);
		}

		variantNames.put(Item.getItemFromBlock(net.minecraft.block.AeroBlocks16.LIGHT), lights); // (batch 16)
		List<String> cushions = Lists.newArrayList();

		for (int i = 0; i < 16; ++i) {
			cushions.add(colorName(i) + "_cushion");
		}

		variantNames.put(Item.getItemFromBlock(AeroBlocks.CUSHION), cushions);
		variantNames.put(Item.getItemFromBlock(AeroBlocks.WOOL_SLAB), slabNames("wool", 0));
		variantNames.put(Item.getItemFromBlock(AeroBlocks.WOOL_SLAB2), slabNames("wool", 8));
		variantNames.put(Item.getItemFromBlock(AeroBlocks.CONCRETE_SLAB), slabNames("concrete", 0));
		variantNames.put(Item.getItemFromBlock(AeroBlocks.CONCRETE_SLAB2), slabNames("concrete", 8));
		// the spyglass: the flat icon, and the 3D one drawn in hands (see RenderItem)
		variantNames.put(net.minecraft.item.AeroItems.SPYGLASS, Lists.newArrayList("spyglass", "spyglass_in_hand"));
		variantNames.put(net.minecraft.item.AeroItems.TRIDENT,
				Lists.newArrayList("trident", "trident_in_hand", "trident_throwing"));
	}

	private static List<String> slabNames(String material, int firstColor) {
		List<String> list = Lists.newArrayList();

		for (int i = 0; i < 8; ++i) {
			list.add(colorName(firstColor + i) + "_" + material + "_slab");
		}

		return list;
	}

	/** Called at the end of {@link RenderItem#registerItems()}. */
	static void registerItemModels(RenderItem r) {
		Block[] simple = { AeroBlocks.ANCIENT_DEBRIS, AeroBlocks.NETHERITE_BLOCK, AeroBlocks.POPLAR_LOG,
				AeroBlocks.STRIPPED_POPLAR_LOG, AeroBlocks.POPLAR_PLANKS, AeroBlocks.POPLAR_STAIRS,
				AeroBlocks.POPLAR_SLAB, AeroBlocks.POPLAR_FENCE, AeroBlocks.POPLAR_FENCE_GATE,
				AeroBlocks.POPLAR_TRAPDOOR, AeroBlocks.POPLAR_BUTTON, AeroBlocks.POPLAR_PRESSURE_PLATE,
				AeroBlocks.POPLAR_SAPLING, AeroBlocks.RED_POPLAR_LEAVES, AeroBlocks.ORANGE_POPLAR_LEAVES,
				AeroBlocks.YELLOW_POPLAR_LEAVES, AeroBlocks.RED_SHRUB, AeroBlocks.SHELF_MUSHROOM };

		for (Block block : simple) {
			r.registerBlock(block, 0, Block.REGISTRY.getNameForObject(block).getResourcePath());
		}

		for (int i = 0; i < 16; ++i) {
			r.registerBlock(AeroBlocks.WOOL_STAIRS[i], 0, colorName(i) + "_wool_stairs");
			r.registerBlock(AeroBlocks.CONCRETE_STAIRS[i], 0, colorName(i) + "_concrete_stairs");
			r.registerBlock(AeroBlocks.CUSHION, i, colorName(i) + "_cushion");
		}

		for (int i = 0; i < 8; ++i) {
			r.registerBlock(AeroBlocks.WOOL_SLAB, i, colorName(i) + "_wool_slab");
			r.registerBlock(AeroBlocks.WOOL_SLAB2, i, colorName(8 + i) + "_wool_slab");
			r.registerBlock(AeroBlocks.CONCRETE_SLAB, i, colorName(i) + "_concrete_slab");
			r.registerBlock(AeroBlocks.CONCRETE_SLAB2, i, colorName(8 + i) + "_concrete_slab");
		}

		java.util.List<Block> more = new java.util.ArrayList<Block>();
		more.add(AeroBlocks.POPLAR_WOOD);
		more.add(AeroBlocks.STRIPPED_POPLAR_WOOD);
		more.add(AeroBlocks.PINK_PETALS);
		for (AeroBlocks.WoodSet set : new AeroBlocks.WoodSet[] { AeroBlocks.CHERRY, AeroBlocks.BAMBOO }) {
			more.addAll(set.itemBlocks());
			more.add(set.slab);
			if (set.mosaicSlab != null) {
				more.add(set.mosaicSlab);
			}
		}
		more.add(AeroBlocks.SUSPICIOUS_SAND);
		more.add(AeroBlocks.SUSPICIOUS_GRAVEL);
		more.add(AeroBlocks.DECORATED_POT);
		more.add(AeroBlocks.TORCHFLOWER);
		more.add(AeroBlocks.PITCHER_PLANT);
		more.add(AeroBlocks.BAMBOO_STALK);
		more.add(AeroBlocks.CHISELED_BOOKSHELF);
		for (Block sign : AeroBlocks.HANGING_SIGNS) {
			more.add(sign);
		}
		more.addAll(AeroBlocks.ITEM_BLOCKS_120B);
		// Minecraft 1.20 batch 5: blocks with their own item class
		for (Block candle : AeroBlocks.CANDLES) {
			more.add(candle);
		}
		more.add(AeroBlocks.SCAFFOLDING);
		// batch 6: the Nether woods
		for (AeroBlocks.WoodSet set : new AeroBlocks.WoodSet[] { AeroBlocks.CRIMSON, AeroBlocks.WARPED }) {
			more.addAll(set.itemBlocks());
			more.add(set.slab);
		}
		// batch 7: signs, glow lichen, dripleaves, respawn anchor
		for (Block sign : net.minecraft.block.AeroWoodSigns.STANDING) {
			more.add(sign);
		}
		more.add(net.minecraft.block.BlockGlowLichen.BLOCKS[0]);
		more.add(net.minecraft.block.BlockSculk.Vein.VEINS[0]);
		more.add(net.minecraft.block.BlockDripleaf.BIG_DRIPLEAF);
		more.add(net.minecraft.block.BlockDripleaf.SMALL_DRIPLEAF);
		more.add(net.minecraft.block.AeroBlocks120c.RESPAWN_ANCHOR);
		// batch 8: infested and reinforced deepslate
		more.add(net.minecraft.block.AeroBlocks120c.INFESTED_DEEPSLATE);
		more.add(net.minecraft.block.AeroBlocks120c.REINFORCED_DEEPSLATE);
		// batch 9: the ocean blocks
		for (int i = 0; i < 5; ++i) {
			more.add(net.minecraft.block.AeroOceanBlocks.CORAL_BLOCKS[i]);
			more.add(net.minecraft.block.AeroOceanBlocks.DEAD_CORAL_BLOCKS[i]);
			more.add(net.minecraft.block.AeroOceanBlocks.CORALS[i]);
			more.add(net.minecraft.block.AeroOceanBlocks.DEAD_CORALS[i]);
			more.add(net.minecraft.block.AeroOceanBlocks.CORAL_FANS[i]);
			more.add(net.minecraft.block.AeroOceanBlocks.DEAD_CORAL_FANS[i]);
		}
		more.add(net.minecraft.block.AeroOceanBlocks.SEA_PICKLE);
		more.add(net.minecraft.block.AeroOceanBlocks.SEAGRASS);
		more.add(net.minecraft.block.AeroOceanBlocks.KELP);
		more.add(net.minecraft.block.AeroOceanBlocks.DRIED_KELP_BLOCK);
		more.add(net.minecraft.block.AeroOceanBlocks.BLUE_ICE);
		more.add(net.minecraft.block.AeroOceanBlocks.TURTLE_EGG);
		more.add(net.minecraft.block.AeroOceanBlocks.CONDUIT);
		more.addAll(AeroBlocks.MANGROVE.itemBlocks());
		more.add(AeroBlocks.MANGROVE.slab);
		for (Block b : net.minecraft.block.AeroMangroveBlocks.plainItemBlocks()) {
			more.add(b);
		}
		more.add(net.minecraft.block.AeroMangroveBlocks.FROGSPAWN);
		for (Block block : more) {
			// (batch 12: smooth sandstone's item model has its own name, 1.12's cut sandstone has "smooth_sandstone")
			r.registerBlock(block, 0, block == net.minecraft.block.AeroBlocks12.SMOOTH_SANDSTONE ? "aero_smooth_sandstone"
					: Block.REGISTRY.getNameForObject(block).getResourcePath());
		}

		java.util.List<Item> moreItems = new java.util.ArrayList<Item>();
		moreItems.add(Items.BRUSH);
		moreItems.add(Items.TORCHFLOWER_SEEDS);
		moreItems.add(Items.PITCHER_POD);
		for (String sherd : net.minecraft.item.AeroItems.SHERDS) {
			moreItems.add(net.minecraft.item.AeroItems.sherd(sherd));
		}
		for (String pattern : net.minecraft.item.AeroTrims.PATTERNS) {
			moreItems.add(Item.getByNameOrId(pattern + "_armor_trim_smithing_template"));
		}
		moreItems.add(net.minecraft.item.AeroItems.NETHERITE_UPGRADE_TEMPLATE);
		moreItems.add(net.minecraft.item.AeroItems.RAW_COPPER);
		moreItems.add(net.minecraft.item.AeroItems.COPPER_INGOT);
		moreItems.add(net.minecraft.item.AeroItems.AMETHYST_SHARD);
		moreItems.add(net.minecraft.item.AeroItems.HONEYCOMB);
		moreItems.add(net.minecraft.item.AeroItems.HONEY_BOTTLE);
		moreItems.add(net.minecraft.item.AeroItems.SPYGLASS);
		moreItems.add(net.minecraft.item.AeroItems.BLUE_DYE);
		moreItems.add(net.minecraft.item.AeroItems.WHITE_DYE);
		moreItems.add(net.minecraft.item.AeroItems.BLACK_DYE);
		moreItems.add(net.minecraft.item.AeroItems.BROWN_DYE);
		moreItems.add(net.minecraft.item.AeroItems.GLOW_INK_SAC);
		moreItems.add(net.minecraft.item.AeroItems.GLOW_ITEM_FRAME);
		moreItems.add(net.minecraft.item.AeroItems.BAMBOO_RAFT);
		moreItems.add(net.minecraft.item.AeroItems.BAMBOO_CHEST_RAFT);
		moreItems.add(net.minecraft.item.AeroItems.MANGROVE_BOAT);
		moreItems.add(net.minecraft.item.AeroItems.CHERRY_BOAT);
		moreItems.add(net.minecraft.item.AeroItems.TURTLE_HELMET);
		moreItems.add(net.minecraft.item.AeroItems.SCUTE);
		moreItems.add(net.minecraft.item.AeroItems.HEART_OF_THE_SEA);
		moreItems.add(net.minecraft.item.AeroItems.SUSPICIOUS_STEW);
		for (net.minecraft.item.Item boat : net.minecraft.item.AeroItems.CHEST_BOATS) {
			moreItems.add(boat);
		}
		moreItems.add(net.minecraft.item.AeroItems.CROSSBOW);
		moreItems.add(net.minecraft.item.AeroItems.GLOW_BERRIES);
		moreItems.add(net.minecraft.item.AeroItems.MUSIC_DISC_PIGSTEP);
		moreItems.add(net.minecraft.item.AeroItems.PIGLIN_BANNER_PATTERN);
		moreItems.add(net.minecraft.item.AeroItems.POWDER_SNOW_BUCKET);
		moreItems.add(net.minecraft.item.AeroItems.GOAT_HORN);
		moreItems.add(net.minecraft.item.AeroItems.ECHO_SHARD);
		moreItems.add(net.minecraft.item.AeroItems.RECOVERY_COMPASS);
		moreItems.add(net.minecraft.item.AeroItems.DISC_FRAGMENT_5);
		moreItems.add(net.minecraft.item.AeroItems.MUSIC_DISC_5);
		moreItems.add(net.minecraft.item.AeroItems.MUSIC_DISC_OTHERSIDE);
		moreItems.add(net.minecraft.item.AeroItems.RAW_IRON);
		moreItems.add(net.minecraft.item.AeroItems.RAW_GOLD);
		moreItems.add(net.minecraft.item.AeroItems.SWEET_BERRIES);
		moreItems.add(net.minecraft.item.AeroItems.PHANTOM_MEMBRANE);
		moreItems.add(net.minecraft.item.AeroItems.FLOWER_BANNER_PATTERN);
		moreItems.add(net.minecraft.item.AeroItems.CREEPER_BANNER_PATTERN);
		moreItems.add(net.minecraft.item.AeroItems.SKULL_BANNER_PATTERN);
		moreItems.add(net.minecraft.item.AeroItems.MOJANG_BANNER_PATTERN);
		moreItems.add(net.minecraft.item.AeroItems.GLOBE_BANNER_PATTERN);
		moreItems.add(net.minecraft.item.AeroItems.WARPED_FUNGUS_ON_A_STICK);
		moreItems.add(net.minecraft.item.AeroItems.AXOLOTL_BUCKET);
		moreItems.add(net.minecraft.item.AeroItems.TROPICAL_FISH_BUCKET);
		moreItems.add(net.minecraft.item.AeroItems.MUSIC_DISC_RELIC);
		// batch 9: the fish buckets, the trident, the nautilus shell
		moreItems.add(net.minecraft.item.AeroItems.COD_BUCKET);
		moreItems.add(net.minecraft.item.AeroItems.SALMON_BUCKET);
		moreItems.add(net.minecraft.item.AeroItems.PUFFERFISH_BUCKET);
		moreItems.add(net.minecraft.item.AeroItems.TRIDENT);
		moreItems.add(net.minecraft.item.AeroItems.NAUTILUS_SHELL);
		moreItems.add(net.minecraft.item.AeroItems.DRIED_KELP);
		moreItems.add(net.minecraft.item.AeroItems.TADPOLE_BUCKET);
		moreItems.add(Item.getByNameOrId("mangrove_door"));
		// batch 16: leather horse armor, the plain shulker box (drawn like the others)
		moreItems.add(net.minecraft.item.AeroItems.LEATHER_HORSE_ARMOR);
		moreItems.add(Item.getItemFromBlock(net.minecraft.block.AeroBlocks16.SHULKER_BOX));
		moreItems.add(Item.getByNameOrId("crimson_door"));
		moreItems.add(Item.getByNameOrId("warped_door"));
		// batch 17 (part 4): the debug stick
		moreItems.add(net.minecraft.item.AeroItems.DEBUG_STICK);
		for (Item item : moreItems) {
			r.registerItem(item, 0, Item.REGISTRY.getNameForObject(item).getResourcePath());
		}

		// batch 16: the light, its picture by level (item damage 15 - level)
		Item light = Item.getItemFromBlock(net.minecraft.block.AeroBlocks16.LIGHT);

		for (int m = 0; m < 16; ++m) {
			int level = 15 - m;
			r.registerItem(light, m, "light_" + (level < 10 ? "0" : "") + level);
		}

		Item[] items = { Items.CHERRY_DOOR, Items.BAMBOO_DOOR, Items.NETHERITE_INGOT, Items.NETHERITE_SCRAP, Items.NETHERITE_SWORD, Items.NETHERITE_SHOVEL,
				Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_HOE, Items.NETHERITE_HELMET,
				Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS, Items.POPLAR_DOOR,
				Items.STRAW_BED };

		for (Item item : items) {
			r.registerItem(item, 0, Item.REGISTRY.getNameForObject(item).getResourcePath());
		}
	}
}
