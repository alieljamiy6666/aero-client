package net.minecraft.item.crafting;

import com.google.common.collect.Maps;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.block.Block;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFishFood;
import net.minecraft.item.ItemStack;

public class FurnaceRecipes {
	private static final FurnaceRecipes SMELTING_BASE = new FurnaceRecipes();
	private final Map<ItemStack, ItemStack> smeltingList = Maps.<ItemStack, ItemStack>newHashMap();
	private final Map<ItemStack, Float> experienceList = Maps.<ItemStack, Float>newHashMap();

	/**
	 * Returns an instance of FurnaceRecipes.
	 */
	public static FurnaceRecipes instance() {
		return SMELTING_BASE;
	}

	private FurnaceRecipes() {
		this.addSmeltingRecipeForBlock(Blocks.IRON_ORE, new ItemStack(Items.IRON_INGOT), 0.7F);
		this.addSmeltingRecipeForBlock(Blocks.GOLD_ORE, new ItemStack(Items.GOLD_INGOT), 1.0F);
		this.addSmeltingRecipeForBlock(Blocks.DIAMOND_ORE, new ItemStack(Items.DIAMOND), 1.0F);
		this.addSmeltingRecipeForBlock(Blocks.SAND, new ItemStack(Blocks.GLASS), 0.1F);
		this.addSmelting(Items.PORKCHOP, new ItemStack(Items.COOKED_PORKCHOP), 0.35F);
		this.addSmelting(Items.BEEF, new ItemStack(Items.COOKED_BEEF), 0.35F);
		this.addSmelting(Items.CHICKEN, new ItemStack(Items.COOKED_CHICKEN), 0.35F);
		this.addSmelting(Items.RABBIT, new ItemStack(Items.COOKED_RABBIT), 0.35F);
		this.addSmelting(Items.MUTTON, new ItemStack(Items.COOKED_MUTTON), 0.35F);
		this.addSmeltingRecipeForBlock(Blocks.COBBLESTONE, new ItemStack(Blocks.STONE), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STONEBRICK, 1, BlockStoneBrick.DEFAULT_META),
				new ItemStack(Blocks.STONEBRICK, 1, BlockStoneBrick.CRACKED_META), 0.1F);
		this.addSmelting(Items.CLAY_BALL, new ItemStack(Items.BRICK), 0.3F);
		this.addSmeltingRecipeForBlock(Blocks.CLAY, new ItemStack(Blocks.HARDENED_CLAY), 0.35F);
		this.addSmeltingRecipeForBlock(Blocks.CACTUS, new ItemStack(Items.DYE, 1, EnumDyeColor.GREEN.getDyeDamage()),
				0.2F);
		this.addSmeltingRecipeForBlock(Blocks.LOG, new ItemStack(Items.COAL, 1, 1), 0.15F);
		this.addSmeltingRecipeForBlock(Blocks.LOG2, new ItemStack(Items.COAL, 1, 1), 0.15F);
		this.addSmeltingRecipeForBlock(Blocks.EMERALD_ORE, new ItemStack(Items.EMERALD), 1.0F);
		this.addSmelting(Items.POTATO, new ItemStack(Items.BAKED_POTATO), 0.35F);
		this.addSmeltingRecipeForBlock(Blocks.NETHERRACK, new ItemStack(Items.NETHERBRICK), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.SPONGE, 1, 1), new ItemStack(Blocks.SPONGE, 1, 0), 0.15F);
		this.addSmelting(Items.CHORUS_FRUIT, new ItemStack(Items.CHORUS_FRUIT_POPPED), 0.1F);

		for (ItemFishFood.FishType itemfishfood$fishtype : ItemFishFood.FishType.values()) {
			if (itemfishfood$fishtype.canCook()) {
				this.addSmeltingRecipe(new ItemStack(Items.FISH, 1, itemfishfood$fishtype.getMetadata()),
						new ItemStack(Items.COOKED_FISH, 1, itemfishfood$fishtype.getMetadata()), 0.35F);
			}
		}

		this.addSmeltingRecipeForBlock(Blocks.COAL_ORE, new ItemStack(Items.COAL), 0.1F);
		this.addSmeltingRecipeForBlock(Blocks.REDSTONE_ORE, new ItemStack(Items.REDSTONE), 0.7F);
		this.addSmeltingRecipeForBlock(Blocks.LAPIS_ORE, new ItemStack(Items.DYE, 1, EnumDyeColor.BLUE.getDyeDamage()),
				0.2F);
		this.addSmeltingRecipeForBlock(Blocks.QUARTZ_ORE, new ItemStack(Items.QUARTZ), 0.2F);
		this.addSmelting(Items.CHAINMAIL_HELMET, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.CHAINMAIL_CHESTPLATE, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.CHAINMAIL_LEGGINGS, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.CHAINMAIL_BOOTS, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.IRON_PICKAXE, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.IRON_SHOVEL, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.IRON_AXE, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.IRON_HOE, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.IRON_SWORD, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.IRON_HELMET, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.IRON_CHESTPLATE, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.IRON_LEGGINGS, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.IRON_BOOTS, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.IRON_HORSE_ARMOR, new ItemStack(Items.IRON_NUGGET), 0.1F);
		this.addSmelting(Items.GOLDEN_PICKAXE, new ItemStack(Items.GOLD_NUGGET), 0.1F);
		this.addSmelting(Items.GOLDEN_SHOVEL, new ItemStack(Items.GOLD_NUGGET), 0.1F);
		this.addSmelting(Items.GOLDEN_AXE, new ItemStack(Items.GOLD_NUGGET), 0.1F);
		this.addSmelting(Items.GOLDEN_HOE, new ItemStack(Items.GOLD_NUGGET), 0.1F);
		this.addSmelting(Items.GOLDEN_SWORD, new ItemStack(Items.GOLD_NUGGET), 0.1F);
		this.addSmelting(Items.GOLDEN_HELMET, new ItemStack(Items.GOLD_NUGGET), 0.1F);
		this.addSmelting(Items.GOLDEN_CHESTPLATE, new ItemStack(Items.GOLD_NUGGET), 0.1F);
		this.addSmelting(Items.GOLDEN_LEGGINGS, new ItemStack(Items.GOLD_NUGGET), 0.1F);
		this.addSmelting(Items.GOLDEN_BOOTS, new ItemStack(Items.GOLD_NUGGET), 0.1F);
		this.addSmelting(Items.GOLDEN_HORSE_ARMOR, new ItemStack(Items.GOLD_NUGGET), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.WHITE.getMetadata()),
				new ItemStack(Blocks.WHITE_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.ORANGE.getMetadata()),
				new ItemStack(Blocks.ORANGE_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.MAGENTA.getMetadata()),
				new ItemStack(Blocks.MAGENTA_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.LIGHT_BLUE.getMetadata()),
				new ItemStack(Blocks.LIGHT_BLUE_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.YELLOW.getMetadata()),
				new ItemStack(Blocks.YELLOW_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.LIME.getMetadata()),
				new ItemStack(Blocks.LIME_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.PINK.getMetadata()),
				new ItemStack(Blocks.PINK_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.GRAY.getMetadata()),
				new ItemStack(Blocks.GRAY_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.SILVER.getMetadata()),
				new ItemStack(Blocks.SILVER_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.CYAN.getMetadata()),
				new ItemStack(Blocks.CYAN_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.PURPLE.getMetadata()),
				new ItemStack(Blocks.PURPLE_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.BLUE.getMetadata()),
				new ItemStack(Blocks.BLUE_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.BROWN.getMetadata()),
				new ItemStack(Blocks.BROWN_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.GREEN.getMetadata()),
				new ItemStack(Blocks.GREEN_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.RED.getMetadata()),
				new ItemStack(Blocks.RED_GLAZED_TERRACOTTA), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, EnumDyeColor.BLACK.getMetadata()),
				new ItemStack(Blocks.BLACK_GLAZED_TERRACOTTA), 0.1F);

		// Aero Client: Netherite + Poplar
		this.addSmeltingRecipeForBlock(Blocks.ANCIENT_DEBRIS, new ItemStack(Items.NETHERITE_SCRAP), 2.0F);
		this.addSmeltingRecipeForBlock(Blocks.POPLAR_LOG, new ItemStack(Items.COAL, 1, 1), 0.15F);
		this.addSmeltingRecipeForBlock(Blocks.STRIPPED_POPLAR_LOG, new ItemStack(Items.COAL, 1, 1), 0.15F);

		// Aero Client (Minecraft 1.20): copper, and more logs to charcoal
		this.addSmeltingRecipe(new ItemStack(Blocks.STONE, 1, 0), new ItemStack(net.minecraft.block.AeroBlocks11.SMOOTH_STONE), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.SANDSTONE, 1, 0), new ItemStack(net.minecraft.block.AeroBlocks12.SMOOTH_SANDSTONE), 0.1F); // (1.20)
		// (1.20, batch 14) smooth quartz, smooth red sandstone, cracked nether bricks
		this.addSmeltingRecipe(new ItemStack(Blocks.QUARTZ_BLOCK, 1, 0), new ItemStack(net.minecraft.block.AeroBlocks14.SMOOTH_QUARTZ), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.RED_SANDSTONE, 1, 0), new ItemStack(net.minecraft.block.AeroBlocks14.SMOOTH_RED_SANDSTONE), 0.1F);
		this.addSmeltingRecipe(new ItemStack(Blocks.NETHER_BRICK), new ItemStack(net.minecraft.block.AeroBlocks14.CRACKED_NETHER_BRICKS), 0.1F);
		this.addSmelting(net.minecraft.item.AeroItems.RAW_IRON, new ItemStack(Items.IRON_INGOT), 0.7F);
		this.addSmelting(net.minecraft.item.AeroItems.RAW_GOLD, new ItemStack(Items.GOLD_INGOT), 1.0F);
		this.addSmelting(net.minecraft.item.AeroItems.RAW_COPPER,
				new ItemStack(net.minecraft.item.AeroItems.COPPER_INGOT), 0.7F);
		this.addSmeltingRecipeForBlock(net.minecraft.block.AeroBlocks.COPPER_ORE,
				new ItemStack(net.minecraft.item.AeroItems.COPPER_INGOT), 0.7F);

		for (Block log : net.minecraft.block.AeroBlocks.STRIPPED_LOGS) {
			this.addSmeltingRecipeForBlock(log, new ItemStack(Items.COAL, 1, 1), 0.15F);
		}

		for (net.minecraft.block.AeroBlocks.WoodSet set : new net.minecraft.block.AeroBlocks.WoodSet[] {
				net.minecraft.block.AeroBlocks.CHERRY, net.minecraft.block.AeroBlocks.MANGROVE }) {
			for (Block log : new Block[] { set.log, set.strippedLog, set.wood, set.strippedWood }) {
				this.addSmeltingRecipeForBlock(log, new ItemStack(Items.COAL, 1, 1), 0.15F);
			}
		}

		// Aero Client (Minecraft 1.20): deepslate and the deepslate ores
		this.addSmeltingRecipeForBlock(net.minecraft.block.AeroBlocks.COBBLED_DEEPSLATE,
				new ItemStack(net.minecraft.block.AeroBlocks.DEEPSLATE), 0.1F);
		this.addSmeltingRecipeForBlock(net.minecraft.block.AeroBlocks.DEEPSLATE_BRICKS,
				new ItemStack(net.minecraft.block.AeroBlocks.CRACKED_DEEPSLATE_BRICKS), 0.1F);
		this.addSmeltingRecipeForBlock(net.minecraft.block.AeroBlocks.DEEPSLATE_TILES,
				new ItemStack(net.minecraft.block.AeroBlocks.CRACKED_DEEPSLATE_TILES), 0.1F);
		// Aero Client (Minecraft 1.20) batch 5
		this.addSmeltingRecipeForBlock(net.minecraft.block.AeroBlocks.POLISHED_BLACKSTONE_BRICKS,
				new ItemStack(net.minecraft.block.AeroBlocks.CRACKED_POLISHED_BLACKSTONE_BRICKS), 0.1F);

		// Aero Client (Minecraft 1.20) batch 9: kelp dries, sea pickles make lime dye
		this.addSmeltingRecipeForBlock(net.minecraft.block.AeroOceanBlocks.KELP,
				new ItemStack(net.minecraft.item.AeroItems.DRIED_KELP), 0.1F);
		this.addSmeltingRecipeForBlock(net.minecraft.block.AeroOceanBlocks.SEA_PICKLE,
				new ItemStack(Items.DYE, 1, EnumDyeColor.LIME.getDyeDamage()), 0.1F);

		for (java.util.Map.Entry<Block, Block> e : net.minecraft.block.AeroBlocks.DEEPSLATE_ORES.entrySet()) {
			ItemStack fromStone = this.getSmeltingResult(new ItemStack(e.getKey()));

			if (!fromStone.func_190926_b()) {
				this.addSmeltingRecipeForBlock(e.getValue(), fromStone.copy(),
						this.getSmeltingExperience(fromStone));
			}
		}
	}

	/**
	 * Adds a smelting recipe, where the input item is an instance of Block.
	 */
	public void addSmeltingRecipeForBlock(Block input, ItemStack stack, float experience) {
		this.addSmelting(Item.getItemFromBlock(input), stack, experience);
	}

	/**
	 * Adds a smelting recipe using an Item as the input item.
	 */
	public void addSmelting(Item input, ItemStack stack, float experience) {
		this.addSmeltingRecipe(new ItemStack(input, 1, 32767), stack, experience);
	}

	/**
	 * Adds a smelting recipe using an ItemStack as the input for the recipe.
	 */
	public void addSmeltingRecipe(ItemStack input, ItemStack stack, float experience) {
		this.smeltingList.put(input, stack);
		this.experienceList.put(stack, Float.valueOf(experience));
	}

	/**
	 * Returns the smelting result of an item.
	 */
	public ItemStack getSmeltingResult(ItemStack stack) {
		// Aero Client (Minecraft 1.20 batch 18): the world's data pack smelting recipes first
		AeroPackRecipes.Cooking pack = AeroPackRecipes.cooking("smelting", stack);
		return pack != null ? pack.out : this.aeroOwnResult(stack);
	}

	/** The game's own smelting result (no data pack recipes), for smokers and blast furnaces. */
	public ItemStack aeroOwnResult(ItemStack stack) {
		for (Entry<ItemStack, ItemStack> entry : this.smeltingList.entrySet()) {
			if (this.compareItemStacks(stack, entry.getKey())) {
				return entry.getValue();
			}
		}

		return ItemStack.field_190927_a;
	}

	/**
	 * Compares two itemstacks to ensure that they are the same. This checks both
	 * the item and the metadata of the item.
	 */
	private boolean compareItemStacks(ItemStack stack1, ItemStack stack2) {
		return stack2.getItem() == stack1.getItem()
				&& (stack2.getMetadata() == 32767 || stack2.getMetadata() == stack1.getMetadata());
	}

	public Map<ItemStack, ItemStack> getSmeltingList() {
		return this.smeltingList;
	}

	public float getSmeltingExperience(ItemStack stack) {
		float pack = AeroPackRecipes.experience(stack); // (batch 18)

		if (pack >= 0.0F) {
			return pack;
		}

		for (Entry<ItemStack, Float> entry : this.experienceList.entrySet()) {
			if (this.compareItemStacks(stack, entry.getKey())) {
				return ((Float) entry.getValue()).floatValue();
			}
		}

		return 0.0F;
	}
}
