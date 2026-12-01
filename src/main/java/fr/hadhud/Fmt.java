package fr.hadhud;

import java.util.Locale;

public final class Fmt {
	private Fmt() {}

	public static String n(double v) {
		return String.format(Locale.US, "%,d", Math.round(v));
	}

	public static String signed(long v) {
		return (v >= 0 ? "+" : "-") + String.format(Locale.US, "%,d", Math.abs(v));
	}

	/** Format compact : 1.2k, 3.45M, 11.04Md */
	public static String c(double v) {
		double a = Math.abs(v);
		if (a >= 1e9) return String.format(Locale.US, "%.2fMd", v / 1e9);
		if (a >= 1e6) return String.format(Locale.US, "%.2fM", v / 1e6);
		if (a >= 1e3) return String.format(Locale.US, "%.1fk", v / 1e3);
		return String.format(Locale.US, "%.0f", v);
	}

	public static String time(long ms) {
		long s = ms / 1000;
		return String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
	}

	public static String eta(double seconds) {
		if (Double.isNaN(seconds) || Double.isInfinite(seconds) || seconds <= 0) return "-";
		long s = (long) seconds;
		if (s >= 86400) return String.format(Locale.US, "%dj %dh", s / 86400, (s / 3600) % 24);
		if (s >= 3600) return String.format(Locale.US, "%dh%02d", s / 3600, (s / 60) % 60);
		if (s >= 60) return (s / 60) + " min";
		return s + " s";
	}

	public static String ago(long ts) {
		if (ts <= 0) return "jamais";
		long s = (System.currentTimeMillis() - ts) / 1000;
		if (s < 60) return s + " s";
		if (s < 3600) return (s / 60) + " min";
		return (s / 3600) + " h";
	}
}
