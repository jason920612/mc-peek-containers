package com.jasonya.peekcontainers;

import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the peeked container as a chest-style grid of item icons near the top
 * of the screen. Uses 26.2's new extract-based draw surface,
 * {@link GuiGraphicsExtractor} (the old {@code GuiGraphics} no longer exists).
 */
public final class PeekOverlay implements HudElement {
	private static final int SLOT = 18;
	private static final int PAD = 6;
	private static final int MAX_COLS = 9;

	private static final int PANEL_BG = 0xC0101010;
	private static final int PANEL_BORDER = 0xFF3A3A3A;
	private static final int SLOT_BG = 0x30FFFFFF;

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!PeekDisplay.isActive()) {
			return;
		}

		Minecraft mc = Minecraft.getInstance();
		List<ItemStack> items = PeekDisplay.items();
		int size = items.size();
		int cols = Math.min(MAX_COLS, Math.max(1, size));
		int rows = (size + cols - 1) / cols;

		int panelW = cols * SLOT + PAD * 2;
		int panelH = rows * SLOT + PAD * 2;
		int x = (g.guiWidth() - panelW) / 2;
		int y = g.guiHeight() / 6;

		// Panel background + 1px border.
		g.fill(x - 1, y - 1, x + panelW + 1, y + panelH + 1, PANEL_BORDER);
		g.fill(x, y, x + panelW, y + panelH, PANEL_BG);

		for (int i = 0; i < size; i++) {
			int sx = x + PAD + (i % cols) * SLOT;
			int sy = y + PAD + (i / cols) * SLOT;
			g.fill(sx, sy, sx + SLOT - 2, sy + SLOT - 2, SLOT_BG);

			ItemStack stack = items.get(i);
			if (!stack.isEmpty()) {
				g.item(stack, sx + 1, sy + 1);
				g.itemDecorations(mc.font, stack, sx + 1, sy + 1);
			}
		}
	}
}
