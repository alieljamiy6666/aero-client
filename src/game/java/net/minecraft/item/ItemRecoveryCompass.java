package net.minecraft.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the recovery compass points to where its
 * holder last died, in that dimension; anywhere else (or before dying, or in an
 * item frame) it spins. The server tells the client where that is ("AERO|Death",
 * on joining and on death).
 */
public class ItemRecoveryCompass extends Item {
	public static final String CHANNEL = "AERO|Death";
	/** Where the client's player last died (client side), or null. */
	public static BlockPos clientDeathPos;
	public static int clientDeathDim;

	public ItemRecoveryCompass() {
		this.setCreativeTab(CreativeTabs.TOOLS);
		this.setUnlocalizedName("recoveryCompass");
		this.addPropertyOverride(new ResourceLocation("angle"), new IItemPropertyGetter() {
			double rotation;
			double rota;
			long lastUpdateTick;

			public float apply(ItemStack stack, @Nullable World worldIn, @Nullable EntityLivingBase entityIn) {
				if (entityIn == null && !stack.isOnItemFrame()) {
					return 0.0F;
				}

				Entity entity = entityIn != null ? entityIn : stack.getItemFrame();

				if (worldIn == null) {
					worldIn = entity.world;
				}

				BlockPos target = entityIn instanceof EntityPlayer && worldIn.isRemote && clientDeathPos != null
						&& clientDeathDim == worldIn.provider.getDimensionType().getId() ? clientDeathPos : null;
				double d0;

				if (target != null) {
					double d1 = MathHelper.func_191273_b((double) entity.rotationYaw / 360.0D, 1.0D);
					double d2 = Math.atan2(target.getZ() + 0.5D - entity.posZ, target.getX() + 0.5D - entity.posX)
							/ (Math.PI * 2D);
					d0 = 0.5D - (d1 - 0.25D - d2);
				} else {
					// spins
					d0 = (double) (worldIn.getTotalWorldTime() % 100L) / 100.0D + Math.random() * 0.02D;
					return MathHelper.positiveModulo((float) d0, 1.0F);
				}

				if (worldIn.getTotalWorldTime() != this.lastUpdateTick) {
					this.lastUpdateTick = worldIn.getTotalWorldTime();
					double d = d0 - this.rotation;
					d = MathHelper.func_191273_b(d + 0.5D, 1.0D) - 0.5D;
					this.rota += d * 0.1D;
					this.rota *= 0.8D;
					this.rotation = MathHelper.func_191273_b(this.rotation + this.rota, 1.0D);
				}

				return MathHelper.positiveModulo((float) this.rotation, 1.0F);
			}
		});
	}

	/** The client's handling of "AERO|Death". */
	public static void handle(PacketBuffer buf) {
		if (buf.readBoolean()) {
			clientDeathDim = buf.readInt();
			clientDeathPos = buf.readBlockPos();
		} else {
			clientDeathPos = null;
		}
	}

	/** A disc fragment: "Music Disc" and its disc below its name (1.20's DiscFragmentItem). */
	public static class DiscFragment extends Item {
		public DiscFragment() {
			this.setCreativeTab(CreativeTabs.MISC);
		}

		public void addInformation(ItemStack stack, @Nullable World playerIn, List<String> tooltip, ITooltipFlag advanced) {
			tooltip.add(TextFormatting.GRAY + I18n.translateToLocal(this.getUnlocalizedName() + ".desc"));
		}
	}
}
