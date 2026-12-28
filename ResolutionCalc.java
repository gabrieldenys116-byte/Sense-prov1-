package com.sensi.gamespace.core;

public final class ResolutionCalc {
    /** Perfis de referência. dpWidth = largura lógica usada para a escala visual. */
    public static final class Profile {
        public final String name; public final int w, h, ppi, dpWidth;
        Profile(String name, int w, int h, int ppi, int dpWidth) {
            this.name = name; this.w = w; this.h = h; this.ppi = ppi; this.dpWidth = dpWidth;
        }
    }
    public static final Profile[] PROFILES = {
        new Profile("iPhone 13", 1170, 2532, 460, 390),
        new Profile("iPhone 16", 1179, 2556, 460, 393),
        new Profile("Galaxy S25 Ultra", 1440, 3120, 498, 384),
        new Profile("Infinix GT 30 Pro", 1224, 2720, 440, 408),
    };

    /** Adapta a referência à tela real: nunca amplia e mantém a proporção do aparelho. {w, h, dpi} */
    public static int[] fit(int refW, int dpWidth, int nativeW, int nativeH) {
        int w = Math.min(refW, nativeW) / 2 * 2;
        int h = (int) Math.round((double) w * nativeH / nativeW / 2) * 2;
        h = Math.min(h, nativeH);
        return new int[]{w, h, SensiEngine.clamp(Math.round(w * 160f / dpWidth), 120, 640)};
    }

    /** null se seguro; senão, o motivo da recusa. */
    public static String validate(int w, int h, int dpi, int nativeW, int nativeH) {
        if (w < 480 || w > nativeW || h < 800 || h > nativeH)
            return "Resolução fora do limite: de 480x800 até " + nativeW + "x" + nativeH + ".";
        double diff = Math.abs((double) h / w - (double) nativeH / nativeW) / ((double) nativeH / nativeW);
        if (diff > 0.02) return "Proporção diferente da tela (distorce a imagem ou cria bordas).";
        float dp = w * 160f / dpi;
        if (dpi < 120 || dpi > 640 || dp < 320 || dp > 600)
            return "DPI " + dpi + " deixaria a interface inutilizável nesta resolução.";
        return null;
    }

    public static String ratio(int w, int h) {
        return String.format(java.util.Locale.US, "%.2f:9", 9.0 * Math.max(w, h) / Math.min(w, h));
    }
}
