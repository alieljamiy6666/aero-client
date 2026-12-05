package net.aeroclient.module.hud;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.HudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.theme.Theme;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;

/**
 * Counts the important things in your whole inventory, so you know how many
 * you have left without opening it: arrows, blocks, potions, golden apples,
 * ender pearls, totems and food. Each one is shown with its picture.
 */
public class ItemCounterModule extends HudModule {

	private static final int ARROWS = 0, BLOCKS = 1, POTIONS = 2, GAPPLES = 3, PEARLS = 4, TOTEMS = 5, FOOD = 6;
	private static final int KINDS = 7;
	private static final float CELL = 18.0F, GAP = 2.0F;

	private final BooleanSetting[] show = new BooleanSetting[KINDS];
	{
		this.show[ARROWS] = add(new BooleanSetting("Arrows", "Count arrows (all kinds).", true));
		this.show[BLOCKS] = add(new BooleanSetting("Blocks", "Count blocks you can place.", true));
		this.show[POTIONS] = add(new BooleanSetting("Potions", "Count potions, splash and lingering too.", true));
		this.show[GAPPLES] = add(new BooleanSetting("Golden Apples", "Count golden apples.", true));
		this.show[PEARLS] = add(new BooleanSetting("Ender Pearls", "Count ender pearls.", true));
		this.show[TOTEMS] = add(new BooleanSetting("Totems", "Count totems of undying.", false));
		this.show[FOOD] = add(new BooleanSetting("Food", "Count all food.", false));
	}
	private final BooleanSetting hideZero = add(new BooleanSetting("Hide Zero",
			"Don't show things you have none of.", true));
	private final ModeSetting layout = add(new ModeSetting("Layout", "Top to bottom, or side by side.", "Vertical",
			"Vertical", "Horizontal"));

	private final int[] counts = new int[KINDS];
	private final ItemStack[] icons = new ItemStack[KINDS];
	private final int[] shown = new int[KINDS];
	private int shownCount;
	private long lastCount;

	public ItemCounterModule() {
		super("Item Counter", "Counts arrows, blocks, potions and more in your inventory.", 0, Anchor.MIDDLE_RIGHT,
				0.008F, -0.1F);
	}

	/** Counts everything again, at most 4 times a second. */
	private void update() {
		long now = System.currentTimeMillis();
		if (now - this.lastCount < 250L && this.lastCount != 0L) {
			return;
		}
		this.lastCount = now;
		for (int i = 0; i < KINDS; i++) {
			this.counts[i] = 0;
		}
		ItemStack mostBlocks = null;
		if (isPreview() || this.mc.player == null) {
			int[] example = { 64, 128, 3, 2, 8, 1, 24 };
			System.arraycopy(example, 0, this.counts, 0, KINDS);
		} else {
			mostBlocks = countIn(this.mc.player.inventory.mainInventory, null);
			mostBlocks = countIn(this.mc.player.inventory.offHandInventory, mostBlocks);
		}
		this.icons[ARROWS] = icon(this.icons[ARROWS], Items.ARROW);
		this.icons[BLOCKS] = mostBlocks != null ? mostBlocks : icon(this.icons[BLOCKS], Item.getItemFromBlock(Blocks.COBBLESTONE));
		this.icons[POTIONS] = icon(this.icons[POTIONS], Items.POTIONITEM);
		this.icons[GAPPLES] = icon(this.icons[GAPPLES], Items.GOLDEN_APPLE);
		this.icons[PEARLS] = icon(this.icons[PEARLS], Items.ENDER_PEARL);
		this.icons[TOTEMS] = icon(this.icons[TOTEMS], Items.TOTEM_OF_UNDYING);
		this.icons[FOOD] = icon(this.icons[FOOD], Items.COOKED_BEEF);
		this.shownCount = 0;
		for (int i = 0; i < KINDS; i++) {
			if (this.show[i].isOn() && (this.counts[i] > 0 || !this.hideZero.isOn() || isEditing())) {
				this.shown[this.shownCount++] = i;
			}
		}
	}

