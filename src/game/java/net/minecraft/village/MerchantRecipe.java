package net.minecraft.village;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

public class MerchantRecipe {
	/** Item the Villager buys. */
	private ItemStack itemToBuy;

	/** Second Item the Villager buys. */
	private ItemStack secondItemToBuy;

	/** Item the Villager sells. */
	private ItemStack itemToSell;

	/**
	 * Saves how much has been tool used when put into to slot to be enchanted.
	 */
	private int toolUses;

	/** Maximum times this trade can be used. */
	private int maxTradeUses;
	private boolean rewardsExp;

	public MerchantRecipe(NBTTagCompound tagCompound) {
		this.itemToBuy = ItemStack.field_190927_a;
		this.secondItemToBuy = ItemStack.field_190927_a;
		this.itemToSell = ItemStack.field_190927_a;
		this.readFromTags(tagCompound);
	}

	public MerchantRecipe(ItemStack buy1, ItemStack buy2, ItemStack sell) {
		this(buy1, buy2, sell, 0, 7);
	}

	public MerchantRecipe(ItemStack buy1, ItemStack buy2, ItemStack sell, int toolUsesIn, int maxTradeUsesIn) {
		this.itemToBuy = ItemStack.field_190927_a;
		this.secondItemToBuy = ItemStack.field_190927_a;
		this.itemToSell = ItemStack.field_190927_a;
		this.itemToBuy = buy1;
		this.secondItemToBuy = buy2;
		this.itemToSell = sell;
		this.toolUses = toolUsesIn;
		this.maxTradeUses = maxTradeUsesIn;
		this.rewardsExp = true;
	}

	public MerchantRecipe(ItemStack buy1, ItemStack sell) {
		this(buy1, ItemStack.field_190927_a, sell);
	}

	public MerchantRecipe(ItemStack buy1, Item sellItem) {
		this(buy1, new ItemStack(sellItem));
	}

	/**
	 * Gets the itemToBuy.
	 */
	/**
	 * The first price as paid: 1.20's getCostA, the base raised by demand (times the price multiplier) and
	 * moved by the special price (reputation and Hero of the Village), 1 to a full stack.
	 */
	public ItemStack getItemToBuy() {
		if (this.aeroDemand == 0 && this.aeroSpecialPrice == 0 || this.itemToBuy.func_190926_b()) {
			return this.itemToBuy;
		}

		int n = this.itemToBuy.func_190916_E();
		int extra = Math.max(0, net.minecraft.util.math.MathHelper.floor((float) (n * this.aeroDemand) * this.aeroPriceMultiplier));
		ItemStack s = this.itemToBuy.copy();
		s.func_190920_e(net.minecraft.util.math.MathHelper.clamp(n + extra + this.aeroSpecialPrice, 1, this.itemToBuy.getMaxStackSize()));
		return s;
	}

	// ---- Aero Client (Minecraft 1.20): MerchantOffer's villager XP, price multiplier, demand and special price

	/** XP the villager gets from a trade. */
	public int aeroXp = 1;
	/** How much demand and reputation move the price. */
	public float aeroPriceMultiplier;
	/** Raised by trading it out before a restock, lowered by not trading it. */
	public int aeroDemand;
	/** This customer's discount or surcharge (reputation, Hero of the Village), while trading. */
	public int aeroSpecialPrice;
	/** On the client: the first price before demand and discounts, as the server said (-1: not told). */
	public int aeroShownBase = -1;

	/** 1.20's getBaseCostA. */
	public ItemStack aeroBaseItemToBuy() {
		return this.itemToBuy;
	}

	/** 1.20's updateDemand (at a restock). */
	public void aeroUpdateDemand() {
		this.aeroDemand = this.aeroDemand + this.toolUses - (this.maxTradeUses - this.toolUses);
	}

	/** 1.20's resetUses (at a restock). */
	public void aeroResetUses() {
		this.toolUses = 0;
	}

	/**
	 * Gets secondItemToBuy.
	 */
	public ItemStack getSecondItemToBuy() {
		return this.secondItemToBuy;
	}

	/**
	 * Gets if Villager has secondItemToBuy.
	 */
	public boolean hasSecondItemToBuy() {
		return !this.secondItemToBuy.func_190926_b();
	}

	/**
	 * Gets itemToSell.
	 */
	public ItemStack getItemToSell() {
		return this.itemToSell;
	}

	public int getToolUses() {
		return this.toolUses;
	}

	public int getMaxTradeUses() {
		return this.maxTradeUses;
	}

	public void incrementToolUses() {
		++this.toolUses;
	}

	public void increaseMaxTradeUses(int increment) {
		this.maxTradeUses += increment;
	}

	public boolean isRecipeDisabled() {
		return this.toolUses >= this.maxTradeUses;
	}

	/**
	 * Compensates {@link net.minecraft.village.MerchantRecipe#toolUses toolUses}
	 * with {@link net.minecraft.village.MerchantRecipe#maxTradeUses maxTradeUses}
	 */
	public void compensateToolUses() {
		this.toolUses = this.maxTradeUses;
	}

	public boolean getRewardsExp() {
		return this.rewardsExp;
	}

	public void readFromTags(NBTTagCompound tagCompound) {
		NBTTagCompound nbttagcompound = tagCompound.getCompoundTag("buy");
		this.itemToBuy = new ItemStack(nbttagcompound);
		NBTTagCompound nbttagcompound1 = tagCompound.getCompoundTag("sell");
		this.itemToSell = new ItemStack(nbttagcompound1);

		if (tagCompound.hasKey("buyB", 10)) {
			this.secondItemToBuy = new ItemStack(tagCompound.getCompoundTag("buyB"));
		}

		if (tagCompound.hasKey("uses", 99)) {
			this.toolUses = tagCompound.getInteger("uses");
		}

		if (tagCompound.hasKey("maxUses", 99)) {
			this.maxTradeUses = tagCompound.getInteger("maxUses");
		} else {
			this.maxTradeUses = 7;
		}

		// (1.20's MerchantOffer: an old trade without them gives 1 XP and keeps its price)
		this.aeroXp = tagCompound.hasKey("xp", 99) ? tagCompound.getInteger("xp") : 1;
		this.aeroPriceMultiplier = tagCompound.getFloat("priceMultiplier");
		this.aeroDemand = tagCompound.getInteger("demand");
		this.aeroSpecialPrice = 0; // (set afresh for each customer)

		if (tagCompound.hasKey("rewardExp", 1)) {
			this.rewardsExp = tagCompound.getBoolean("rewardExp");
		} else {
			this.rewardsExp = true;
		}
	}

	public NBTTagCompound writeToTags() {
		NBTTagCompound nbttagcompound = new NBTTagCompound();
		nbttagcompound.setTag("buy", this.itemToBuy.writeToNBT(new NBTTagCompound()));
		nbttagcompound.setTag("sell", this.itemToSell.writeToNBT(new NBTTagCompound()));

		if (!this.secondItemToBuy.func_190926_b()) {
			nbttagcompound.setTag("buyB", this.secondItemToBuy.writeToNBT(new NBTTagCompound()));
		}

		nbttagcompound.setInteger("uses", this.toolUses);
		nbttagcompound.setInteger("maxUses", this.maxTradeUses);
		nbttagcompound.setBoolean("rewardExp", this.rewardsExp);
		nbttagcompound.setInteger("xp", this.aeroXp);
		nbttagcompound.setFloat("priceMultiplier", this.aeroPriceMultiplier);
		nbttagcompound.setInteger("demand", this.aeroDemand);
		nbttagcompound.setInteger("specialPrice", 0);
		return nbttagcompound;
	}
}
