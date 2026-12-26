package net.minecraft.item;

import net.minecraft.util.SoundCategory;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumActionResult;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.nbt.NBTTagCompound;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

public class ItemCompass extends Item {
	public ItemCompass() {
		this.addPropertyOverride(new ResourceLocation("angle"), new IItemPropertyGetter() {
			double rotation;
			double rota;
			long lastUpdateTick;

			public float apply(ItemStack stack, @Nullable World worldIn, @Nullable EntityLivingBase entityIn) {
				if (entityIn == null && !stack.isOnItemFrame()) {
					return 0.0F;
				} else {
					boolean flag = entityIn != null;
					Entity entity = (Entity) (flag ? entityIn : stack.getItemFrame());

					if (worldIn == null) {
						worldIn = entity.world;
					}

					double d0;
					BlockPos lodestone = ItemCompass.lodestonePos(stack, worldIn);

					if (lodestone != null) {
						// Aero Client (1.20): a lodestone compass points at its lodestone, in any dimension
						double d1 = flag ? (double) entity.rotationYaw
								: this.getFrameRotation((EntityItemFrame) entity);
						d1 = MathHelper.func_191273_b(d1 / 360.0D, 1.0D);
						double d2 = Math.atan2((double) lodestone.getZ() + 0.5D - entity.posZ,
								(double) lodestone.getX() + 0.5D - entity.posX) / (Math.PI * 2D);
						d0 = 0.5D - (d1 - 0.25D - d2);
					} else if (ItemCompass.isLodestoneCompass(stack)) {
						d0 = Math.random();
					} else if (worldIn.provider.isSurfaceWorld()) {
						double d1 = flag ? (double) entity.rotationYaw
								: this.getFrameRotation((EntityItemFrame) entity);
						d1 = MathHelper.func_191273_b(d1 / 360.0D, 1.0D);
						double d2 = this.getSpawnToAngle(worldIn, entity) / (Math.PI * 2D);
						d0 = 0.5D - (d1 - 0.25D - d2);
					} else {
						d0 = Math.random();
					}

					if (flag) {
						d0 = this.wobble(worldIn, d0);
					}

					return MathHelper.positiveModulo((float) d0, 1.0F);
				}
			}

			private double wobble(World worldIn, double p_185093_2_) {
				if (worldIn.getTotalWorldTime() != this.lastUpdateTick) {
					this.lastUpdateTick = worldIn.getTotalWorldTime();
					double d0 = p_185093_2_ - this.rotation;
					d0 = MathHelper.func_191273_b(d0 + 0.5D, 1.0D) - 0.5D;
					this.rota += d0 * 0.1D;
					this.rota *= 0.8D;
					this.rotation = MathHelper.func_191273_b(this.rotation + this.rota, 1.0D);
				}

				return this.rotation;
			}

			private double getFrameRotation(EntityItemFrame p_185094_1_) {
				return (double) MathHelper.clampAngle(180 + p_185094_1_.facingDirection.getHorizontalIndex() * 90);
			}

			private double getSpawnToAngle(World p_185092_1_, Entity p_185092_2_) {
				BlockPos blockpos = p_185092_1_.getSpawnPoint();
				return Math.atan2((double) blockpos.getZ() - p_185092_2_.posZ,
						(double) blockpos.getX() - p_185092_2_.posX);
			}
		});
	}

	// ---------------------------------------------------------------- Aero Client: Minecraft 1.20 lodestone compass

	/** 1.20's dimension names in LodestoneDimension. */
	public static String dimensionName(int dim) {
		return dim == -1 ? "minecraft:the_nether" : dim == 1 ? "minecraft:the_end" : "minecraft:overworld";
	}

	/** A compass that was used on a lodestone (it keeps that even when the lodestone is gone). */
	public static boolean isLodestoneCompass(ItemStack stack) {
		NBTTagCompound tag = stack.getTagCompound();
		return tag != null && (tag.hasKey("LodestoneDimension") || tag.hasKey("LodestonePos"));
	}

	/** Where this lodestone compass points, when its lodestone is in this world's dimension. */
	@Nullable
	public static BlockPos lodestonePos(ItemStack stack, World world) {
		NBTTagCompound tag = stack.getTagCompound();

		if (tag == null || !tag.hasKey("LodestonePos", 10)
				|| !dimensionName(world.provider.getDimensionType().getId()).equals(tag.getString("LodestoneDimension"))) {
			return null;
		}

		return NBTUtil.getPosFromTag(tag.getCompoundTag("LodestonePos"));
	}

	/** 1.20's CompassItem.useOn: use a compass on a lodestone to make it a lodestone compass. */
	public EnumActionResult onItemUse(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
			EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (worldIn.getBlockState(pos).getBlock() != net.minecraft.block.AeroBlocks.LODESTONE) {
			return EnumActionResult.PASS;
		}

		worldIn.playSound((EntityPlayer) null, pos, net.minecraft.init.AeroSounds.LODESTONE_COMPASS_LOCK,
				SoundCategory.PLAYERS, 1.0F, 1.0F);

		if (!worldIn.isRemote) {
			ItemStack held = player.getHeldItem(hand);
			boolean single = !player.capabilities.isCreativeMode && held.func_190916_E() == 1;
			ItemStack target = single ? held : new ItemStack(this, 1);
			NBTTagCompound tag = target.hasTagCompound() ? target.getTagCompound() : new NBTTagCompound();
			tag.setTag("LodestonePos", NBTUtil.createPosTag(pos));
			tag.setString("LodestoneDimension", dimensionName(worldIn.provider.getDimensionType().getId()));
			tag.setBoolean("LodestoneTracked", true);
			target.setTagCompound(tag);
			net.minecraft.advancements.critereon.AeroEventTrigger.fire(player, "nether/use_lodestone"); // (1.20's advancement)

			if (!single) {
				if (!player.capabilities.isCreativeMode) {
					held.func_190918_g(1);
				}

				if (!player.inventory.addItemStackToInventory(target)) {
					player.dropItem(target, false);
				}
			}
		}

		return EnumActionResult.SUCCESS;
	}

	/** A tracked lodestone compass forgets its lodestone when the lodestone is gone. */
	public void onUpdate(ItemStack stack, World worldIn, Entity entityIn, int itemSlot, boolean isSelected) {
		if (worldIn.isRemote) {
			return;
		}

		NBTTagCompound tag = stack.getTagCompound();

		if (tag != null && tag.getBoolean("LodestoneTracked")) {
			BlockPos p = lodestonePos(stack, worldIn);

			if (p != null && worldIn.isBlockLoaded(p)
					&& worldIn.getBlockState(p).getBlock() != net.minecraft.block.AeroBlocks.LODESTONE) {
				tag.removeTag("LodestonePos");
			}
		}
	}

	public boolean hasEffect(ItemStack stack) {
		return isLodestoneCompass(stack) || super.hasEffect(stack);
	}

	public String getUnlocalizedName(ItemStack stack) {
		return isLodestoneCompass(stack) ? "item.lodestoneCompass" : super.getUnlocalizedName(stack);
	}
}
