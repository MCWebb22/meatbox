package meatbox.tech;

/**
 * =============================================================================
 *  UNITS  -  sizes in metres and feet, years as BCE / CE.
 * =============================================================================
 *  size(10, 10, 5)  ->  "10 x 10 x 5 m (33 x 33 x 16 ft)"
 *  size(4, 4, 0)    ->  "4 x 4 m (13 x 13 ft), open air"
 *  Sizes are length x width x height. A round building gives its diameter twice.
 */
public final class Units {
    private Units() {}

    public static final double FT_PER_M = 3.28084;

    /** "10 x 10 x 5 m (33 x 33 x 16 ft)". Height 0 = no roof. */
    public static String size(double l, double w, double h) {
        if (h <= 0) return m(l) + " x " + m(w) + " m (" + ft(l) + " x " + ft(w) + " ft), open air";
        return m(l) + " x " + m(w) + " x " + m(h) + " m (" + ft(l) + " x " + ft(w) + " x " + ft(h) + " ft)";
    }

    /** Metres: whole numbers plain, else one decimal ("2.5"). */
    public static String m(double v) {
        if (Math.abs(v - Math.round(v)) < 1e-9) return Long.toString(Math.round(v));
        return String.format(java.util.Locale.ROOT, "%.1f", v);
    }

    /** Feet, rounded to the nearest foot (at least 1). */
    public static String ft(double metres) { return Long.toString(Math.max(1, Math.round(metres * FT_PER_M))); }

    /** -12000 -> "12,000 BCE", 1450 -> "1450 CE", -2600000 -> "2.6 million years ago". */
    public static String year(int y) {
        if (y <= -100_000) {
            double my = (-y) / 1_000_000.0;
            if (my >= 1) return String.format(java.util.Locale.ROOT, "%s million years ago", trim(my));
            return String.format(java.util.Locale.ROOT, "%,d years ago", -y);
        }
        if (y < 0) return String.format(java.util.Locale.ROOT, "%,d BCE", -y);
        return y + " CE";
    }

    /** A number with 2 decimal places and the trailing zeros dropped ("1.5", "2"). */
    static String trim(double v) {
        String s = String.format(java.util.Locale.ROOT, "%.2f", v);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }
}
