package fr.hadhud;

import java.util.ArrayList;
import java.util.List;

public final class HudData {
	private HudData() {}

	public static final Session session = new Session();
	public static final Job job = new Job();
	public static final Factions factions = new Factions();
	public static final Farmers farmers = new Farmers();

	/** Session de farm : cumul des gains lus dans l'actionbar. */
	public static final class Session {
		public double money, rubis, exp;
		public int kills, crops;
		public long activeMs, lastMs;
		public long lastGainHash;
		public long lastGainAt;

		public void reset() {
			job.rebase();
			money = rubis = exp = 0;
			kills = crops = 0;
			activeMs = 0;
			lastMs = 0;
			lastGainHash = 0;
			lastGainAt = 0;
			job.sessionExpAtRead = 0;
		}

		public void touch() {
			long now = System.currentTimeMillis();
			long idle = Config.get().idleSeconds * 1000L;
			if (lastMs > 0) activeMs += Math.min(now - lastMs, idle);
			lastMs = now;
		}

		public long activeNow() {
			long now = System.currentTimeMillis();
			long idle = Config.get().idleSeconds * 1000L;
			return activeMs + (lastMs > 0 ? Math.min(now - lastMs, idle) : 0);
		}

		public double perHour(double v) {
			if (v == 0) return 0;
			double hours = Math.max(activeNow(), 20_000) / 3_600_000.0;
			return v / hours;
		}
	}

	/** Profil de métier lu dans le menu "Mon métier". */
	public static final class Job {
		public boolean loaded;
		public String name = "";
		public int level, maxLevel;
		public double exp, expMax;
		public int position = -1;
		public long profileRubis = -1;
		public double sessionExpAtRead;
		public long readAt;

		/** Exp actuelle = exp lue au dernier /jobs + exp gagnée depuis. */
		public double expNow() {
			return exp + (session.exp - sessionExpAtRead);
		}

		public void rebase() {
			if (loaded) exp = expNow();
		}
	}

	public static final class Faction {
		public final String name;
		public final long rubis;

		public Faction(String name, long rubis) {
			this.name = name;
			this.rubis = rubis;
		}
	}

	public static final class Factions {
		public final List<Faction> list = new ArrayList<>();
		public int myRank = -1;
		public long myRubisLine = -1;
		public long updated;
		public long collectUntil;

		public void begin() {
			list.clear();
			myRank = -1;
			myRubisLine = -1;
			collectUntil = System.currentTimeMillis() + 4000;
			updated = System.currentTimeMillis();
		}

		public boolean collecting() {
			return System.currentTimeMillis() < collectUntil;
		}

		public long myRubis() {
			if (myRank >= 1 && myRank <= list.size()) return list.get(myRank - 1).rubis;
			return myRubisLine;
		}
	}

	public static final class FarmerEntry {
		public int rank;
		public String name = "";
		public String faction = "";
		/** valeurs : 0 = semaine, 1 = aujourd'hui, 2 = mois (-1 = inconnu) */
		public final long[] v = {-1, -1, -1};
		public final int[] r = {-1, -1, -1};
	}

	public static final class Farmers {
		public List<FarmerEntry> list = new ArrayList<>();
		public long updated;
	}
}
