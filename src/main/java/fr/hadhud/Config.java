package fr.hadhud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class Config {
	public static final String[] IDS = {"session", "job", "factions", "farmers"};
	public static final String[] TITLES = {"Session farm", "Métier", "Classement factions", "Top farm"};
	public static final String[] PERIODS = {"week", "day", "month"};
	public static final String[] PERIOD_LABELS = {"Semaine", "Aujourd'hui", "Mois"};

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Config INSTANCE = new Config();

	public static final class HudPos {
		public int x = 6;
		public int y = 40;
		public boolean enabled = true;
		public float scale = 1.0f;
	}

	public Map<String, HudPos> huds = new LinkedHashMap<>();

	/** Commandes (sans le slash). */
	public String topFarmCommand = "topfarm";
	public String jobsCommand = "jobs";
	/** Commande qui ouvre le menu "Classement des farmeurs" (laisse vide si tu l'ouvres à la main). */
	public String farmersCommand = "";

	/** Regex optionnelles pour compter monstres / cultures depuis un message (chat ou actionbar).
	 *  Si le 1er groupe est un nombre il est ajouté, sinon +1 par message. Vide = comptage automatique côté client. */
	public String killRegex = "";
	public String cropRegex = "";

	/** Période du classement farmeurs : week, day ou month. */
	public String period = "week";
	/** Nombre de lignes affichées dans le HUD classement farmeurs. */
	public int topCount = 5;
	/** Au-delà de ce temps sans gain, le chrono de session se met en pause (secondes). */
	public int idleSeconds = 120;
	/** Un message de gain identique au précédent reçu dans cet intervalle (ms) est ignoré (le serveur le renvoie en boucle). */
	public int repeatWindowMs = 1500;

	public static Config get() {
		return INSTANCE;
	}

	public HudPos pos(String id) {
		return huds.computeIfAbsent(id, k -> {
			HudPos p = new HudPos();
			switch (k) {
				case "session" -> { p.x = 6; p.y = 110; }
				case "job" -> { p.x = 6; p.y = 190; }
				case "factions" -> { p.x = 6; p.y = 270; }
				default -> { p.x = 200; p.y = 40; }
			}
			return p;
		});
	}

	public int periodIndex() {
		for (int i = 0; i < PERIODS.length; i++) if (PERIODS[i].equalsIgnoreCase(period)) return i;
		return 0;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("hadhud.json");
	}

	public static void load() {
		try {
			Path p = path();
			if (Files.exists(p)) {
				Config c = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), Config.class);
				if (c != null) INSTANCE = c;
			}
		} catch (Exception e) {
			System.err.println("[HadHUD] config illisible, valeurs par défaut : " + e);
		}
		if (INSTANCE.huds == null) INSTANCE.huds = new LinkedHashMap<>();
		for (String id : IDS) INSTANCE.pos(id);
		INSTANCE.save();
	}

	public void save() {
		try {
			Files.writeString(path(), GSON.toJson(this), StandardCharsets.UTF_8);
		} catch (IOException e) {
			System.err.println("[HadHUD] impossible de sauvegarder la config : " + e);
		}
	}
}