	/** Adds up one inventory list; returns the block stack to show (the biggest one so far). */
	private ItemStack countIn(NonNullList<ItemStack> list, ItemStack mostBlocks) {
		for (int s = 0; s < list.size(); s++) {
			ItemStack stack = list.get(s);
			if (stack.func_190926_b()) {
				continue;
			}
			Item item = stack.getItem();
			int n = stack.func_190916_E();
			if (item == Items.ARROW || item == Items.SPECTRAL_ARROW || item == Items.TIPPED_ARROW) {
				this.counts[ARROWS] += n;
			} else if (item instanceof ItemBlock) {
				this.counts[BLOCKS] += n;
				if (mostBlocks == null || n > mostBlocks.func_190916_E()) {
					mostBlocks = stack;
				}
			} else if (item == Items.POTIONITEM || item == Items.SPLASH_POTION || item == Items.LINGERING_POTION) {
				this.counts[POTIONS] += n;
			} else if (item == Items.GOLDEN_APPLE) {
				this.counts[GAPPLES] += n;
			} else if (item == Items.ENDER_PEARL) {
				this.counts[PEARLS] += n;
			} else if (item == Items.TOTEM_OF_UNDYING) {
				this.counts[TOTEMS] += n;
			}
			if (item instanceof ItemFood) {
				this.counts[FOOD] += n;
			}
		}
		return mostBlocks;
	}

	private static ItemStack icon(ItemStack current, Item item) {
		return current != null && current.getItem() == item ? current : new ItemStack(item);
	}

	private boolean vertical() {
		return this.layout.is("Vertical");
	}

	private float cellWidth(FontRenderer font) {
		int widest = 0;
		for (int i = 0; i < this.shownCount; i++) {
			widest = Math.max(widest, font.getStringWidth(String.valueOf(this.counts[this.shown[i]])));
		}
		return CELL + 2.0F + widest;
	}

	@Override
	protected boolean hasContent() {
		update();
		return this.shownCount > 0;
	}

	@Override
	protected float getContentWidth() {
		update();
		float cell = cellWidth(this.mc.fontRendererObj);
		return vertical() ? cell : Math.max(0, this.shownCount * (cell + GAP + 2.0F) - GAP - 2.0F);
	}

	@Override
	protected float getContentHeight() {
		update();
		return vertical() ? Math.max(0, this.shownCount * (CELL + GAP) - GAP) : CELL;
	}

	@Override
	protected void renderContent(boolean editing) {
		update();
		FontRenderer font = this.mc.fontRendererObj;
		float cell = cellWidth(font);
		GlStateManager.enableRescaleNormal();
		GlStateManager.enableBlend();
		RenderHelper.enableGUIStandardItemLighting();
		for (int i = 0; i < this.shownCount; i++) {
			float x = vertical() ? 0.0F : i * (cell + GAP + 2.0F);
			float y = vertical() ? i * (CELL + GAP) : 0.0F;
			this.mc.getRenderItem().renderItemAndEffectIntoGUI(this.icons[this.shown[i]], (int) x + 1, (int) y + 1);
		}
		RenderHelper.disableStandardItemLighting();
		GlStateManager.disableRescaleNormal();
		GlStateManager.disableDepth();
		for (int i = 0; i < this.shownCount; i++) {
			int kind = this.shown[i];
			float x = vertical() ? 0.0F : i * (cell + GAP + 2.0F);
			float y = vertical() ? i * (CELL + GAP) : 0.0F;
			int n = this.counts[kind];
			font.drawStringWithShadow(String.valueOf(n), x + CELL + 2.0F, y + 5.0F, n == 0 ? Theme.danger : Theme.text);
		}
		GlStateManager.enableDepth();
	}
}
