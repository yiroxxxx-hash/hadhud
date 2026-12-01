package fr.hadhud;

import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Écran d'édition : glisse les HUD, molette = taille, clic droit = masquer/afficher. */
public class HudEditorScreen extends Screen {
	private String dragging = null;
	private int offX, offY;

	public HudEditorScreen() {
		super(Text.literal("Hadaria HUD"));
	}

	@Override
	protected void init() {
		HudRenderer.editMode = true;
	}

	@Override
	public void removed() {
		HudRenderer.editMode = false;
		Config.get().save();
	}

	@Override
	public void render(MatrixStack m, int mouseX, int mouseY, float delta) {
		for (Map.Entry<String, int[]> e : HudRenderer.BOUNDS.entrySet()) {
			int[] b = e.getValue();
			int col = e.getKey().equals(dragging) ? 0xFF55FF55 : (hit(b, mouseX, mouseY) ? 0xFFFFFF55 : 0xFFFFFFFF);
			DrawableHelper.fill(m, b[0] - 1, b[1] - 1, b[0] + b[2] + 1, b[1], col);
			DrawableHelper.fill(m, b[0] - 1, b[1] + b[3], b[0] + b[2] + 1, b[1] + b[3] + 1, col);
			DrawableHelper.fill(m, b[0] - 1, b[1], b[0], b[1] + b[3], col);
			DrawableHelper.fill(m, b[0] + b[2], b[1], b[0] + b[2] + 1, b[1] + b[3], col);
		}
		drawCenteredTextWithShadow(m, textRenderer,
				Text.literal("Glisse un HUD  |  Molette : taille  |  Clic droit : masquer/afficher  |  Echap : valider"),
				width / 2, 8, 0xFFFFFFFF);
		super.render(m, mouseX, mouseY, delta);
	}

	private static boolean hit(int[] b, double x, double y) {
		return x >= b[0] && x <= b[0] + b[2] && y >= b[1] && y <= b[1] + b[3];
	}

	private String idAt(double x, double y) {
		List<String> ids = new ArrayList<>(HudRenderer.BOUNDS.keySet());
		for (int i = ids.size() - 1; i >= 0; i--) {
			if (hit(HudRenderer.BOUNDS.get(ids.get(i)), x, y)) return ids.get(i);
		}
		return null;
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		String id = idAt(mx, my);
		if (id == null) return super.mouseClicked(mx, my, button);
		Config.HudPos p = Config.get().pos(id);
		if (button == 1) {
			p.enabled = !p.enabled;
			return true;
		}
		if (button == 0) {
			dragging = id;
			offX = (int) mx - p.x;
			offY = (int) my - p.y;
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (dragging != null && button == 0) {
			Config.HudPos p = Config.get().pos(dragging);
			p.x = Math.max(0, Math.min(width - 20, (int) mx - offX));
			p.y = Math.max(0, Math.min(height - 12, (int) my - offY));
			return true;
		}
		return super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		dragging = null;
		return super.mouseReleased(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double amount) {
		String id = idAt(mx, my);
		if (id == null) return super.mouseScrolled(mx, my, amount);
		Config.HudPos p = Config.get().pos(id);
		float s = Math.round((p.scale + (float) amount * 0.1f) * 10f) / 10f;
		p.scale = Math.max(0.5f, Math.min(2.5f, s));
		return true;
	}
}
