package fr.hadhud;

import fr.hadhud.HudData.Faction;
import fr.hadhud.HudData.FarmerEntry;
import fr.hadhud.HudData.Job;
import fr.hadhud.HudData.Session;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.util.math.MatrixStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HudRenderer {
	private HudRenderer() {}

	/** Zones écran de chaque HUD (x, y, w, h), utilisées par l'éditeur. */
	public static final Map<String, int[]> BOUNDS = new LinkedHashMap<>();
	public static boolean editMode = false;

	// Thème végétal
	static final int BG = 0xB0102A14;
	static final int WHITE = 0xFFE6F7DC;   // texte (vert très clair)
	static final int GRAY = 0xFF8FB08A;    // texte secondaire (vert sauge)
	static final int GOLD = 0xFFB6F36A;    // titres (vert lime)
	static final int PINK = 0xFFF28BFF;    // rubis
	static final int YELLOW = 0xFFF2E26B;  // argent
	static final int AQUA = 0xFF7FEBC8;    // exp (menthe)
	static final int GREEN = 0xFFD8FF7A;   // toi / positif
	static final int RED = 0xFFFF9A7A;     // écart à rattraper

	static final String[] LEAF = {
			"......dl",
			".....dll",
			"....dlll",
			"...dllld",
			"..dllld.",
			".dlld...",
			"sdd.....",
			"s......."
	};

	static final class Line {
		final String text;
		final int color;
		final float bar; // >= 0 : barre de progression (0..1)
		final boolean title;

		Line(String text, int color, float bar, boolean title) {
			this.text = text;
			this.color = color;
			this.bar = bar;
			this.title = title;
		}

		static Line title(String t) { return new Line(t, GOLD, -1, true); }
		static Line text(String t, int c) { return new Line(t, c, -1, false); }
		static Line bar(float f) { return new Line("", WHITE, Math.max(0f, Math.min(1f, f)), false); }
	}

	public static void render(MatrixStack m, float tickDelta) {
		MinecraftClient c = MinecraftClient.getInstance();
		if (c.player == null) return;
		if (!editMode && (c.options.hudHidden || c.options.debugEnabled)) return;
		TextRenderer tr = c.textRenderer;
		BOUNDS.clear();

		for (int i = 0; i < Config.IDS.length; i++) {
			String id = Config.IDS[i];
			Config.HudPos p = Config.get().pos(id);
			List<Line> lines;
			if (!p.enabled) {
				if (!editMode) continue;
				lines = new ArrayList<>();
				lines.add(Line.text(Config.TITLES[i] + " (masqué)", GRAY));
			} else {
				lines = build(id);
			}
			drawPanel(m, tr, id, p, lines);
		}
	}

	static List<Line> build(String id) {
		return switch (id) {
			case "session" -> buildSession();
			case "job" -> buildJob();
			case "factions" -> buildFactions();
			default -> buildFarmers();
		};
	}

	static void drawPanel(MatrixStack m, TextRenderer tr, String id, Config.HudPos p, List<Line> lines) {
		int pad = 5, lh = 10;
		int w = 0, h = pad * 2;
		boolean hasBar = false;
		for (Line l : lines) {
			if (l.bar >= 0) {
				hasBar = true;
				h += 9;
			} else {
				w = Math.max(w, tr.getWidth(l.text) + (l.title ? 11 : 0));
				h += lh;
			}
		}
		if (hasBar) w = Math.max(w, 130);
		w += pad * 2;

		m.push();
		m.translate(p.x, p.y, 0);
		m.scale(p.scale, p.scale, 1f);

		// fond forêt + liseré + liane
		DrawableHelper.fill(m, 0, 0, w, h, BG);
		DrawableHelper.fill(m, 0, 0, w, 1, 0xFF7BD34B);
		DrawableHelper.fill(m, 0, 0, 1, h, 0xFF3E9E4A);
		DrawableHelper.fill(m, 0, h - 1, w, h, 0xFF2E8B3A);
		// petites feuilles qui pendent sous le cadre
		for (int x = 8; x < w - 6; x += 15) {
			DrawableHelper.fill(m, x, h, x + 3, h + 2, 0xFF4CAF50);
			DrawableHelper.fill(m, x + 1, h + 2, x + 2, h + 4, 0xFF7BD34B);
		}

		int y = pad;
		for (Line l : lines) {
			if (l.bar >= 0) {
				int bw = w - pad * 2;
				DrawableHelper.fill(m, pad - 1, y, pad + bw + 1, y + 8, 0xFF0B1A0E);
				DrawableHelper.fill(m, pad, y + 1, pad + bw, y + 7, 0xFF1E3A24);
				int fw = Math.round(bw * l.bar);
				for (int i = 0; i < fw; i++) {
					DrawableHelper.fill(m, pad + i, y + 1, pad + i + 1, y + 7, hsv(0.80f * i / bw, 0.75f, 1f));
				}
				y += 9;
			} else {
				int x = pad;
				if (l.title) {
					drawLeaf(m, pad, y);
					x = pad + 11;
				}
				tr.drawWithShadow(m, l.text, x, y, l.color);
				y += lh;
			}
		}
		m.pop();
		BOUNDS.put(id, new int[]{p.x, p.y, Math.round(w * p.scale), Math.round((h + 4) * p.scale)});
	}

	static void drawLeaf(MatrixStack m, int x, int y) {
		for (int r = 0; r < LEAF.length; r++) {
			for (int c = 0; c < 8; c++) {
				char ch = LEAF[r].charAt(c);
				if (ch == '.') continue;
				int col = ch == 'd' ? 0xFF2E8B3A : ch == 'l' ? 0xFF7BD34B : 0xFF8B5A2B;
				DrawableHelper.fill(m, x + c, y + r, x + c + 1, y + r + 1, col);
			}
		}
	}

	static int hsv(float h, float s, float v) {
		float r, g, b;
		int i = (int) (h * 6);
		float f = h * 6 - i;
		float p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
		switch (i % 6) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return 0xFF000000 | ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
	}

	// ---------- HUD 1 : session ----------

	static List<Line> buildSession() {
		Session s = HudData.session;
		List<Line> L = new ArrayList<>();
		L.add(Line.title("Session farm  " + Fmt.time(s.activeNow())));
		if (s.lastMs == 0 && s.kills == 0 && s.crops == 0) {
			L.add(Line.text("En attente de gains...", GRAY));
			return L;
		}
		L.add(Line.text("Rubis    " + Fmt.n(s.rubis) + "  (" + Fmt.c(s.perHour(s.rubis)) + "/h)", PINK));
		L.add(Line.text("Argent   " + Fmt.c(s.money) + "  (" + Fmt.c(s.perHour(s.money)) + "/h)", YELLOW));
		L.add(Line.text("Exp      " + Fmt.n(s.exp) + "  (" + Fmt.c(s.perHour(s.exp)) + "/h)", AQUA));
		if (s.kills > 0 || HadHudMod.killP != null)
			L.add(Line.text("Monstres " + Fmt.n(s.kills) + "  (" + Fmt.c(s.perHour(s.kills)) + "/h)", WHITE));
		if (s.crops > 0 || HadHudMod.cropP != null)
			L.add(Line.text("Cultures " + Fmt.n(s.crops) + "  (" + Fmt.c(s.perHour(s.crops)) + "/h)", WHITE));
		return L;
	}

	// ---------- HUD 2 : métier ----------

	static List<Line> buildJob() {
		Job j = HudData.job;
		List<Line> L = new ArrayList<>();
		String name = !j.name.isEmpty() ? j.name : "Métier";
		if (!j.loaded) {
			L.add(Line.title(name));
			L.add(Line.text("Ouvre /jobs (ou touche N)", GRAY));
			return L;
		}
		double cur = j.expNow();
		double remaining = j.expMax - cur;
		L.add(Line.title(name + "  niv. " + j.level + "/" + j.maxLevel));
		if (j.expMax > 0) {
			L.add(Line.bar((float) (cur / j.expMax)));
			L.add(Line.text("Exp  " + Fmt.n(cur) + " / " + Fmt.n(j.expMax)
					+ "  (" + String.format(java.util.Locale.US, "%.1f", 100.0 * cur / j.expMax) + "%)", AQUA));
			if (remaining > 0) {
				L.add(Line.text("Reste  " + Fmt.n(remaining) + " exp", WHITE));
				double perH = HudData.session.perHour(HudData.session.exp);
				L.add(Line.text("Niveau suivant dans  " + (perH > 0 ? Fmt.eta(remaining / perH * 3600) : "-"), GREEN));
			} else {
				L.add(Line.text("Niveau suivant atteint ! (/jobs)", GREEN));
			}
		}
		if (j.position > 0) L.add(Line.text("Classement farm : #" + j.position, GRAY));
		L.add(Line.text("maj /jobs : il y a " + Fmt.ago(j.readAt), GRAY));
		return L;
	}

	// ---------- HUD 3 : classement factions ----------

	static List<Line> buildFactions() {
		HudData.Factions f = HudData.factions;
		List<Line> L = new ArrayList<>();
		L.add(Line.title("Classement factions"));
		if (f.list.isEmpty()) {
			L.add(Line.text("Tape /topfarm (ou touche J)", GRAY));
			return L;
		}
		long mine = f.myRubis();
		boolean known = f.myRank > 0 && mine >= 0;
		for (int i = 0; i < f.list.size(); i++) {
			Faction e = f.list.get(i);
			int rank = i + 1;
			boolean me = rank == f.myRank;
			String diff = me ? "  (toi)" : (known ? "  (" + Fmt.signed(e.rubis - mine) + ")" : "");
			L.add(Line.text("#" + rank + " " + e.name + "  " + Fmt.n(e.rubis) + diff, me ? GREEN : WHITE));
		}
		if (known && f.myRank > f.list.size()) {
			L.add(Line.text("#" + f.myRank + " toi  " + Fmt.n(mine), GREEN));
		}
		if (known) {
			int aboveIdx = Math.min(f.myRank - 2, f.list.size() - 1);
			if (f.myRank >= 2 && aboveIdx >= 0) {
				Faction a = f.list.get(aboveIdx);
				L.add(Line.text("Devant (" + a.name + ") : " + Fmt.n(a.rubis - mine), RED));
			}
			int belowIdx = f.myRank; // index 0-based de la faction juste derrière
			if (belowIdx >= 0 && belowIdx < f.list.size()) {
				Faction b = f.list.get(belowIdx);
				L.add(Line.text("Derrière (" + b.name + ") : " + Fmt.n(mine - b.rubis), GREEN));
			}
		}
		L.add(Line.text("maj il y a " + Fmt.ago(f.updated), GRAY));
		return L;
	}

	// ---------- HUD 4 : classement farmeurs ----------

	static List<Line> buildFarmers() {
		Config cfg = Config.get();
		int p = cfg.periodIndex();
		List<Line> L = new ArrayList<>();
		L.add(Line.title("Top farm - " + Config.PERIOD_LABELS[p]));

		List<FarmerEntry> es = new ArrayList<>();
		for (FarmerEntry e : HudData.farmers.list) if (e.v[p] >= 0) es.add(e);
		if (es.isEmpty()) {
			L.add(Line.text("Ouvre le menu Classement des farmeurs", GRAY));
			L.add(Line.text("(touche M : changer de période)", GRAY));
			return L;
		}
		es.sort((a, b) -> Long.compare(b.v[p], a.v[p]));

		String me = MinecraftClient.getInstance().getSession().getUsername();
		int myIdx = -1;
		for (int i = 0; i < es.size(); i++) if (es.get(i).name.equalsIgnoreCase(me)) myIdx = i;
		long mine = myIdx >= 0 ? es.get(myIdx).v[p] : -1;

		int n = Math.min(Math.max(cfg.topCount, 1), es.size());
		for (int i = 0; i < n; i++) L.add(farmerLine(es.get(i), i, p, mine, myIdx == i));
		if (myIdx >= n) {
			L.add(Line.text("...", GRAY));
			L.add(farmerLine(es.get(myIdx), myIdx, p, mine, true));
		}
		if (myIdx > 0) {
			FarmerEntry a = es.get(myIdx - 1);
			L.add(Line.text("Devant (" + a.name + ") : " + Fmt.n(a.v[p] - mine), RED));
		}
		if (myIdx >= 0 && myIdx < es.size() - 1) {
			FarmerEntry b = es.get(myIdx + 1);
			L.add(Line.text("Derrière (" + b.name + ") : " + Fmt.n(mine - b.v[p]), GREEN));
		}
		if (myIdx < 0 && HudData.job.position > 0 && HudData.job.profileRubis >= 0) {
			L.add(Line.text("Toi #" + HudData.job.position + " : " + Fmt.n(HudData.job.profileRubis) + " (profil)", GREEN));
		}
		L.add(Line.text("maj il y a " + Fmt.ago(HudData.farmers.updated), GRAY));
		return L;
	}

	private static Line farmerLine(FarmerEntry e, int idx, int p, long mine, boolean me) {
		int rank = e.r[p] > 0 ? e.r[p] : idx + 1;
		String diff = me ? "  (toi)" : (mine >= 0 ? "  (" + Fmt.signed(e.v[p] - mine) + ")" : "");
		return Line.text("#" + rank + " " + e.name + "  " + Fmt.n(e.v[p]) + diff, me ? GREEN : WHITE);
	}
}
