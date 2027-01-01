package net.minecraft.entity.passive;

import java.util.Arrays;
import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.IMerchant;
import net.minecraft.entity.INpc;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAIFollowGolem;
import net.minecraft.entity.ai.EntityAIHarvestFarmland;
import net.minecraft.entity.ai.EntityAILookAtTradePlayer;
import net.minecraft.entity.ai.EntityAIMoveIndoors;
import net.minecraft.entity.ai.EntityAIMoveTowardsRestriction;
import net.minecraft.entity.ai.EntityAIOpenDoor;
import net.minecraft.entity.ai.EntityAIPlay;
import net.minecraft.entity.ai.EntityAIRestrictOpenDoor;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITradePlayer;
import net.minecraft.entity.ai.EntityAIVillagerInteract;
import net.minecraft.entity.ai.EntityAIVillagerMate;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.ai.EntityAIWatchClosest2;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.monster.EntityEvoker;
import net.minecraft.entity.monster.EntityVex;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.potion.PotionEffect;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Team;
import net.minecraft.stats.StatList;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.Tuple;
import net.minecraft.util.datafix.DataFixer;
import net.minecraft.util.datafix.DataFixesManager;
import net.minecraft.util.datafix.FixTypes;
import net.minecraft.util.datafix.IDataFixer;
import net.minecraft.util.datafix.IDataWalker;
import net.minecraft.util.datafix.walkers.ItemStackDataLists;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.village.Village;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapData;
import net.minecraft.world.storage.MapDecoration;
import net.minecraft.world.storage.loot.LootTableList;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class EntityVillager extends EntityAgeable implements INpc, IMerchant {
	private static final Logger field_190674_bx = LogManager.getLogger();
	private static final DataParameter<Integer> PROFESSION = EntityDataManager.<Integer>createKey(13,
			DataSerializers.VARINT);
	private int randomTickDivider;
	private boolean isMating;
	private boolean isPlaying;
	Village villageObj;
	@Nullable

	/** This villager's current customer. */
	private EntityPlayer buyingPlayer;
	@Nullable

	/** Initialises the MerchantRecipeList.java */
	private MerchantRecipeList buyingList;
	private int timeUntilReset;

	/** addDefaultEquipmentAndRecipies is called if this is true */
	private boolean needsInitilization;
	private boolean isWillingToMate;
	private int wealth;

	/** Last player to trade with this villager, used for aggressivity. */
	private String lastBuyingPlayer;
	private int careerId;

	/** This is the EntityVillager's career level value */
	private int careerLevel;
	private boolean isLookingForHome;
	private boolean areAdditionalTasksSet;
	private final InventoryBasic villagerInventory;

	/**
	 * A multi-dimensional array mapping the various professions, careers and career
	 * levels that a Villager may offer
	 */
	private static List<List<? extends Object>> DEFAULT_TRADE_LIST_MAP = null;

	public static void bootstrap() {
		DEFAULT_TRADE_LIST_MAP = Arrays.asList(
				Arrays.asList(Arrays.asList(Arrays.asList(
						new EntityVillager.EmeraldForItems(Items.WHEAT, new EntityVillager.PriceInfo(18, 22)),
						new EntityVillager.EmeraldForItems(Items.POTATO, new EntityVillager.PriceInfo(15, 19)),
						new EntityVillager.EmeraldForItems(Items.CARROT,
								new EntityVillager.PriceInfo(15, 19)),
						new EntityVillager.ListItemForEmeralds(Items.BREAD, new EntityVillager.PriceInfo(-4, -2))),
						Arrays.asList(
								// (Aero Client, 1.20: plain pumpkins)
								new EntityVillager.EmeraldForItems(Item.getItemFromBlock(net.minecraft.block.AeroBlocks16.PUMPKIN),
										new EntityVillager.PriceInfo(8, 13)),
								new EntityVillager.ListItemForEmeralds(Items.PUMPKIN_PIE,
										new EntityVillager.PriceInfo(-3, -2))),
						Arrays.asList(
								new EntityVillager.EmeraldForItems(Item.getItemFromBlock(Blocks.MELON_BLOCK),
										new EntityVillager.PriceInfo(7, 12)),
								new EntityVillager.ListItemForEmeralds(Items.APPLE,
										new EntityVillager.PriceInfo(-7, -5))),
						Arrays.asList(
								new EntityVillager.ListItemForEmeralds(Items.COOKIE,
										new EntityVillager.PriceInfo(-10, -6)),
								new EntityVillager.ListItemForEmeralds(Items.CAKE,
										new EntityVillager.PriceInfo(1, 1)))),
						Arrays.asList(Arrays.asList(
								new EntityVillager.EmeraldForItems(Items.STRING, new EntityVillager.PriceInfo(15, 20)),
								new EntityVillager.EmeraldForItems(Items.COAL, new EntityVillager.PriceInfo(16, 24)),
								new EntityVillager.ItemAndEmeraldToItem(Items.FISH, new EntityVillager.PriceInfo(6, 6),
										Items.COOKED_FISH, new EntityVillager.PriceInfo(6, 6))),
								Arrays.asList(new EntityVillager.ListEnchantedItemForEmeralds(Items.FISHING_ROD,
										new EntityVillager.PriceInfo(7, 8)))),
						Arrays.asList(
								Arrays.asList(
										new EntityVillager.EmeraldForItems(Item.getItemFromBlock(Blocks.WOOL),
												new EntityVillager.PriceInfo(16, 22)),
										new EntityVillager.ListItemForEmeralds(Items.SHEARS,
												new EntityVillager.PriceInfo(3, 4))),
								Arrays.asList(
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL)),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 1),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 2),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 3),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 4),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 5),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 6),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 7),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 8),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 9),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 10),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 11),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 12),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 13),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 14),
												new EntityVillager.PriceInfo(1, 2)),
										new EntityVillager.ListItemForEmeralds(
												new ItemStack(Item.getItemFromBlock(Blocks.WOOL), 1, 15),
												new EntityVillager.PriceInfo(1, 2)))),
						Arrays.asList(Arrays.asList(
								new EntityVillager.EmeraldForItems(Items.STRING, new EntityVillager.PriceInfo(15, 20)),
								new EntityVillager.ListItemForEmeralds(Items.ARROW,
										new EntityVillager.PriceInfo(-12, -8))),
								Arrays.asList(
										new EntityVillager.ListItemForEmeralds(Items.BOW,
												new EntityVillager.PriceInfo(2, 3)),
										new EntityVillager.ItemAndEmeraldToItem(Item.getItemFromBlock(Blocks.GRAVEL),
												new EntityVillager.PriceInfo(10, 10), Items.FLINT,
												new EntityVillager.PriceInfo(6, 10))))),
				Arrays.asList(
						Arrays.asList(Arrays.asList(
								new EntityVillager.EmeraldForItems(Items.PAPER, new EntityVillager.PriceInfo(24, 36)),
								new EntityVillager.ListEnchantedBookForEmeralds()),
								Arrays.asList(
										new EntityVillager.EmeraldForItems(Items.BOOK,
												new EntityVillager.PriceInfo(8, 10)),
										new EntityVillager.ListItemForEmeralds(Items.COMPASS,
												new EntityVillager.PriceInfo(10, 12)),
										new EntityVillager.ListItemForEmeralds(Item.getItemFromBlock(Blocks.BOOKSHELF),
												new EntityVillager.PriceInfo(3, 4))),
								Arrays.asList(
										new EntityVillager.EmeraldForItems(Items.WRITTEN_BOOK,
												new EntityVillager.PriceInfo(2, 2)),
										new EntityVillager.ListItemForEmeralds(Items.CLOCK,
												new EntityVillager.PriceInfo(10, 12)),
										new EntityVillager.ListItemForEmeralds(Item.getItemFromBlock(Blocks.GLASS),
												new EntityVillager.PriceInfo(-5, -3))),
								Arrays.asList(new EntityVillager.ListEnchantedBookForEmeralds()),
								Arrays.asList(new EntityVillager.ListEnchantedBookForEmeralds()),
								Arrays.asList(new EntityVillager.ListItemForEmeralds(Items.NAME_TAG,
										new EntityVillager.PriceInfo(20, 22)))),
						Arrays.asList(
								Arrays.asList(new EntityVillager.EmeraldForItems(Items.PAPER,
										new EntityVillager.PriceInfo(24, 36))),
								Arrays.asList(new EntityVillager.EmeraldForItems(Items.COMPASS,
										new EntityVillager.PriceInfo(1, 1))),
								Arrays.asList(new EntityVillager.ListItemForEmeralds(Items.MAP,
										new EntityVillager.PriceInfo(7, 11))),
								Arrays.asList(
										new EntityVillager.TreasureMapForEmeralds(new EntityVillager.PriceInfo(12, 20),
												"Monument", MapDecoration.Type.MONUMENT),
										new EntityVillager.TreasureMapForEmeralds(new EntityVillager.PriceInfo(16, 28),
												"Mansion", MapDecoration.Type.MANSION)))),
				Arrays.asList(Arrays.asList(Arrays.asList(
						new EntityVillager.EmeraldForItems(Items.ROTTEN_FLESH, new EntityVillager.PriceInfo(36, 40)),
						new EntityVillager.EmeraldForItems(Items.GOLD_INGOT, new EntityVillager.PriceInfo(8, 10))),
						Arrays.asList(
								new EntityVillager.ListItemForEmeralds(Items.REDSTONE,
										new EntityVillager.PriceInfo(-4, -1)),
								new EntityVillager.ListItemForEmeralds(
										new ItemStack(Items.DYE, 1, EnumDyeColor.BLUE.getDyeDamage()),
										new EntityVillager.PriceInfo(-2, -1))),
						Arrays.asList(
								new EntityVillager.ListItemForEmeralds(Items.ENDER_PEARL,
										new EntityVillager.PriceInfo(4, 7)),
								new EntityVillager.ListItemForEmeralds(Item.getItemFromBlock(Blocks.GLOWSTONE),
										new EntityVillager.PriceInfo(-3, -1))),
						Arrays.asList(new EntityVillager.ListItemForEmeralds(Items.EXPERIENCE_BOTTLE,
								new EntityVillager.PriceInfo(3, 11))))),
				Arrays.asList(
						Arrays.asList(Arrays.asList(
								new EntityVillager.EmeraldForItems(Items.COAL, new EntityVillager.PriceInfo(16, 24)),
								new EntityVillager.ListItemForEmeralds(Items.IRON_HELMET,
										new EntityVillager.PriceInfo(4, 6))),
								Arrays.asList(
										new EntityVillager.EmeraldForItems(Items.IRON_INGOT,
												new EntityVillager.PriceInfo(7, 9)),
										new EntityVillager.ListItemForEmeralds(Items.IRON_CHESTPLATE,
												new EntityVillager.PriceInfo(10, 14))),
								Arrays.asList(
										new EntityVillager.EmeraldForItems(Items.DIAMOND,
												new EntityVillager.PriceInfo(3, 4)),
										new EntityVillager.ListEnchantedItemForEmeralds(Items.DIAMOND_CHESTPLATE,
												new EntityVillager.PriceInfo(16, 19))),
								Arrays.asList(
										new EntityVillager.ListItemForEmeralds(Items.CHAINMAIL_BOOTS,
												new EntityVillager.PriceInfo(5, 7)),
										new EntityVillager.ListItemForEmeralds(Items.CHAINMAIL_LEGGINGS,
												new EntityVillager.PriceInfo(9, 11)),
										new EntityVillager.ListItemForEmeralds(Items.CHAINMAIL_HELMET,
												new EntityVillager.PriceInfo(5, 7)),
										new EntityVillager.ListItemForEmeralds(Items.CHAINMAIL_CHESTPLATE,
												new EntityVillager.PriceInfo(11, 15)))),
						Arrays.asList(Arrays.asList(
								new EntityVillager.EmeraldForItems(Items.COAL, new EntityVillager.PriceInfo(16, 24)),
								new EntityVillager.ListItemForEmeralds(Items.IRON_AXE,
										new EntityVillager.PriceInfo(6, 8))),
								Arrays.asList(
										new EntityVillager.EmeraldForItems(Items.IRON_INGOT,
												new EntityVillager.PriceInfo(7, 9)),
										new EntityVillager.ListEnchantedItemForEmeralds(Items.IRON_SWORD,
												new EntityVillager.PriceInfo(9, 10))),
								Arrays.asList(
										new EntityVillager.EmeraldForItems(Items.DIAMOND,
												new EntityVillager.PriceInfo(3, 4)),
										new EntityVillager.ListEnchantedItemForEmeralds(Items.DIAMOND_SWORD,
												new EntityVillager.PriceInfo(12, 15)),
										new EntityVillager.ListEnchantedItemForEmeralds(Items.DIAMOND_AXE,
												new EntityVillager.PriceInfo(9, 12)))),
						Arrays.asList(Arrays.asList(
								new EntityVillager.EmeraldForItems(Items.COAL, new EntityVillager.PriceInfo(16, 24)),
								new EntityVillager.ListEnchantedItemForEmeralds(Items.IRON_SHOVEL,
										new EntityVillager.PriceInfo(5, 7))),
								Arrays.asList(
										new EntityVillager.EmeraldForItems(Items.IRON_INGOT,
												new EntityVillager.PriceInfo(7, 9)),
										new EntityVillager.ListEnchantedItemForEmeralds(Items.IRON_PICKAXE,
												new EntityVillager.PriceInfo(9, 11))),
								Arrays.asList(
										new EntityVillager.EmeraldForItems(Items.DIAMOND,
												new EntityVillager.PriceInfo(3, 4)),
										new EntityVillager.ListEnchantedItemForEmeralds(Items.DIAMOND_PICKAXE,
												new EntityVillager.PriceInfo(12, 15))))),
				Arrays.asList(Arrays.asList(Arrays.asList(
						new EntityVillager.EmeraldForItems(Items.PORKCHOP, new EntityVillager.PriceInfo(14, 18)),
						new EntityVillager.EmeraldForItems(Items.CHICKEN, new EntityVillager.PriceInfo(14, 18))),
						Arrays.asList(
								new EntityVillager.EmeraldForItems(Items.COAL, new EntityVillager.PriceInfo(16, 24)),
								new EntityVillager.ListItemForEmeralds(Items.COOKED_PORKCHOP,
										new EntityVillager.PriceInfo(-7, -5)),
								new EntityVillager.ListItemForEmeralds(Items.COOKED_CHICKEN,
										new EntityVillager.PriceInfo(-8, -6)))),
						Arrays.asList(Arrays.asList(
								new EntityVillager.EmeraldForItems(Items.LEATHER, new EntityVillager.PriceInfo(9, 12)),
								new EntityVillager.ListItemForEmeralds(Items.LEATHER_LEGGINGS,
										new EntityVillager.PriceInfo(2, 4))),
								Arrays.asList(new EntityVillager.ListEnchantedItemForEmeralds(Items.LEATHER_CHESTPLATE,
										new EntityVillager.PriceInfo(7, 12))),
								Arrays.asList(new EntityVillager.ListItemForEmeralds(Items.SADDLE,
										new EntityVillager.PriceInfo(8, 10))))),
				Arrays.asList(new EntityVillager.ITradeList[0][]), Arrays.asList(), aeroMasonCareers());
		aeroAddTrades();
	}

	/** Aero (1.20): the mason's trades (2 of each level's, picked at random like 1.20). */
	private static List<?> aeroMasonCareers() {
		Item stone = Item.getItemFromBlock(Blocks.STONE);
		java.util.List<EntityVillager.ITradeList> l4 = new java.util.ArrayList<EntityVillager.ITradeList>();
		l4.add(new AeroTrade(new ItemStack(Items.QUARTZ, 12), new ItemStack(Items.EMERALD)));
		Block[] glazed = { Blocks.WHITE_GLAZED_TERRACOTTA, Blocks.ORANGE_GLAZED_TERRACOTTA, Blocks.MAGENTA_GLAZED_TERRACOTTA,
				Blocks.LIGHT_BLUE_GLAZED_TERRACOTTA, Blocks.YELLOW_GLAZED_TERRACOTTA, Blocks.LIME_GLAZED_TERRACOTTA,
				Blocks.PINK_GLAZED_TERRACOTTA, Blocks.GRAY_GLAZED_TERRACOTTA, Blocks.SILVER_GLAZED_TERRACOTTA,
				Blocks.CYAN_GLAZED_TERRACOTTA, Blocks.PURPLE_GLAZED_TERRACOTTA, Blocks.BLUE_GLAZED_TERRACOTTA,
				Blocks.BROWN_GLAZED_TERRACOTTA, Blocks.GREEN_GLAZED_TERRACOTTA, Blocks.RED_GLAZED_TERRACOTTA,
				Blocks.BLACK_GLAZED_TERRACOTTA };

		for (int c = 0; c < 16; ++c) {
			l4.add(new AeroTrade(new ItemStack(Items.EMERALD), new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, c)));
			l4.add(new AeroTrade(new ItemStack(Items.EMERALD), new ItemStack(glazed[c])));
		}

		java.util.List<EntityVillager.ITradeList> l3 = new java.util.ArrayList<EntityVillager.ITradeList>();
		l3.add(new AeroTrade(new ItemStack(stone, 16, 1), new ItemStack(Items.EMERALD)));
		l3.add(new AeroTrade(new ItemStack(stone, 16, 5), new ItemStack(Items.EMERALD)));
		l3.add(new AeroTrade(new ItemStack(stone, 16, 3), new ItemStack(Items.EMERALD)));
		l3.add(new AeroTrade(new ItemStack(Items.EMERALD), new ItemStack(stone, 4, 6)));
		l3.add(new AeroTrade(new ItemStack(Items.EMERALD), new ItemStack(stone, 4, 4)));
		l3.add(new AeroTrade(new ItemStack(Items.EMERALD), new ItemStack(stone, 4, 2)));

		if (net.minecraft.block.AeroBlocks11b.DRIPSTONE_BLOCK != null) {
			l3.add(new AeroTrade(new ItemStack(Items.EMERALD), new ItemStack(net.minecraft.block.AeroBlocks11b.DRIPSTONE_BLOCK, 4)));
		}

		return Arrays.asList(Arrays.asList(
				Arrays.asList(new AeroTrade(new ItemStack(Items.CLAY_BALL, 10), new ItemStack(Items.EMERALD)),
						new AeroTrade(new ItemStack(Items.EMERALD), new ItemStack(Items.BRICK, 10))),
				Arrays.asList(new AeroTrade(new ItemStack(stone, 20, 0), new ItemStack(Items.EMERALD)),
						new AeroTrade(new ItemStack(Items.EMERALD), new ItemStack(Blocks.STONEBRICK, 4, 3))),
				Arrays.asList(new AeroPick(2, l3)),
				Arrays.asList(new AeroPick(2, l4)),
				Arrays.asList(new AeroTrade(new ItemStack(Items.EMERALD), new ItemStack(Blocks.QUARTZ_BLOCK, 1, 2)),
						new AeroTrade(new ItemStack(Items.EMERALD), new ItemStack(Blocks.QUARTZ_BLOCK, 1, 0)))));
	}

	/** Aero (1.20): a fixed trade. */
	static class AeroTrade implements EntityVillager.ITradeList {
		private final ItemStack buy, sell;

		AeroTrade(ItemStack buy, ItemStack sell) {
			this.buy = buy;
			this.sell = sell;
		}

		public void func_190888_a(IMerchant merchant, MerchantRecipeList list, EaglercraftRandom rand) {
			list.add(new MerchantRecipe(this.buy.copy(), this.sell.copy()));
		}
	}

	/** Aero (1.20): n of these trades, picked at random (1.20's addOffersFromItemListings). */
	static class AeroPick implements EntityVillager.ITradeList {
		private final int n;
		private final List<EntityVillager.ITradeList> options;

		AeroPick(int n, List<EntityVillager.ITradeList> options) {
			this.n = n;
			this.options = options;
		}

		public void func_190888_a(IMerchant merchant, MerchantRecipeList list, EaglercraftRandom rand) {
			java.util.List<EntityVillager.ITradeList> left = new java.util.ArrayList<EntityVillager.ITradeList>(this.options);

			for (int i = 0; i < this.n && !left.isEmpty(); ++i) {
				left.remove(rand.nextInt(left.size())).func_190888_a(merchant, list, rand);
			}
		}
	}

	/** Aero (1.20): smiths sell the bell (apprentice), cartographers the globe banner pattern (master). */
	private static void aeroAddTrades() {
		if (net.minecraft.block.AeroBlocks11.BELL != null) {
			Item bell = Item.getItemFromBlock(net.minecraft.block.AeroBlocks11.BELL);

			for (int career = 0; career < 3; ++career) {
				aeroAddTrade(3, career, 1, new EntityVillager.ListItemForEmeralds(bell, new EntityVillager.PriceInfo(36, 36)));
			}
		}

		// 1.14: the leatherworker sells leather horse armor (6 emeralds)
		if (net.minecraft.item.AeroItems.LEATHER_HORSE_ARMOR != null) {
			aeroAddTrade(4, 1, 2, new EntityVillager.ListItemForEmeralds(net.minecraft.item.AeroItems.LEATHER_HORSE_ARMOR,
					new EntityVillager.PriceInfo(6, 6)));
		}

		if (net.minecraft.item.AeroItems.GLOBE_BANNER_PATTERN != null) {
			aeroAddTrade(1, 1, -1, new EntityVillager.ListItemForEmeralds(net.minecraft.item.AeroItems.GLOBE_BANNER_PATTERN,
					new EntityVillager.PriceInfo(8, 8)));
		}
	}

	/** Tests: a profession's careers (each a list of levels, each a list of trades). */
	public static Object aeroTradeList(int profession) {
		return DEFAULT_TRADE_LIST_MAP.get(profession);
	}

	private static void aeroAddTrade(int profession, int career, int level, EntityVillager.ITradeList trade) {
		List careers = (List) DEFAULT_TRADE_LIST_MAP.get(profession);
		List levels = (List) careers.get(career);
		int l = level < 0 ? levels.size() - 1 : level;
		List trades = new java.util.ArrayList((List) levels.get(l));
		trades.add(trade);
		levels.set(l, trades);
	}

	/** Aero (1.20): this villager's job site (a job block), or null. */
	public BlockPos aeroJobSite;
	private boolean aeroKeepCareer;

	public int aeroCareer() {
		return this.careerId;
	}

	// ---- Aero Client (1.20): villager types (their clothes, by biome), and what the client draws

	public static final String[] AERO_TYPES = { "plains", "desert", "jungle", "savanna", "snow", "swamp", "taiga" };
	public static final String[] AERO_JOBS = { "none", "armorer", "butcher", "cartographer", "cleric", "farmer", "fisherman",
			"fletcher", "leatherworker", "librarian", "mason", "nitwit", "shepherd", "toolsmith", "weaponsmith" };
	private static final DataParameter<Integer> AERO_TYPE = EntityDataManager.<Integer>createKey(15, DataSerializers.VARINT);
	private static final DataParameter<Integer> AERO_JOB = EntityDataManager.<Integer>createKey(16, DataSerializers.VARINT);
	private static final DataParameter<Integer> AERO_LEVEL = EntityDataManager.<Integer>createKey(17, DataSerializers.VARINT);

	/** 1.20's VillagerType.byBiome, in 1.12 biomes. */
	public static int aeroTypeForBiome(@Nullable net.minecraft.world.biome.Biome b) {
		if (b == null) {
			return 0;
		}

		switch (net.minecraft.world.biome.Biome.getIdForBiome(b)) {
		case 2: case 17: case 37: case 38: case 39: case 130: case 165: case 166: case 167:
			return 1; // desert (and badlands)
		case 21: case 22: case 23: case 149: case 151:
			return 2; // jungle
		case 35: case 36: case 163: case 164:
			return 3; // savanna
		case 10: case 11: case 12: case 13: case 26: case 30: case 31: case 140: case 158:
			return 4; // snow
		case 6: case 134:
			return 5; // swamp
		case 3: case 5: case 19: case 20: case 32: case 33: case 34: case 131: case 133: case 160: case 161: case 162:
			return 6; // taiga (and windswept hills)
		default:
			return 0; // plains
		}
	}

	public int aeroType() {
		return MathHelper.clamp(this.dataManager.get(AERO_TYPE).intValue(), 0, AERO_TYPES.length - 1);
	}

	public void setAeroType(int t) {
		this.dataManager.set(AERO_TYPE, Integer.valueOf(MathHelper.clamp(t, 0, AERO_TYPES.length - 1)));
	}

	/** The job the client draws (AERO_JOBS), and its level badge (1-5). */
	public int aeroJob() {
		return MathHelper.clamp(this.dataManager.get(AERO_JOB).intValue(), 0, AERO_JOBS.length - 1);
	}

	public int aeroLevel() {
		return MathHelper.clamp(this.dataManager.get(AERO_LEVEL).intValue(), 1, 5);
	}

	/** A 1.12 profession and career as a 1.20 job (AERO_JOBS); a career not yet picked counts as its first. */
	public static int aeroJobIndex(int profession, int career) {
		String n = aeroCareerName(profession, career == 0 ? 1 : career);
		int i = n == null ? -1 : java.util.Arrays.asList(AERO_JOBS).indexOf(n);
		return Math.max(i, 0);
	}

	private void aeroSyncLooks() {
		int job = aeroJobIndex(this.getProfession(), this.careerId);

		if (this.dataManager.get(AERO_JOB).intValue() != job) {
			this.dataManager.set(AERO_JOB, Integer.valueOf(job));
		}

		int level = MathHelper.clamp(this.careerLevel, 1, 5);

		if (this.dataManager.get(AERO_LEVEL).intValue() != level) {
			this.dataManager.set(AERO_LEVEL, Integer.valueOf(level));
		}
	}

	/** What a zombie villager keeps of the villager it was (1.20 keeps its job, trades and type). */
	public NBTTagCompound aeroVillagerData() {
		NBTTagCompound t = new NBTTagCompound();
		t.setInteger("Career", this.careerId);
		t.setInteger("CareerLevel", this.careerLevel);
		t.setInteger("AeroType", this.aeroType());
		t.setInteger("Xp", this.aeroXp);
		t.setTag("Gossips", this.aeroGossips.write());

		if (this.buyingList != null) {
			t.setTag("Offers", this.buyingList.getRecipiesAsTags());
		}

		return t;
	}

	public void aeroApplyVillagerData(NBTTagCompound t) {
		if (t == null) {
			return;
		}

		if (t.hasKey("Career")) {
			this.careerId = t.getInteger("Career");
			this.careerLevel = t.getInteger("CareerLevel");
		}

		this.setAeroType(t.getInteger("AeroType"));
		this.aeroXp = t.getInteger("Xp");
		this.aeroGossips.read(t.getTagList("Gossips", 10));

		if (t.hasKey("Offers", 10)) {
			this.buyingList = new MerchantRecipeList(t.getCompoundTag("Offers"));
		}
	}

	/** This villager's job by its 1.20 name (armorer, butcher, ...), "nitwit", or null. */
	@Nullable
	public String aeroCareerName() {
		return aeroCareerName(this.getProfession(), this.careerId);
	}

	@Nullable
	public static String aeroCareerName(int profession, int careerId) {
		switch (profession) {
		case 0:
			return careerId == 1 ? "farmer" : careerId == 2 ? "fisherman" : careerId == 3 ? "shepherd"
					: careerId == 4 ? "fletcher" : null;
		case 1:
			return careerId == 1 ? "librarian" : careerId == 2 ? "cartographer" : null;
		case 2:
			return "cleric";
		case 3:
			return careerId == 1 ? "armorer" : careerId == 2 ? "weaponsmith" : careerId == 3 ? "toolsmith" : null;
		case 4:
			return careerId == 1 ? "butcher" : careerId == 2 ? "leatherworker" : null;
		case 5:
			return "nitwit";
		case MASON:
			return "mason";
		default:
			return null;
		}
	}

	// ---- Aero Client (1.20): trading like 1.14+ (levels and XP, restocking at the job block, demand, reputation)

	/** The villager's trading XP (levels at 10, 70, 150 and 250). */
	public int aeroXp;
	private boolean aeroLevelUpPending;
	public long aeroLastRestock, aeroLastRestockCheckDay;
	public int aeroRestocksToday;
	public final AeroGossips aeroGossips = new AeroGossips();
	private long aeroLastGossipDecay;

	/** 1.20's updateSpecialPrices: reputation (times each trade's multiplier) and Hero of the Village. */
	private void aeroUpdateSpecialPrices(EntityPlayer player) {
		this.aeroResetSpecialPrices();

		if (player == null || this.buyingList == null) {
			return;
		}

		int reputation = this.aeroGossips.reputation(player.getUniqueID());

		if (reputation != 0) {
			for (MerchantRecipe r : this.buyingList) {
				r.aeroSpecialPrice += -MathHelper.floor((float) reputation * r.aeroPriceMultiplier);
			}
		}

		net.minecraft.potion.PotionEffect hero = net.minecraft.init.AeroPotions.HERO_OF_THE_VILLAGE == null ? null
				: player.getActivePotionEffect(net.minecraft.init.AeroPotions.HERO_OF_THE_VILLAGE);

		if (hero != null) {
			double share = 0.3D + 0.0625D * hero.getAmplifier();

			for (MerchantRecipe r : this.buyingList) {
				int off = (int) Math.floor(share * (double) r.aeroBaseItemToBuy().func_190916_E());
				r.aeroSpecialPrice += -Math.max(off, 1);
			}
		}
	}

	private void aeroResetSpecialPrices() {
		if (this.buyingList != null) {
			for (MerchantRecipe r : this.buyingList) {
				r.aeroSpecialPrice = 0;
			}
		}
	}

	/** The first price of a trade without any discount or demand (for the harness). */
	public int aeroBasePrice(MerchantRecipe r) {
		return r.aeroBaseItemToBuy().func_190916_E();
	}

	/** This villager's 1.20 level (1 Novice - 5 Master). */
	public int aeroTradeLevel() {
		return MathHelper.clamp(this.careerLevel, 1, 5);
	}

	/** 1.20's shouldIncreaseLevel. */
	public boolean aeroShouldIncreaseLevel() {
		int level = this.aeroTradeLevel();
		return level < 5 && this.aeroXp >= AeroTrades.maxXp(level);
	}

	/** 1.20's increaseMerchantCareer: the next level and 2 of its trades. */
	public void aeroIncreaseLevel() {
		if (this.careerLevel >= 5) {
			return;
		}

		this.careerLevel = Math.max(this.careerLevel, 1) + 1;

		if (this.buyingList == null) {
			this.buyingList = new MerchantRecipeList();
		}

		this.aeroAddLevelTrades(this.aeroCareerName(), this.careerLevel);
	}

	private void aeroAddLevelTrades(@Nullable String job, int level) {
		if (job == null || this.buyingList == null) {
			return;
		}

		List<MerchantRecipe> add = new java.util.ArrayList<MerchantRecipe>();
		AeroTrades.addOffers(this, add, AeroTrades.listings(job, level), 2, this.rand);
		this.buyingList.addAll(add);
	}

	/** 1.20's shouldRestock (asked while working at the job block). */
	public boolean aeroShouldRestock() {
		long now = this.world.getTotalWorldTime();
		boolean reset = now > this.aeroLastRestock + 12000L;
		long day = this.world.getWorldTime();

		if (this.aeroLastRestockCheckDay > 0L) {
			reset |= day / 24000L > this.aeroLastRestockCheckDay / 24000L;
		}

		this.aeroLastRestockCheckDay = day;

		if (reset) {
			this.aeroLastRestock = now;
			this.aeroRestocksToday = 0;
		}

		boolean allowed = this.aeroRestocksToday == 0 || this.aeroRestocksToday < 2 && now > this.aeroLastRestock + 2400L;
		boolean needs = false;

		if (this.buyingList != null) {
			for (MerchantRecipe r : this.buyingList) {
				needs |= r.getToolUses() > 0;
			}
		}

		return allowed && needs;
	}

	/** 1.20's restock: demand updated, every trade back in stock. */
	public void aeroRestock() {
		if (this.buyingList != null) {
			for (MerchantRecipe r : this.buyingList) {
				r.aeroUpdateDemand();
			}

			for (MerchantRecipe r : this.buyingList) {
				r.aeroResetUses();
			}
		}

		this.aeroResendOffers();
		this.aeroLastRestock = this.world.getTotalWorldTime();
		++this.aeroRestocksToday;
	}

	private void aeroResendOffers() {
		if (this.buyingPlayer instanceof EntityPlayerMP
				&& this.buyingPlayer.openContainer instanceof net.minecraft.inventory.ContainerMerchant) {
			((EntityPlayerMP) this.buyingPlayer).aeroSendTrades(this);
		}
	}

	/** 1.20's ZOMBIE_VILLAGER_CURED reputation event: the player who cured it is liked a lot. */
	public void aeroCuredBy(net.lax1dude.eaglercraft.EaglercraftUUID player) {
		this.aeroGossips.add(player, AeroGossips.Type.MAJOR_POSITIVE, 20);
		this.aeroGossips.add(player, AeroGossips.Type.MINOR_POSITIVE, 25);
	}

	/** 1.20: a villager can change jobs until someone trades with it. */
	public boolean aeroNeverTraded() {
		if (this.careerLevel > 1 || this.aeroXp > 0) {
			return false;
		}

		if (this.buyingList != null) {
			for (MerchantRecipe r : this.buyingList) {
				if (r.getToolUses() > 0) {
					return false;
				}
			}
		}

		return true;
	}

	/** Takes a job (from a job block): new profession, career and first trades. */
	public void aeroTakeJob(int profession, int career) {
		boolean wasFarmer = this.getProfession() == 0;
		this.setProfession(profession);
		this.careerId = career;
		this.careerLevel = 0;
		this.aeroXp = 0;
		this.buyingList = null;
		this.aeroKeepCareer = true;
		this.populateBuyingList();
		this.aeroKeepCareer = false;

		if (profession == 0 && !wasFarmer && !this.isChild()) {
			this.tasks.addTask(6, new EntityAIHarvestFarmland(this, 0.6D));
		}
	}


	// ---------------------------------------------------------------- Aero Client (1.20): village life

	/** 1.20's jobless villager (takes any job block) and the mason (the stonecutter's job). */
	public static final int UNEMPLOYED = 6, MASON = 7;

	/** The bed this villager sleeps in, while it sleeps (seen by the client for its pose). */
	private static final DataParameter<com.google.common.base.Optional<BlockPos>> AERO_SLEEPING = EntityDataManager
			.<com.google.common.base.Optional<BlockPos>>createKey(14, DataSerializers.OPTIONAL_BLOCK_POS);

	/** 1.20's brain memories: home (bed), meeting point (bell), a job block it's walking to. */
	public BlockPos aeroHome, aeroMeeting, aeroPotentialJob;
	public long aeroLastSlept = -1L, aeroLastWoken = -1L, aeroGolemSeen = -100000L, aeroLastGossip = -100000L;
	/** 1.20's food level (breeding eats 12 points: bread 4, carrot, potato and beetroot 1). */
	public int aeroFoodLevel;
	private long aeroNextAcquire, aeroPanicUntil, aeroLastWorkCheck, aeroCelebrateUntil, aeroPotentialSince;
	private final java.util.Map<BlockPos, Long> aeroFailedPoi = new java.util.HashMap<BlockPos, Long>();
	/** What it's doing now (for the harness and the schedule task): idle, work, meet, rest, play, hide, pre_raid. */
	public String aeroActivity = "idle";

	private net.minecraft.world.AeroPoi aeroPoi() {
		return net.minecraft.world.AeroPoi.get(this.world);
	}

	@Nullable
	public BlockPos aeroSleepingPos() {
		return this.dataManager.get(AERO_SLEEPING).orNull();
	}

	public boolean aeroIsSleeping() {
		return this.dataManager.get(AERO_SLEEPING).isPresent();
	}

	/** 1.20's Schedule.VILLAGER_DEFAULT / VILLAGER_BABY at this time of day. */
	public String aeroScheduledActivity() {
		int t = (int) (this.world.getWorldTime() % 24000L);

		if (this.isChild()) {
			return t < 10 || t >= 12000 ? "rest" : t < 3000 ? "idle" : t < 6000 ? "play" : t < 10000 ? "idle" : "play";
		}

		return t < 10 || t >= 12000 ? "rest" : t < 2000 ? "idle" : t < 9000 ? "work" : t < 11000 ? "meet" : "idle";
	}

	/** The raid this villager is in, if any (1.20's SetRaidStatus). */
	@Nullable
	public net.minecraft.world.AeroRaids.Raid aeroRaid() {
		net.minecraft.world.AeroRaids.Raid raid = net.minecraft.world.AeroRaids.get(this.world).getRaidAt(new BlockPos(this));
		return raid != null && !raid.isStopped() ? raid : null;
	}

	/** 1.20's activity: the raid ones first, then the schedule's. */
	private String aeroComputeActivity() {
		net.minecraft.world.AeroRaids.Raid raid = this.aeroRaid();

		if (raid != null) {
			if (raid.isVictory()) {
				return "celebrate";
			}

			if (!raid.isLoss()) {
				return raid.getGroupsSpawned() > 0 && !raid.isBetweenWaves() ? "hide" : "pre_raid";
			}
		}

		return this.aeroScheduledActivity();
	}

	/** Every tick on the server: 1.20's sensors and core behaviours (claims, jobs, golems). */
	private void aeroBrainTick() {
		long now = this.world.getTotalWorldTime();
		net.minecraft.world.AeroPoi poi = this.aeroPoi();
		this.aeroActivity = this.aeroComputeActivity();

		if (this.aeroIsSleeping()) {
			BlockPos bed = this.aeroSleepingPos();

			if (!"rest".equals(this.aeroActivity) || !(this.world.getBlockState(bed).getBlock() instanceof net.minecraft.block.BlockBed)
					|| !poi.exists(bed, net.minecraft.world.AeroPoi.Type.HOME)) {
				this.aeroStopSleeping();
			}

			return;
		}

		// ValidateNearbyPoi: a claimed block that's gone is forgotten
		if ((now + this.getEntityId()) % 20L == 0L) {
			if (this.aeroHome != null && !poi.exists(this.aeroHome, net.minecraft.world.AeroPoi.Type.HOME)) {
				this.aeroHome = null;
			}

			if (this.aeroMeeting != null && !poi.exists(this.aeroMeeting, net.minecraft.world.AeroPoi.Type.MEETING)) {
				this.aeroMeeting = null;
			}

			if (this.aeroJobSite != null && !this.aeroIsJobSiteFor(this.aeroJobSite)) {
				if (poi.exists(this.aeroJobSite, null) && poi.get(this.aeroJobSite).type.isJobSite()) {
					poi.release(this.aeroJobSite);
				}

				this.aeroJobSite = null;
			}

			if (this.aeroPotentialJob != null) {
				net.minecraft.world.AeroPoi.Record r = poi.get(this.aeroPotentialJob);

				if (r == null || !r.type.isJobSite() || now - this.aeroPotentialSince > 1200L) {
					// (GoToPotentialJobSite gives up after a minute)
					if (r != null) {
						poi.release(this.aeroPotentialJob);
					}

					this.aeroPotentialJob = null;
				}
			}

			// ResetProfession: a villager nobody traded with, without its job block, loses the job
			int p = this.getProfession();

			if (this.aeroJobSite == null && p != UNEMPLOYED && p != 5 && this.aeroNeverTraded() && !this.isChild()) {
				this.aeroBecomeUnemployed();
			}
		}

		// AcquirePoi (home for all, meeting point and job block for grown-ups)
		if (now >= this.aeroNextAcquire) {
			this.aeroNextAcquire = now + 20L + this.rand.nextInt(20);
			this.aeroAcquire(poi, now);
		}

		// AssignProfessionFromJobSite: close enough to the job block it's walking to
		if (this.aeroPotentialJob != null && this.getDistanceSqToCenter(this.aeroPotentialJob) <= 4.0D) {
			net.minecraft.world.AeroPoi.Record r = poi.get(this.aeroPotentialJob);

			if (r != null && r.type.isJobSite()) {
				this.aeroJobSite = this.aeroPotentialJob;
				this.aeroPotentialJob = null;

				if (this.getProfession() == UNEMPLOYED) {
					this.aeroTakeJob(r.type.profession, r.type.career);
				}

				this.world.setEntityState(this, (byte) 14);
			}
		}

		// GolemSensor (every 10 seconds): a golem within 16 blocks
		if ((now + this.getEntityId()) % 200L == 0L
				&& !this.world.getEntitiesWithinAABB(net.minecraft.entity.monster.EntityIronGolem.class,
						this.getEntityBoundingBox().expandXyz(16.0D)).isEmpty()) {
			this.aeroGolemSeen = now;
		}

		// VillagerHostilesSensor / VillagerPanicTrigger: scared villagers call a golem
		if ((now + this.getEntityId()) % 20L == 0L && this.aeroSeesHostile()) {
			this.aeroPanicUntil = now + 100L;
		}

		if (this.getAITarget() != null && this.ticksExisted - this.getRevengeTimer() < 100) {
			this.aeroPanicUntil = Math.max(this.aeroPanicUntil, now + 20L);
		}

		if (now < this.aeroPanicUntil && now % 100L == 0L) {
			this.aeroSpawnGolemIfNeeded(3);
		}

		// WorkAtPoi: at its job block in work time, now and then it works (with the job's sound)
		if ("work".equals(this.aeroActivity) && this.aeroJobSite != null && now - this.aeroLastWorkCheck >= 300L
				&& this.rand.nextInt(2) == 0) {
			this.aeroLastWorkCheck = now;

			if (this.getDistanceSqToCenter(this.aeroJobSite) <= 3.0D) {
				if (this.aeroShouldRestock()) {
					this.aeroRestock(); // (1.20: restocks at its job block, up to twice a day)
				}

				SoundEvent s = net.minecraft.entity.ai.EntityAIAeroJobSite.workSound(this.getProfession(), this.careerId);

				if (s != null) {
					this.world.playSound(null, this.aeroJobSite, s, net.minecraft.util.SoundCategory.NEUTRAL, 1.0F, 1.0F);
				}
			}
		}

		// RingBell (before the raid's first wave): a villager at the bell rings it
		if ("pre_raid".equals(this.aeroActivity) && this.aeroMeeting != null && this.rand.nextFloat() <= 0.95F
				&& this.getDistanceSqToCenter(this.aeroMeeting) <= 9.0D && (now + this.getEntityId()) % 40L == 0L) {
			IBlockState bell = this.world.getBlockState(this.aeroMeeting);

			if (bell.getBlock() instanceof net.minecraft.block.BlockBell) {
				((net.minecraft.block.BlockBell) bell.getBlock()).ring(this.world, this.aeroMeeting, null);
			}
		}

		// CelebrateVillagersSurvivedRaid: fireworks
		if ("celebrate".equals(this.aeroActivity)) {
			if (this.aeroCelebrateUntil < now - 600L) {
				this.aeroCelebrateUntil = now + 600L;
			}

			if (now < this.aeroCelebrateUntil) {
				if (this.rand.nextInt(100) == 0) {
					this.playSound(net.minecraft.init.AeroSounds.VILLAGER_CELEBRATE, this.getSoundVolume(), this.getSoundPitch());
				}

				if (this.rand.nextInt(200) == 0 && this.world.canSeeSky(new BlockPos(this).up())) {
					this.aeroLaunchFirework();
				}
			}
		}
	}

	/** A block that holds a claim only exists as the POI of its own job here. */
	private boolean aeroIsJobSiteFor(BlockPos pos) {
		net.minecraft.world.AeroPoi.Record r = this.aeroPoi().get(pos);
		return r != null && r.type.isJobSite()
				&& (r.type.profession == this.getProfession() && r.type.career == this.careerId || this.getProfession() == UNEMPLOYED);
	}

	/** 1.20's ResetProfession. */
	private void aeroBecomeUnemployed() {
		this.setProfession(UNEMPLOYED);
		this.careerId = 0;
		this.careerLevel = 0;
		this.buyingList = new MerchantRecipeList();
	}

	/** 1.20's AcquirePoi: up to 5 of the closest free ones within 48 blocks, the first it can walk to. */
	private void aeroAcquire(net.minecraft.world.AeroPoi poi, long now) {
		boolean adult = !this.isChild();

		if (this.aeroHome == null) {
			BlockPos p = this.aeroClaim(poi, now, t -> t == net.minecraft.world.AeroPoi.Type.HOME);

			if (p != null) {
				this.aeroHome = p;
				this.world.setEntityState(this, (byte) 14);
			}
		}

		if (adult && this.aeroMeeting == null) {
			BlockPos p = this.aeroClaim(poi, now, t -> t == net.minecraft.world.AeroPoi.Type.MEETING);

			if (p != null) {
				this.aeroMeeting = p;
				this.world.setEntityState(this, (byte) 14);
			}
		}

		int prof = this.getProfession();

		if (adult && this.aeroJobSite == null && this.aeroPotentialJob == null && prof != 5) {
			final net.minecraft.world.AeroPoi.Type own = net.minecraft.world.AeroPoi.Type.jobSiteFor(prof, this.careerId);
			BlockPos p = this.aeroClaim(poi, now, t -> t.isJobSite() && (prof == UNEMPLOYED || t == own));

			if (p != null) {
				this.aeroPotentialJob = p;
				this.aeroPotentialSince = now;
			}
		}
	}

	@Nullable
	private BlockPos aeroClaim(net.minecraft.world.AeroPoi poi, long now, com.google.common.base.Predicate<net.minecraft.world.AeroPoi.Type> types) {
		java.util.Iterator<java.util.Map.Entry<BlockPos, Long>> it = this.aeroFailedPoi.entrySet().iterator();

		while (it.hasNext()) {
			if (it.next().getValue().longValue() <= now) {
				it.remove();
			}
		}

		int tried = 0;

		for (net.minecraft.world.AeroPoi.Record r : poi.closestFirst(types, new BlockPos(this), 48,
				net.minecraft.world.AeroPoi.Occupancy.HAS_SPACE)) {
			if (this.aeroFailedPoi.containsKey(r.pos)) {
				continue;
			}

			if (++tried > 5) {
				break;
			}

			if (this.aeroCanReach(r.pos, r.type.validRange) && poi.take(r.pos)) {
				return r.pos;
			}

			this.aeroFailedPoi.put(r.pos, Long.valueOf(now + 200L + this.rand.nextInt(200)));
		}

		return null;
	}

	/** Can it walk to within range blocks of pos (1.20's path.canReach)? */
	public boolean aeroCanReach(BlockPos pos, int range) {
		if (this.getDistanceSqToCenter(pos) <= (range + 1.0D) * (range + 1.0D)) {
			return true;
		}

		net.minecraft.pathfinding.Path path = this.getNavigator().getPathToPos(pos);

		if (path == null) {
			return false;
		}

		net.minecraft.pathfinding.PathPoint end = path.getFinalPathPoint();
		return end != null && Math.abs(end.xCoord - pos.getX()) <= range + 1 && Math.abs(end.yCoord - pos.getY()) <= range + 1
				&& Math.abs(end.zCoord - pos.getZ()) <= range + 1;
	}

	/** Gives back everything it claimed (1.20: when it dies). */
	public void aeroReleaseAll() {
		if (this.world.isRemote) {
			return;
		}

		net.minecraft.world.AeroPoi poi = this.aeroPoi();

		for (BlockPos p : new BlockPos[] { this.aeroHome, this.aeroMeeting, this.aeroJobSite, this.aeroPotentialJob }) {
			if (p != null) {
				poi.release(p);
			}
		}

		this.aeroHome = this.aeroMeeting = this.aeroJobSite = this.aeroPotentialJob = null;
	}

	/** 1.20's VillagerHostilesSensor: a hostile mob it can see within that mob's range. */
	private boolean aeroSeesHostile() {
		for (EntityLiving e : this.world.getEntitiesWithinAABB(EntityLiving.class, this.getEntityBoundingBox().expandXyz(15.0D))) {
			float range = aeroHostileRange(e);

			if (range > 0.0F && e.isEntityAlive() && this.getDistanceSqToEntity(e) <= range * range && this.canEntityBeSeen(e)) {
				return true;
			}
		}

		return false;
	}

	/** 1.20's VillagerHostilesSensor.ACCEPTABLE_DISTANCE_FROM_HOSTILES (0 for anything else). */
	public static float aeroHostileRange(Entity e) {
		if (e instanceof net.minecraft.entity.monster.EntityPillager) {
			return 15.0F;
		} else if (e instanceof EntityEvoker || e instanceof net.minecraft.entity.monster.EntityIllusionIllager
				|| e instanceof net.minecraft.entity.monster.EntityRavager) {
			return 12.0F;
		} else if (e instanceof EntityVindicator) {
			return 10.0F;
		} else if (e instanceof EntityZombie && !(e instanceof net.minecraft.entity.monster.EntityPigZombie) || e instanceof EntityVex) {
			return 8.0F; // (zombies, husks, drowned and zombie villagers)
		}

		return 0.0F;
	}

	/** 1.20's Villager.wantsToSpawnGolem: slept in the last day and saw no golem lately. */
	public boolean aeroWantsToSpawnGolem(long now) {
		return this.aeroLastSlept >= 0L && now - this.aeroLastSlept < 24000L && now - this.aeroGolemSeen >= 600L;
	}

	/** 1.20's Villager.spawnGolemIfNeeded: enough villagers nearby that want a golem make one. */
	public void aeroSpawnGolemIfNeeded(int minVillagers) {
		long now = this.world.getTotalWorldTime();

		if (!this.aeroWantsToSpawnGolem(now)) {
			return;
		}

		List<EntityVillager> list = this.world.getEntitiesWithinAABB(EntityVillager.class,
				this.getEntityBoundingBox().expand(10.0D, 10.0D, 10.0D));
		int want = 0;

		for (EntityVillager v : list) {
			if (v.aeroWantsToSpawnGolem(now) && ++want >= 5) {
				break;
			}
		}

		this.aeroGolemTry = "wanted by " + want + " at " + now;

		if (want >= minVillagers) {
			net.minecraft.entity.monster.EntityIronGolem g = aeroTrySpawnGolem(this.world, new BlockPos(this), this.rand);
			this.aeroGolemTry += g != null ? ", made" : ", no room";

			if (g != null) {
				for (EntityVillager v : list) {
					v.aeroGolemSeen = now;
				}
			}
		}
	}

	/** 1.20's SpawnUtil.trySpawnMob for golems (LEGACY_IRON_GOLEM): 10 tries within 8 across and 6 up or down. */
	@Nullable
	public static net.minecraft.entity.monster.EntityIronGolem aeroTrySpawnGolem(World world, BlockPos at, EaglercraftRandom rand) {
		for (int i = 0; i < 10; ++i) {
			int x = at.getX() + rand.nextInt(17) - 8;
			int z = at.getZ() + rand.nextInt(17) - 8;

			for (int y = at.getY() + 6; y >= at.getY() - 6; --y) {
				BlockPos p = new BlockPos(x, y, z);
				IBlockState below = world.getBlockState(p.down());
				IBlockState here = world.getBlockState(p);
				Block b = below.getBlock();

				if (b == Blocks.WEB || b == Blocks.CACTUS || b == Blocks.GLASS_PANE || b == Blocks.STAINED_GLASS_PANE
						|| b == Blocks.STAINED_GLASS || b instanceof net.minecraft.block.BlockLeaves || b == Blocks.ICE
						|| b == Blocks.TNT || b == Blocks.GLOWSTONE || b == Blocks.BEACON || b == Blocks.SEA_LANTERN
						|| b == Blocks.FROSTED_ICE || b == Blocks.GLASS || !below.getMaterial().isSolid()
						|| !(here.getMaterial() == net.minecraft.block.material.Material.AIR || here.getMaterial().isLiquid())) {
					continue;
				}

				net.minecraft.entity.monster.EntityIronGolem golem = new net.minecraft.entity.monster.EntityIronGolem(world);
				golem.setLocationAndAngles(x + 0.5D, y, z + 0.5D, rand.nextFloat() * 360.0F, 0.0F);

				if (world.getCollisionBoxes(golem, golem.getEntityBoundingBox()).isEmpty()
						&& !world.containsAnyLiquid(golem.getEntityBoundingBox())) {
					golem.onInitialSpawn(world.getDifficultyForLocation(p), null);
					world.spawnEntityInWorld(golem);
					return golem;
				}

				break;
			}
		}

		return null;
	}

	/** 1.20's Villager.gossip (from a chat with another villager): may make a golem (5 villagers). */
	public void aeroGossip(EntityVillager other) {
		long now = this.world.getTotalWorldTime();

		if ((now < this.aeroLastGossip || now >= this.aeroLastGossip + 1200L)
				&& (now < other.aeroLastGossip || now >= other.aeroLastGossip + 1200L)) {
			this.aeroLastGossip = now;
			other.aeroLastGossip = now;
			this.aeroGossips.transferFrom(other.aeroGossips, this.rand, 10);
			other.aeroGossips.transferFrom(this.aeroGossips, other.rand, 10);
			this.aeroSpawnGolemIfNeeded(5);
		}
	}

	private void aeroLaunchFirework() {
		NBTTagCompound explosion = new NBTTagCompound();
		explosion.setByte("Type", (byte) this.rand.nextInt(3));
		explosion.setIntArray("Colors", new int[] { EnumDyeColor.byMetadata(this.rand.nextInt(16)).func_193350_e() });
		NBTTagList explosions = new NBTTagList();
		explosions.appendTag(explosion);
		NBTTagCompound fireworks = new NBTTagCompound();
		fireworks.setTag("Explosions", explosions);
		fireworks.setByte("Flight", (byte) (this.rand.nextInt(3) + 1));
		ItemStack stack = new ItemStack(Items.FIREWORKS);
		NBTTagCompound tag = new NBTTagCompound();
		tag.setTag("Fireworks", fireworks);
		stack.setTagCompound(tag);
		this.world.spawnEntityInWorld(new net.minecraft.entity.item.EntityFireworkRocket(this.world, this.posX,
				this.posY + this.getEyeHeight(), this.posZ, stack));
	}

	// ---- sleeping (1.20's SleepInBed / WakeUp)

	/** Lies down in its bed (1.20's LivingEntity.startSleeping). */
	public void aeroStartSleeping(BlockPos bed) {
		IBlockState st = this.world.getBlockState(bed);

		if (st.getBlock() instanceof net.minecraft.block.BlockBed) {
			this.world.setBlockState(bed, st.withProperty(net.minecraft.block.BlockBed.OCCUPIED, Boolean.valueOf(true)), 3);
		}

		this.dataManager.set(AERO_SLEEPING, com.google.common.base.Optional.of(bed));
		this.getNavigator().clearPathEntity();
		this.setPosition(bed.getX() + 0.5D, bed.getY() + 0.6875D, bed.getZ() + 0.5D);
		this.motionX = this.motionY = this.motionZ = 0.0D;
		this.aeroLastSlept = this.world.getTotalWorldTime();
	}

	/** Gets up next to its bed (1.20's stopSleeping). */
	public void aeroStopSleeping() {
		BlockPos bed = this.aeroSleepingPos();
		this.dataManager.set(AERO_SLEEPING, com.google.common.base.Optional.<BlockPos>absent());

		if (bed == null) {
			return;
		}

		IBlockState st = this.world.getBlockState(bed);

		if (st.getBlock() instanceof net.minecraft.block.BlockBed) {
			this.world.setBlockState(bed, st.withProperty(net.minecraft.block.BlockBed.OCCUPIED, Boolean.valueOf(false)), 3);
			BlockPos out = net.minecraft.block.BlockBed.getSafeExitLocation(this.world, bed, 0);

			if (out != null) {
				this.setPosition(out.getX() + 0.5D, out.getY() + 0.1D, out.getZ() + 0.5D);
			}
		} else {
			this.setPosition(bed.getX() + 0.5D, bed.getY() + 0.6D, bed.getZ() + 0.5D);
		}

		this.aeroLastWoken = this.world.getTotalWorldTime();
	}

	/** 1.20's SleepInBed conditions: its own bed, within 2 blocks, nobody in it. */
	public boolean aeroTrySleep() {
		BlockPos bed = this.aeroHome;

		if (bed == null || this.isRiding() || this.getDistanceSqToCenter(bed) > 4.0D) {
			return false;
		}

		IBlockState st = this.world.getBlockState(bed);

		if (!(st.getBlock() instanceof net.minecraft.block.BlockBed) || st.getValue(net.minecraft.block.BlockBed.OCCUPIED).booleanValue()) {
			return false;
		}

		this.aeroStartSleeping(bed);
		return true;
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		if (!this.world.isRemote && this.aeroIsSleeping() && !this.isEntityInvulnerable(source)) {
			this.aeroStopSleeping(); // (1.20: being hurt wakes it up)
		}

		return super.attackEntityFrom(source, amount);
	}

	public void onLivingUpdate() {
		if (!this.world.isRemote) {
			this.aeroSyncLooks();
		}

		BlockPos bed = this.aeroIsSleeping() ? this.aeroSleepingPos() : null;

		if (bed != null) {
			this.motionX = this.motionY = this.motionZ = 0.0D;
			this.moveForward = this.moveStrafing = 0.0F;
			this.isJumping = false;
		}

		super.onLivingUpdate();

		if (bed != null && !this.world.isRemote && this.aeroIsSleeping()) {
			this.setPosition(bed.getX() + 0.5D, bed.getY() + 0.6875D, bed.getZ() + 0.5D);
		}
	}

	// ---- breeding (1.20's VillagerMakeLove)

	public static int aeroFoodPoints(Item item) {
		return item == Items.BREAD ? 4 : item == Items.POTATO || item == Items.CARROT || item == Items.BEETROOT ? 1 : 0;
	}

	public int aeroFoodPointsInInventory() {
		int n = 0;

		for (int i = 0; i < this.villagerInventory.getSizeInventory(); ++i) {
			ItemStack s = this.villagerInventory.getStackInSlot(i);
			n += aeroFoodPoints(s.getItem()) * s.func_190916_E();
		}

		return n;
	}

	/** 1.20's Villager.canBreed. */
	public boolean aeroCanBreed() {
		return this.aeroFoodLevel + this.aeroFoodPointsInInventory() >= 12 && !this.aeroIsSleeping() && this.getGrowingAge() == 0;
	}

	/** 1.20's eatAndDigestFood: eats until it has 12 food points, then uses 12. */
	public void aeroEatAndDigestFood() {
		for (int i = 0; i < this.villagerInventory.getSizeInventory() && this.aeroFoodLevel < 12; ++i) {
			ItemStack s = this.villagerInventory.getStackInSlot(i);
			int pts = aeroFoodPoints(s.getItem());

			while (pts > 0 && !s.func_190926_b() && this.aeroFoodLevel < 12) {
				this.aeroFoodLevel += pts;
				this.villagerInventory.decrStackSize(i, 1);
				s = this.villagerInventory.getStackInSlot(i);
			}
		}

		this.aeroFoodLevel -= 12;
	}

	/** Takes a free bed (one it can walk to) for a baby (1.20's takeVacantBed). */
	@Nullable
	public BlockPos aeroTakeVacantBed() {
		net.minecraft.world.AeroPoi poi = this.aeroPoi();

		for (net.minecraft.world.AeroPoi.Record r : poi.closestFirst(t -> t == net.minecraft.world.AeroPoi.Type.HOME,
				new BlockPos(this), 48, net.minecraft.world.AeroPoi.Occupancy.HAS_SPACE)) {
			if (this.aeroCanReach(r.pos, 1) && poi.take(r.pos)) {
				return r.pos;
			}
		}

		return null;
	}

	private String aeroGolemTry = "";

	/** For the harness: why it does or doesn't call a golem. */
	public String aeroGolemDebug() {
		long now = this.world.getTotalWorldTime();
		return "panic " + (now < this.aeroPanicUntil) + ", wants " + this.aeroWantsToSpawnGolem(now) + ", sees " + this.aeroSeesHostile()
				+ ", slept " + (this.aeroLastSlept < 0 ? -1 : now - this.aeroLastSlept) + ", last try " + this.aeroGolemTry;
	}

	/** 1.20's names of the claims, for the harness. */
	public String aeroClaims() {
		return "home " + (this.aeroHome == null ? "-" : this.aeroHome.getX() + "," + this.aeroHome.getY() + "," + this.aeroHome.getZ())
				+ ", meeting " + (this.aeroMeeting == null ? "-" : this.aeroMeeting.getX() + "," + this.aeroMeeting.getY() + "," + this.aeroMeeting.getZ())
				+ ", job " + (this.aeroJobSite == null ? "-" : this.aeroJobSite.getX() + "," + this.aeroJobSite.getY() + "," + this.aeroJobSite.getZ());
	}

	public EntityVillager(World worldIn) {
		this(worldIn, 0);
	}

	public EntityVillager(World worldIn, int professionId) {
		super(worldIn);
		this.villagerInventory = new InventoryBasic("Items", false, 8);
		this.setProfession(professionId);
		this.setSize(0.6F, 1.95F);
		((PathNavigateGround) this.getNavigator()).setBreakDoors(true);
		this.setCanPickUpLoot(true);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, EntityZombie.class, 8.0F, 0.6D, 0.6D));
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, EntityEvoker.class, 12.0F, 0.8D, 0.8D));
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, EntityVindicator.class, 8.0F, 0.8D, 0.8D));
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, EntityVex.class, 8.0F, 0.6D, 0.6D));
		// Aero Client (1.20): villagers also run from pillagers, illusioners and ravagers
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, net.minecraft.entity.monster.EntityPillager.class, 15.0F, 0.8D, 0.8D));
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, net.minecraft.entity.monster.EntityIllusionIllager.class, 12.0F, 0.8D, 0.8D));
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, net.minecraft.entity.monster.EntityRavager.class, 12.0F, 0.8D, 0.8D));
		this.tasks.addTask(1, new EntityAITradePlayer(this));
		this.tasks.addTask(1, new EntityAILookAtTradePlayer(this));
		// Aero Client (1.20): no more 1.12 door villages (staying indoors, the village's edge, mating season):
		// beds, the bell and job blocks instead (its schedule), and breeding needs a free bed
		this.tasks.addTask(2, new net.minecraft.entity.ai.EntityAIAeroVillagerSchedule(this));
		this.tasks.addTask(4, new EntityAIOpenDoor(this, true));
		this.tasks.addTask(6, new net.minecraft.entity.ai.EntityAIAeroVillagerMakeLove(this));
		this.tasks.addTask(7, new EntityAIFollowGolem(this));
		this.tasks.addTask(9, new EntityAIWatchClosest2(this, EntityPlayer.class, 3.0F, 1.0F));
		this.tasks.addTask(9, new EntityAIVillagerInteract(this));
		this.tasks.addTask(9, new net.minecraft.entity.ai.EntityAIAeroVillageStroll(this, 0.6D)); // (1.20: stays by its village)
		this.tasks.addTask(10, new EntityAIWatchClosest(this, EntityLiving.class, 8.0F));
		this.tasks.addTask(7, new net.minecraft.entity.ai.EntityAIAeroHeroGift(this)); // (1.20: gifts for a hero)
	}

	private void setAdditionalAItasks() {
		if (!this.areAdditionalTasksSet) {
			this.areAdditionalTasksSet = true;

			if (this.isChild()) {
				this.tasks.addTask(8, new EntityAIPlay(this, 0.32D));
			} else if (this.getProfession() == 0) {
				this.tasks.addTask(6, new EntityAIHarvestFarmland(this, 0.6D));
			}
		}
	}

	/**
	 * This is called when Entity's growing age timer reaches 0 (negative values are
	 * considered as a child, positive as an adult)
	 */
	protected void onGrowingAdult() {
		if (this.getProfession() == 0) {
			this.tasks.addTask(8, new EntityAIHarvestFarmland(this, 0.6D));
		}

		super.onGrowingAdult();
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.5D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48.0D); // (1.20: finds beds 48 blocks away)
	}

	protected void updateAITasks() {
		this.aeroBrainTick();

		if (this.aeroIsSleeping()) {
			return; // (asleep: nothing else)
		}

		if (--this.randomTickDivider <= 0) {
			BlockPos blockpos = new BlockPos(this);
			this.world.getVillageCollection().addToVillagerPositionList(blockpos);
			this.randomTickDivider = 70 + this.rand.nextInt(50);
			this.villageObj = this.world.getVillageCollection().getNearestVillage(blockpos, 32);
			this.detachHome(); // (1.20: not kept inside a 1.12 door village)

			if (this.villageObj != null) {
				if (this.isLookingForHome) {
					this.isLookingForHome = false;
					this.villageObj.setDefaultPlayerReputation(5);
				}
			}
		}

		// (1.20: a villager that has enough XP goes up a level 2 seconds after the trading ends)
		if (!this.isTrading() && this.timeUntilReset > 0) {
			--this.timeUntilReset;

			if (this.timeUntilReset <= 0) {
				if (this.aeroLevelUpPending) {
					this.aeroIncreaseLevel();
					this.aeroLevelUpPending = false;
				}

				this.needsInitilization = false;
				this.addPotionEffect(new PotionEffect(MobEffects.REGENERATION, 200, 0));
			}
		}

		// (1.20: gossip fades once a day)
		long gossipNow = this.world.getTotalWorldTime();

		if (this.aeroLastGossipDecay == 0L) {
			this.aeroLastGossipDecay = gossipNow;
		} else if (gossipNow >= this.aeroLastGossipDecay + 24000L) {
			this.aeroGossips.decay();
			this.aeroLastGossipDecay = gossipNow;
		}

		super.updateAITasks();
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack itemstack = player.getHeldItem(hand);
		boolean flag = itemstack.getItem() == Items.NAME_TAG;

		if (flag) {
			itemstack.interactWithEntity(player, this, hand);
			return true;
		} else if (!this.func_190669_a(itemstack, this.getClass()) && this.isEntityAlive() && !this.isTrading()
				&& !this.isChild()) {
			if (this.buyingList == null) {
				this.populateBuyingList();
			}

			if (hand == EnumHand.MAIN_HAND) {
				player.addStat(StatList.TALKED_TO_VILLAGER);
			}

			if (!this.world.isRemote && !this.buyingList.isEmpty()) {
				this.setCustomer(player);
				player.displayVillagerTradeGui(this);
			} else if (this.buyingList.isEmpty()) {
				return super.processInteract(player, hand);
			}

			return true;
		} else {
			return super.processInteract(player, hand);
		}
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(PROFESSION, Integer.valueOf(0));
		this.dataManager.register(AERO_SLEEPING, com.google.common.base.Optional.<BlockPos>absent());
		this.dataManager.register(AERO_TYPE, Integer.valueOf(0));
		this.dataManager.register(AERO_JOB, Integer.valueOf(0));
		this.dataManager.register(AERO_LEVEL, Integer.valueOf(1));
	}

	public static void registerFixesVillager(DataFixer fixer) {
		EntityLiving.registerFixesMob(fixer, EntityVillager.class);
		fixer.registerWalker(FixTypes.ENTITY,
				new ItemStackDataLists(EntityVillager.class, new String[] { "Inventory" }));
		fixer.registerWalker(FixTypes.ENTITY, new IDataWalker() {
			public NBTTagCompound process(IDataFixer fixer, NBTTagCompound compound, int versionIn) {
				if (EntityList.func_191306_a(EntityVillager.class)
						.equals(new ResourceLocation(compound.getString("id"))) && compound.hasKey("Offers", 10)) {
					NBTTagCompound nbttagcompound = compound.getCompoundTag("Offers");

					if (nbttagcompound.hasKey("Recipes", 9)) {
						NBTTagList nbttaglist = nbttagcompound.getTagList("Recipes", 10);

						for (int i = 0; i < nbttaglist.tagCount(); ++i) {
							NBTTagCompound nbttagcompound1 = nbttaglist.getCompoundTagAt(i);
							DataFixesManager.processItemStack(fixer, nbttagcompound1, versionIn, "buy");
							DataFixesManager.processItemStack(fixer, nbttagcompound1, versionIn, "buyB");
							DataFixesManager.processItemStack(fixer, nbttagcompound1, versionIn, "sell");
							nbttaglist.set(i, nbttagcompound1);
						}
					}
				}

				return compound;
			}
		});
	}

	/**
	 * (abstract) Protected helper method to write subclass entity data to NBT.
	 */
	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("Profession", this.getProfession());
		compound.setInteger("Riches", this.wealth);
		compound.setInteger("Career", this.careerId);
		compound.setInteger("CareerLevel", this.careerLevel);
		compound.setBoolean("Willing", this.isWillingToMate);

		if (this.aeroJobSite != null) {
			compound.setIntArray("AeroJobSite",
					new int[] { this.aeroJobSite.getX(), this.aeroJobSite.getY(), this.aeroJobSite.getZ() });
		}

		// (1.20's brain memories)
		aeroSavePos(compound, "AeroHome", this.aeroHome);
		aeroSavePos(compound, "AeroMeeting", this.aeroMeeting);
		aeroSavePos(compound, "AeroPotentialJob", this.aeroPotentialJob);
		aeroSavePos(compound, "AeroSleeping", this.aeroSleepingPos());
		compound.setLong("AeroLastSlept", this.aeroLastSlept);
		compound.setLong("AeroLastWoken", this.aeroLastWoken);
		compound.setInteger("FoodLevel", this.aeroFoodLevel);
		compound.setInteger("AeroType", this.aeroType());

		if (this.buyingList != null) {
			compound.setTag("Offers", this.buyingList.getRecipiesAsTags()); // (base prices: discounts aren't kept)
		}

		// (1.20's trading XP, restocks and gossip)
		compound.setInteger("Xp", this.aeroXp);
		compound.setLong("LastRestock", this.aeroLastRestock);
		compound.setLong("LastRestockCheckDay", this.aeroLastRestockCheckDay);
		compound.setInteger("RestocksToday", this.aeroRestocksToday);
		compound.setLong("LastGossipDecay", this.aeroLastGossipDecay);
		compound.setTag("Gossips", this.aeroGossips.write());

		NBTTagList nbttaglist = new NBTTagList();

		for (int i = 0; i < this.villagerInventory.getSizeInventory(); ++i) {
			ItemStack itemstack = this.villagerInventory.getStackInSlot(i);

			if (!itemstack.func_190926_b()) {
				nbttaglist.appendTag(itemstack.writeToNBT(new NBTTagCompound()));
			}
		}

		compound.setTag("Inventory", nbttaglist);
	}

	/**
	 * (abstract) Protected helper method to read subclass entity data from NBT.
	 */
	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.setProfession(compound.getInteger("Profession"));
		this.wealth = compound.getInteger("Riches");
		this.careerId = compound.getInteger("Career");
		this.careerLevel = compound.getInteger("CareerLevel");
		this.isWillingToMate = compound.getBoolean("Willing");
		int[] site = compound.getIntArray("AeroJobSite");
		this.aeroJobSite = site.length == 3 ? new BlockPos(site[0], site[1], site[2]) : null;
		this.aeroHome = aeroLoadPos(compound, "AeroHome");
		this.aeroMeeting = aeroLoadPos(compound, "AeroMeeting");
		this.aeroPotentialJob = aeroLoadPos(compound, "AeroPotentialJob");
		BlockPos sleeping = aeroLoadPos(compound, "AeroSleeping");
		this.dataManager.set(AERO_SLEEPING, com.google.common.base.Optional.fromNullable(sleeping));
		this.aeroLastSlept = compound.hasKey("AeroLastSlept") ? compound.getLong("AeroLastSlept") : -1L;
		this.aeroLastWoken = compound.hasKey("AeroLastWoken") ? compound.getLong("AeroLastWoken") : -1L;
		this.aeroFoodLevel = compound.getInteger("FoodLevel");
		this.setAeroType(compound.getInteger("AeroType"));

		if (compound.hasKey("Offers", 10)) {
			NBTTagCompound nbttagcompound = compound.getCompoundTag("Offers");
			this.buyingList = new MerchantRecipeList(nbttagcompound);
		}

		this.aeroXp = compound.getInteger("Xp");
		this.aeroLastRestock = compound.getLong("LastRestock");
		this.aeroLastRestockCheckDay = compound.getLong("LastRestockCheckDay");
		this.aeroRestocksToday = compound.getInteger("RestocksToday");
		this.aeroLastGossipDecay = compound.getLong("LastGossipDecay");
		this.aeroGossips.read(compound.getTagList("Gossips", 10));

		NBTTagList nbttaglist = compound.getTagList("Inventory", 10);

		for (int i = 0; i < nbttaglist.tagCount(); ++i) {
			ItemStack itemstack = new ItemStack(nbttaglist.getCompoundTagAt(i));

			if (!itemstack.func_190926_b()) {
				this.villagerInventory.addItem(itemstack);
			}
		}

		this.setCanPickUpLoot(true);
		this.setAdditionalAItasks();
	}

	private static void aeroSavePos(NBTTagCompound compound, String key, @Nullable BlockPos p) {
		if (p != null) {
			compound.setIntArray(key, new int[] { p.getX(), p.getY(), p.getZ() });
		}
	}

	@Nullable
	private static BlockPos aeroLoadPos(NBTTagCompound compound, String key) {
		int[] a = compound.getIntArray(key);
		return a.length == 3 ? new BlockPos(a[0], a[1], a[2]) : null;
	}

	/**
	 * Determines if an entity can be despawned, used on idle far away entities
	 */
	protected boolean canDespawn() {
		return false;
	}

	protected SoundEvent getAmbientSound() {
		return this.isTrading() ? SoundEvents.ENTITY_VILLAGER_TRADING : SoundEvents.ENTITY_VILLAGER_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource p_184601_1_) {
		return SoundEvents.ENTITY_VILLAGER_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_VILLAGER_DEATH;
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return LootTableList.field_191184_at;
	}

	public void setProfession(int professionId) {
		this.dataManager.set(PROFESSION, Integer.valueOf(professionId));
	}

	public int getProfession() {
		return Math.max(((Integer) this.dataManager.get(PROFESSION)).intValue() % 8, 0); // (6 jobless, 7 mason: 1.20)
	}

	public boolean isMating() {
		return this.isMating;
	}

	public void setMating(boolean mating) {
		this.isMating = mating;
	}

	public void setPlaying(boolean playing) {
		this.isPlaying = playing;
	}

	public boolean isPlaying() {
		return this.isPlaying;
	}

	public void setRevengeTarget(@Nullable EntityLivingBase livingBase) {
		super.setRevengeTarget(livingBase);

		if (livingBase != null && !this.world.isRemote) {
			this.aeroGossips.add(livingBase.getUniqueID(), AeroGossips.Type.MINOR_NEGATIVE, 25); // (1.20: VILLAGER_HURT)
		}

		if (this.villageObj != null && livingBase != null) {
			this.villageObj.addOrRenewAgressor(livingBase);

			if (livingBase instanceof EntityPlayer) {
				int i = -1;

				if (this.isChild()) {
					i = -3;
				}

				this.villageObj.modifyPlayerReputation(livingBase.getName(), i);

				if (this.isEntityAlive()) {
					this.world.setEntityState(this, (byte) 13);
				}
			}
		}
	}

	/**
	 * Called when the mob's health reaches 0.
	 */
	public void onDeath(DamageSource cause) {
		if (!this.world.isRemote) {
			if (this.aeroIsSleeping()) {
				this.aeroStopSleeping();
			}

			this.aeroReleaseAll(); // (1.20: its bed, bell and job block are free again)
			Entity murderer = cause.getEntity();

			if (murderer != null) {
				// (1.20: the villagers who saw it remember the murderer)
				for (EntityVillager witness : this.world.getEntitiesWithinAABB(EntityVillager.class, this.getEntityBoundingBox().expandXyz(16.0D))) {
					if (witness != this && witness.canEntityBeSeen(this)) {
						witness.aeroGossips.add(murderer.getUniqueID(), AeroGossips.Type.MAJOR_NEGATIVE, 25);
					}
				}
			}
		}

		if (this.villageObj != null) {
			Entity entity = cause.getEntity();

			if (entity != null) {
				if (entity instanceof EntityPlayer) {
					this.villageObj.modifyPlayerReputation(entity.getName(), -2);
				} else if (entity instanceof IMob) {
					this.villageObj.endMatingSeason();
				}
			} else {
				EntityPlayer entityplayer = this.world.getClosestPlayerToEntity(this, 16.0D);

				if (entityplayer != null) {
					this.villageObj.endMatingSeason();
				}
			}
		}

		super.onDeath(cause);
	}

	public void setCustomer(@Nullable EntityPlayer player) {
		this.buyingPlayer = player;

		if (!this.world.isRemote) {
			this.aeroUpdateSpecialPrices(player); // (Aero Client, 1.20: reputation and Hero of the Village)
		}
	}

	@Nullable
	public EntityPlayer getCustomer() {
		return this.buyingPlayer;
	}

	public boolean isTrading() {
		return this.buyingPlayer != null;
	}

	/**
	 * Returns current or updated value of {@link #isWillingToMate}
	 */
	public boolean getIsWillingToMate(boolean updateFirst) {
		if (!this.isWillingToMate && updateFirst && this.hasEnoughFoodToBreed()) {
			boolean flag = false;

			for (int i = 0; i < this.villagerInventory.getSizeInventory(); ++i) {
				ItemStack itemstack = this.villagerInventory.getStackInSlot(i);

				if (!itemstack.func_190926_b()) {
					if (itemstack.getItem() == Items.BREAD && itemstack.func_190916_E() >= 3) {
						flag = true;
						this.villagerInventory.decrStackSize(i, 3);
					} else if ((itemstack.getItem() == Items.POTATO || itemstack.getItem() == Items.CARROT)
							&& itemstack.func_190916_E() >= 12) {
						flag = true;
						this.villagerInventory.decrStackSize(i, 12);
					}
				}

				if (flag) {
					this.world.setEntityState(this, (byte) 18);
					this.isWillingToMate = true;
					break;
				}
			}
		}

		return this.isWillingToMate;
	}

	public void setIsWillingToMate(boolean isWillingToMate) {
		this.isWillingToMate = isWillingToMate;
	}

	public void useRecipe(MerchantRecipe recipe) {
		recipe.incrementToolUses();
		this.livingSoundTime = -this.getTalkInterval();
		this.playSound(SoundEvents.ENTITY_VILLAGER_YES, this.getSoundVolume(), this.getSoundPitch());
		int i = 3 + this.rand.nextInt(4);
		// (1.20: the villager gets the trade's XP; enough of it and it goes up a level when the trading ends)
		this.aeroXp += recipe.aeroXp;
		this.lastBuyingPlayer = this.buyingPlayer != null ? this.buyingPlayer.getName() : null;

		if (this.aeroShouldIncreaseLevel()) {
			this.timeUntilReset = 40;
			this.aeroLevelUpPending = true;
			i += 5;
		}

		if (recipe.getToolUses() == 1 || this.rand.nextInt(5) == 0) {
			this.isWillingToMate = true;
		}

		if (this.buyingPlayer != null && !this.world.isRemote) {
			this.aeroGossips.add(this.buyingPlayer.getUniqueID(), AeroGossips.Type.TRADING, 2);
		}

		if (recipe.getItemToBuy().getItem() == Items.EMERALD) {
			this.wealth += recipe.getItemToBuy().func_190916_E();
		}

		if (recipe.getRewardsExp()) {
			this.world.spawnEntityInWorld(new EntityXPOrb(this.world, this.posX, this.posY + 0.5D, this.posZ, i));
		}

		if (this.buyingPlayer instanceof EntityPlayerMP) {
			CriteriaTriggers.field_192138_r.func_192234_a((EntityPlayerMP) this.buyingPlayer, this,
					recipe.getItemToSell());

			// Aero Client (Minecraft 1.20): Star Trader, a trade at the top of the world
			if (this.buyingPlayer.posY >= net.minecraft.advancements.AeroAdvancements.TOP) {
				net.minecraft.advancements.critereon.AeroEventTrigger.fire(this.buyingPlayer, "adventure/trade_at_world_height");
			}
		}
	}

	/**
	 * Notifies the merchant of a possible merchantrecipe being fulfilled or not.
	 * Usually, this is just a sound byte being played depending if the suggested
	 * itemstack is not null.
	 */
	public void verifySellingItem(ItemStack stack) {
		if (!this.world.isRemote && this.livingSoundTime > -this.getTalkInterval() + 20) {
			this.livingSoundTime = -this.getTalkInterval();
			this.playSound(stack.func_190926_b() ? SoundEvents.ENTITY_VILLAGER_NO : SoundEvents.ENTITY_VILLAGER_YES,
					this.getSoundVolume(), this.getSoundPitch());
		}
	}

	@Nullable
	public MerchantRecipeList getRecipes(EntityPlayer player) {
		if (this.buyingList == null) {
			this.populateBuyingList();
		}

		return this.buyingList;
	}

	/** 1.20's updateTrades: the job's trades of its level (2 of each level's, at random). */
	private void populateBuyingList() {
		if (this.buyingList == null) {
			this.buyingList = new MerchantRecipeList();
		}

		int careers = ((List<?>) DEFAULT_TRADE_LIST_MAP.get(this.getProfession())).size();

		if (careers == 0) {
			// (jobless villagers and nitwits: no trades)
			this.careerId = 0;
			this.careerLevel = 0;
			return;
		}

		if (this.careerId <= 0 || this.careerId > careers) {
			this.careerId = this.rand.nextInt(careers) + 1;
		}

		String job = this.aeroCareerName();

		if (this.careerLevel <= 0) {
			this.careerLevel = 1;
			this.aeroAddLevelTrades(job, 1);
		} else if (this.buyingList.isEmpty()) {
			for (int level = 1; level <= Math.min(this.careerLevel, 5); ++level) {
				this.aeroAddLevelTrades(job, level);
			}
		}
	}

	public void setRecipes(@Nullable MerchantRecipeList recipeList) {
	}

	public World func_190670_t_() {
		return this.world;
	}

	public BlockPos func_190671_u_() {
		return new BlockPos(this);
	}

	/**
	 * Get the formatted ChatComponent that will be used for the sender's username
	 * in chat
	 */
	public ITextComponent getDisplayName() {
		Team team = this.getTeam();
		String s = this.getCustomNameTag();

		if (s != null && !s.isEmpty()) {
			TextComponentString textcomponentstring = new TextComponentString(
					ScorePlayerTeam.formatPlayerName(team, s));
			textcomponentstring.getStyle().setHoverEvent(this.getHoverEvent());
			textcomponentstring.getStyle().setInsertion(this.getCachedUniqueIdString());
			return textcomponentstring;
		} else {
			if (this.buyingList == null) {
				this.populateBuyingList();
			}

			String s1 = null;

			switch (this.getProfession()) {
			case 0:
				if (this.careerId == 1) {
					s1 = "farmer";
				} else if (this.careerId == 2) {
					s1 = "fisherman";
				} else if (this.careerId == 3) {
					s1 = "shepherd";
				} else if (this.careerId == 4) {
					s1 = "fletcher";
				}

				break;

			case 1:
				if (this.careerId == 1) {
					s1 = "librarian";
				} else if (this.careerId == 2) {
					s1 = "cartographer";
				}

				break;

			case 2:
				s1 = "cleric";
				break;

			case 3:
				if (this.careerId == 1) {
					s1 = "armor";
				} else if (this.careerId == 2) {
					s1 = "weapon";
				} else if (this.careerId == 3) {
					s1 = "tool";
				}

				break;

			case 4:
				if (this.careerId == 1) {
					s1 = "butcher";
				} else if (this.careerId == 2) {
					s1 = "leather";
				}

				break;

			case 5:
				s1 = "nitwit";
				break;

			case MASON:
				s1 = "mason";
			}

			if (s1 != null) {
				ITextComponent itextcomponent = new TextComponentTranslation("entity.Villager." + s1, new Object[0]);
				itextcomponent.getStyle().setHoverEvent(this.getHoverEvent());
				itextcomponent.getStyle().setInsertion(this.getCachedUniqueIdString());

				if (team != null) {
					itextcomponent.getStyle().setColor(team.getChatFormat());
				}

				return itextcomponent;
			} else {
				return super.getDisplayName();
			}
		}
	}

	public float getEyeHeight() {
		return this.isChild() ? 0.81F : 1.62F;
	}

	public void handleStatusUpdate(byte id) {
		if (id == 12) {
			this.spawnParticles(EnumParticleTypes.HEART);
		} else if (id == 13) {
			this.spawnParticles(EnumParticleTypes.VILLAGER_ANGRY);
		} else if (id == 14) {
			this.spawnParticles(EnumParticleTypes.VILLAGER_HAPPY);
		} else {
			super.handleStatusUpdate(id);
		}
	}

	private void spawnParticles(EnumParticleTypes particleType) {
		for (int i = 0; i < 5; ++i) {
			double d0 = this.rand.nextGaussian() * 0.02D;
			double d1 = this.rand.nextGaussian() * 0.02D;
			double d2 = this.rand.nextGaussian() * 0.02D;
			this.world.spawnParticle(particleType,
					this.posX + (double) (this.rand.nextFloat() * this.width * 2.0F) - (double) this.width,
					this.posY + 1.0D + (double) (this.rand.nextFloat() * this.height),
					this.posZ + (double) (this.rand.nextFloat() * this.width * 2.0F) - (double) this.width, d0, d1, d2);
		}
	}

	@Nullable

	/**
	 * Called only once on an entity when first time spawned, via egg, mob spawner,
	 * natural spawning etc, but not called when entity is reloaded from nbt. Mainly
	 * used for initializing attributes and inventory
	 */
	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		return this.func_190672_a(difficulty, livingdata, true);
	}

	public IEntityLivingData func_190672_a(DifficultyInstance p_190672_1_, @Nullable IEntityLivingData p_190672_2_,
			boolean p_190672_3_) {
		p_190672_2_ = super.onInitialSpawn(p_190672_1_, p_190672_2_);

		if (p_190672_3_) {
			this.setProfession(UNEMPLOYED); // (1.20: new villagers have no job until they find a job block)
			this.setAeroType(aeroTypeForBiome(this.world.getBiome(new BlockPos(this)))); // (and wear their biome's clothes)
		}

		this.setAdditionalAItasks();
		this.populateBuyingList();
		return p_190672_2_;
	}

	public void setLookingForHome() {
		this.isLookingForHome = true;
	}

	public EntityVillager createChild(EntityAgeable ageable) {
		EntityVillager entityvillager = new EntityVillager(this.world);
		entityvillager.onInitialSpawn(this.world.getDifficultyForLocation(new BlockPos(entityvillager)),
				(IEntityLivingData) null);
		// (1.20: the biome's type half the time, else one of the parents')
		double d = this.rand.nextDouble();

		if (d < 0.5D) {
			entityvillager.setAeroType(aeroTypeForBiome(this.world.getBiome(new BlockPos(this))));
		} else if (d < 0.75D || !(ageable instanceof EntityVillager)) {
			entityvillager.setAeroType(this.aeroType());
		} else {
			entityvillager.setAeroType(((EntityVillager) ageable).aeroType());
		}

		return entityvillager;
	}

	public boolean canBeLeashedTo(EntityPlayer player) {
		return false;
	}

	/**
	 * Called when a lightning bolt hits the entity.
	 */
	public void onStruckByLightning(EntityLightningBolt lightningBolt) {
		if (!this.world.isRemote && !this.isDead) {
			EntityWitch entitywitch = new EntityWitch(this.world);
			entitywitch.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, this.rotationPitch);
			entitywitch.onInitialSpawn(this.world.getDifficultyForLocation(new BlockPos(entitywitch)),
					(IEntityLivingData) null);
			entitywitch.setNoAI(this.isAIDisabled());

			if (this.hasCustomName()) {
				entitywitch.setCustomNameTag(this.getCustomNameTag());
				entitywitch.setAlwaysRenderNameTag(this.getAlwaysRenderNameTag());
			}

			this.world.spawnEntityInWorld(entitywitch);
			this.aeroReleaseAll();
			this.setDead();
		}
	}

	public InventoryBasic getVillagerInventory() {
		return this.villagerInventory;
	}

	/**
	 * Tests if this entity should pickup a weapon or an armor. Entity drops current
	 * weapon or armor if the new one is better.
	 */
	protected void updateEquipmentIfNeeded(EntityItem itemEntity) {
		ItemStack itemstack = itemEntity.getEntityItem();
		Item item = itemstack.getItem();

		if (this.canVillagerPickupItem(item)) {
			ItemStack itemstack1 = this.villagerInventory.addItem(itemstack);

			if (itemstack1.func_190926_b()) {
				itemEntity.setDead();
			} else {
				itemstack.func_190920_e(itemstack1.func_190916_E());
			}
		}
	}

	private boolean canVillagerPickupItem(Item itemIn) {
		return itemIn == Items.BREAD || itemIn == Items.POTATO || itemIn == Items.CARROT || itemIn == Items.WHEAT
				|| itemIn == Items.WHEAT_SEEDS || itemIn == Items.BEETROOT || itemIn == Items.BEETROOT_SEEDS;
	}

	public boolean hasEnoughFoodToBreed() {
		return this.hasEnoughItems(1);
	}

	/**
	 * Used by {@link net.minecraft.entity.ai.EntityAIVillagerInteract
	 * EntityAIVillagerInteract} to check if the villager can give some items from
	 * an inventory to another villager.
	 */
	public boolean canAbondonItems() {
		return this.hasEnoughItems(2);
	}

	public boolean wantsMoreFood() {
		boolean flag = this.getProfession() == 0;

		if (flag) {
			return !this.hasEnoughItems(5);
		} else {
			return !this.hasEnoughItems(1);
		}
	}

	/**
	 * Returns true if villager has enough items in inventory
	 */
	private boolean hasEnoughItems(int multiplier) {
		boolean flag = this.getProfession() == 0;

		for (int i = 0; i < this.villagerInventory.getSizeInventory(); ++i) {
			ItemStack itemstack = this.villagerInventory.getStackInSlot(i);

			if (!itemstack.func_190926_b()) {
				if (itemstack.getItem() == Items.BREAD && itemstack.func_190916_E() >= 3 * multiplier
						|| itemstack.getItem() == Items.POTATO && itemstack.func_190916_E() >= 12 * multiplier
						|| itemstack.getItem() == Items.CARROT && itemstack.func_190916_E() >= 12 * multiplier
						|| itemstack.getItem() == Items.BEETROOT && itemstack.func_190916_E() >= 12 * multiplier) {
					return true;
				}

				if (flag && itemstack.getItem() == Items.WHEAT && itemstack.func_190916_E() >= 9 * multiplier) {
					return true;
				}
			}
		}

		return false;
	}

	/**
	 * Returns true if villager has seeds, potatoes or carrots in inventory
	 */
	public boolean isFarmItemInInventory() {
		for (int i = 0; i < this.villagerInventory.getSizeInventory(); ++i) {
			ItemStack itemstack = this.villagerInventory.getStackInSlot(i);

			if (!itemstack.func_190926_b()
					&& (itemstack.getItem() == Items.WHEAT_SEEDS || itemstack.getItem() == Items.POTATO
							|| itemstack.getItem() == Items.CARROT || itemstack.getItem() == Items.BEETROOT_SEEDS)) {
				return true;
			}
		}

		return false;
	}

	public boolean replaceItemInInventory(int inventorySlot, ItemStack itemStackIn) {
		if (super.replaceItemInInventory(inventorySlot, itemStackIn)) {
			return true;
		} else {
			int i = inventorySlot - 300;

			if (i >= 0 && i < this.villagerInventory.getSizeInventory()) {
				this.villagerInventory.setInventorySlotContents(i, itemStackIn);
				return true;
			} else {
				return false;
			}
		}
	}

	static class EmeraldForItems implements EntityVillager.ITradeList {
		public Item buyingItem;
		public EntityVillager.PriceInfo price;

		public EmeraldForItems(Item itemIn, EntityVillager.PriceInfo priceIn) {
			this.buyingItem = itemIn;
			this.price = priceIn;
		}

		public void func_190888_a(IMerchant p_190888_1_, MerchantRecipeList p_190888_2_,
				EaglercraftRandom p_190888_3_) {
			int i = 1;

			if (this.price != null) {
				i = this.price.getPrice(p_190888_3_);
			}

			p_190888_2_.add(new MerchantRecipe(new ItemStack(this.buyingItem, i, 0), Items.EMERALD));
		}
	}

	interface ITradeList {
		void func_190888_a(IMerchant p_190888_1_, MerchantRecipeList p_190888_2_, EaglercraftRandom p_190888_3_);
	}

	static class ItemAndEmeraldToItem implements EntityVillager.ITradeList {
		public ItemStack buyingItemStack;
		public EntityVillager.PriceInfo buyingPriceInfo;
		public ItemStack sellingItemstack;
		public EntityVillager.PriceInfo sellingPriceInfo;

		public ItemAndEmeraldToItem(Item p_i45813_1_, EntityVillager.PriceInfo p_i45813_2_, Item p_i45813_3_,
				EntityVillager.PriceInfo p_i45813_4_) {
			this.buyingItemStack = new ItemStack(p_i45813_1_);
			this.buyingPriceInfo = p_i45813_2_;
			this.sellingItemstack = new ItemStack(p_i45813_3_);
			this.sellingPriceInfo = p_i45813_4_;
		}

		public void func_190888_a(IMerchant p_190888_1_, MerchantRecipeList p_190888_2_,
				EaglercraftRandom p_190888_3_) {
			int i = this.buyingPriceInfo.getPrice(p_190888_3_);
			int j = this.sellingPriceInfo.getPrice(p_190888_3_);
			p_190888_2_.add(new MerchantRecipe(
					new ItemStack(this.buyingItemStack.getItem(), i, this.buyingItemStack.getMetadata()),
					new ItemStack(Items.EMERALD),
					new ItemStack(this.sellingItemstack.getItem(), j, this.sellingItemstack.getMetadata())));
		}
	}

	static class ListEnchantedBookForEmeralds implements EntityVillager.ITradeList {
		public void func_190888_a(IMerchant p_190888_1_, MerchantRecipeList p_190888_2_,
				EaglercraftRandom p_190888_3_) {
			Enchantment enchantment = (Enchantment) Enchantment.REGISTRY.getRandomObject(p_190888_3_);

			// Aero Client (1.20): villagers don't sell Soul Speed
			while (!enchantment.isDiscoverable()) {
				enchantment = (Enchantment) Enchantment.REGISTRY.getRandomObject(p_190888_3_);
			}

			int i = MathHelper.getInt(p_190888_3_, enchantment.getMinLevel(), enchantment.getMaxLevel());
			ItemStack itemstack = ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(enchantment, i));
			int j = 2 + p_190888_3_.nextInt(5 + i * 10) + 3 * i;

			if (enchantment.isTreasureEnchantment()) {
				j *= 2;
			}

			if (j > 64) {
				j = 64;
			}

			p_190888_2_.add(new MerchantRecipe(new ItemStack(Items.BOOK), new ItemStack(Items.EMERALD, j), itemstack));
		}
	}

	static class ListEnchantedItemForEmeralds implements EntityVillager.ITradeList {
		public ItemStack enchantedItemStack;
		public EntityVillager.PriceInfo priceInfo;

		public ListEnchantedItemForEmeralds(Item p_i45814_1_, EntityVillager.PriceInfo p_i45814_2_) {
			this.enchantedItemStack = new ItemStack(p_i45814_1_);
			this.priceInfo = p_i45814_2_;
		}

		public void func_190888_a(IMerchant p_190888_1_, MerchantRecipeList p_190888_2_,
				EaglercraftRandom p_190888_3_) {
			int i = 1;

			if (this.priceInfo != null) {
				i = this.priceInfo.getPrice(p_190888_3_);
			}

			ItemStack itemstack = new ItemStack(Items.EMERALD, i, 0);
			ItemStack itemstack1 = EnchantmentHelper.addRandomEnchantment(p_190888_3_,
					new ItemStack(this.enchantedItemStack.getItem(), 1, this.enchantedItemStack.getMetadata()),
					5 + p_190888_3_.nextInt(15), false);
			p_190888_2_.add(new MerchantRecipe(itemstack, itemstack1));
		}
	}

	static class ListItemForEmeralds implements EntityVillager.ITradeList {
		public ItemStack itemToBuy;
		public EntityVillager.PriceInfo priceInfo;

		public ListItemForEmeralds(Item par1Item, EntityVillager.PriceInfo priceInfo) {
			this.itemToBuy = new ItemStack(par1Item);
			this.priceInfo = priceInfo;
		}

		public ListItemForEmeralds(ItemStack stack, EntityVillager.PriceInfo priceInfo) {
			this.itemToBuy = stack;
			this.priceInfo = priceInfo;
		}

		public void func_190888_a(IMerchant p_190888_1_, MerchantRecipeList p_190888_2_,
				EaglercraftRandom p_190888_3_) {
			int i = 1;

			if (this.priceInfo != null) {
				i = this.priceInfo.getPrice(p_190888_3_);
			}

			ItemStack itemstack;
			ItemStack itemstack1;

			if (i < 0) {
				itemstack = new ItemStack(Items.EMERALD);
				itemstack1 = new ItemStack(this.itemToBuy.getItem(), -i, this.itemToBuy.getMetadata());
			} else {
				itemstack = new ItemStack(Items.EMERALD, i, 0);
				itemstack1 = new ItemStack(this.itemToBuy.getItem(), 1, this.itemToBuy.getMetadata());
			}

			p_190888_2_.add(new MerchantRecipe(itemstack, itemstack1));
		}
	}

	static class PriceInfo extends Tuple<Integer, Integer> {
		public PriceInfo(int p_i45810_1_, int p_i45810_2_) {
			super(Integer.valueOf(p_i45810_1_), Integer.valueOf(p_i45810_2_));

			if (p_i45810_2_ < p_i45810_1_) {
				EntityVillager.field_190674_bx.warn("PriceRange({}, {}) invalid, {} smaller than {}",
						Integer.valueOf(p_i45810_1_), Integer.valueOf(p_i45810_2_), Integer.valueOf(p_i45810_2_),
						Integer.valueOf(p_i45810_1_));
			}
		}

		public int getPrice(EaglercraftRandom rand) {
			return ((Integer) this.getFirst()).intValue() >= ((Integer) this.getSecond()).intValue()
					? ((Integer) this.getFirst()).intValue()
					: ((Integer) this.getFirst()).intValue() + rand.nextInt(
							((Integer) this.getSecond()).intValue() - ((Integer) this.getFirst()).intValue() + 1);
		}
	}

	static class TreasureMapForEmeralds implements EntityVillager.ITradeList {
		public EntityVillager.PriceInfo field_190889_a;
		public String field_190890_b;
		public MapDecoration.Type field_190891_c;

		public TreasureMapForEmeralds(EntityVillager.PriceInfo p_i47340_1_, String p_i47340_2_,
				MapDecoration.Type p_i47340_3_) {
			this.field_190889_a = p_i47340_1_;
			this.field_190890_b = p_i47340_2_;
			this.field_190891_c = p_i47340_3_;
		}

		public void func_190888_a(IMerchant p_190888_1_, MerchantRecipeList p_190888_2_,
				EaglercraftRandom p_190888_3_) {
			int i = this.field_190889_a.getPrice(p_190888_3_);
			World world = p_190888_1_.func_190670_t_();
			BlockPos blockpos = world.func_190528_a(this.field_190890_b, p_190888_1_.func_190671_u_(), true);

			if (blockpos != null) {
				ItemStack itemstack = ItemMap.func_190906_a(world, (double) blockpos.getX(), (double) blockpos.getZ(),
						(byte) 2, true, true);
				ItemMap.func_190905_a(world, itemstack);
				MapData.func_191094_a(itemstack, blockpos, "+", this.field_190891_c);
				itemstack.func_190924_f("filled_map." + this.field_190890_b.toLowerCase());
				p_190888_2_.add(
						new MerchantRecipe(new ItemStack(Items.EMERALD, i), new ItemStack(Items.COMPASS), itemstack));
			}
		}
	}
}