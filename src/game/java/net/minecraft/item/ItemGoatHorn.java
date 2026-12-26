package net.minecraft.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the goat horn. Each one plays one of 8
 * instruments (kept as 1.20's "instrument" tag), heard 256 blocks away; then
 * it rests for 7 seconds. Goats drop the first 4, screaming goats the last 4.
 */
public class ItemGoatHorn extends Item {
	public static final String[] INSTRUMENTS = { "ponder", "sing", "seek", "feel", "admire", "call", "yearn", "dream" };
	private static final String[] NAMES = { "Ponder", "Sing", "Seek", "Feel", "Admire", "Call", "Yearn", "Dream" };

	public ItemGoatHorn() {
		this.setMaxStackSize(1);
		this.setCreativeTab(CreativeTabs.MISC);
		this.setUnlocalizedName("goatHorn");
		// (1.20's item model shows the horn at the mouth while it's blown)
		this.addPropertyOverride(new net.minecraft.util.ResourceLocation("tooting"), new IItemPropertyGetter() {
			public float apply(ItemStack stack, @Nullable World worldIn, @Nullable net.minecraft.entity.EntityLivingBase entityIn) {
				return entityIn != null && entityIn.isHandActive() && entityIn.getActiveItemStack() == stack ? 1.0F : 0.0F;
			}
		});
	}

	/** A goat horn playing this instrument (0-7). */
	public static ItemStack withInstrument(int i) {
		ItemStack st = new ItemStack(AeroItems.GOAT_HORN);
		NBTTagCompound tag = new NBTTagCompound();
		tag.setString("instrument", "minecraft:" + INSTRUMENTS[i] + "_goat_horn");
		st.setTagCompound(tag);
		return st;
	}

	/** Which instrument (0-7) it plays, or -1. */
	public static int instrument(ItemStack st) {
		NBTTagCompound tag = st.getTagCompound();

		if (tag != null) {
			String s = tag.getString("instrument").replace("minecraft:", "");

			for (int i = 0; i < INSTRUMENTS.length; i++) {
				if (s.equals(INSTRUMENTS[i] + "_goat_horn")) {
					return i;
				}
			}
		}

		return -1;
	}

	public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
		if (this.func_194125_a(tab)) {
			for (int i = 0; i < INSTRUMENTS.length; i++) {
				items.add(withInstrument(i));
			}
		}
	}

	public void addInformation(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
		int i = instrument(stack);

		if (i >= 0) {
			tooltip.add(TextFormatting.GRAY + net.minecraft.client.resources.I18n.format("instrument.minecraft." + INSTRUMENTS[i] + "_goat_horn"));
		}
	}

	public int getMaxItemUseDuration(ItemStack stack) {
		return 140;
	}

	public EnumAction getItemUseAction(ItemStack stack) {
		return EnumAction.TOOT_HORN;
	}

	public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer playerIn, EnumHand handIn) {
		ItemStack st = playerIn.getHeldItem(handIn);
		int i = instrument(st);

		if (i < 0) {
			return new ActionResult<ItemStack>(EnumActionResult.FAIL, st);
		}

		playerIn.setActiveHand(handIn);
		// 256 blocks: a volume of 16
		worldIn.playSound(playerIn, playerIn.posX, playerIn.posY, playerIn.posZ, AeroSounds.GOAT_HORN[i],
				SoundCategory.RECORDS, 16.0F, 1.0F);
		playerIn.getCooldownTracker().setCooldown(this, 140);
		net.minecraft.world.AeroVibrations.emit(worldIn, playerIn, net.minecraft.world.AeroVibrations.INSTRUMENT_PLAY);
		playerIn.addStat(StatList.getObjectUseStats(this));
		return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, st);
	}

	public static String englishName(int i) {
		return NAMES[i];
	}
}
