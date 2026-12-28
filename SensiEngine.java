package com.sensi.gamespace.core;

import java.util.Random;

/** Calcula um ponto de partida (escala 0-200 do Free Fire). Não são valores testados por aparelho. */
public final class SensiEngine {
    public static final String[] STYLES = {"Capa", "Puxada", "Precisão", "Curta distância", "Longa distância"};
    public static final String[] LABELS = {"Geral", "Ponto vermelho", "Mira 2x", "Mira 4x", "Mira AWM", "Olhadinha", "DPI sugerido", "Botão de tiro (%)"};
    private static final int[] BASE = {170, 162, 152, 142, 90, 150};
    private static final int[][] STYLE = {
        {12, 8, 2, 0, 0, 8}, {16, 14, 8, 4, 0, 4}, {-18, -14, -12, -14, -8, -6},
        {14, 12, -2, -10, -6, 14}, {-10, -8, 4, 8, 6, -4}};

    /** tier: 0 entrada, 1 intermediário, 2 topo de linha. */
    public static int[] generate(int hz, int dpi, int tier, int style, long seed) {
        Random r = new Random(seed);
        int device = (tier == 0 ? 8 : tier == 2 ? -4 : 0) + (hz >= 120 ? -4 : hz <= 60 ? 4 : 0)
                + (dpi < 320 ? 4 : dpi > 480 ? -4 : 0);
        int[] out = new int[8];
        for (int i = 0; i < 6; i++) out[i] = clamp(BASE[i] + STYLE[style][i] + device + r.nextInt(11) - 5, 0, 200);
        // DPI: no máximo 20% acima do atual, para não deformar a interface.
        double bump = style == 1 || style == 3 ? 1.15 : style == 2 ? 1.0 : 1.08;
        out[6] = clamp((int) Math.round(dpi * bump / 10.0) * 10, 120, (int) (dpi * 1.2));
        int button = style == 0 || style == 1 ? 48 : style == 3 ? 55 : 45;
        out[7] = button + r.nextInt(7) - 3;
        return out;
    }

    public static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }
}
