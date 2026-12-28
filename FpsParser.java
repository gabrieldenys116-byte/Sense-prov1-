package com.sensi.gamespace.core;

/** Lê "dumpsys SurfaceFlinger --timestats -dump". Devolve -1 se não houver dado do jogo. */
public final class FpsParser {
    public static float parse(String dump) {
        boolean game = false; float best = -1; long bestFrames = 0, frames = 0;
        for (String raw : dump.split("\n")) {
            String line = raw.trim();
            if (line.startsWith("layerName")) {
                game = line.contains("com.dts.freefire"); frames = 0;
            } else if (game && line.startsWith("totalFrames")) {
                frames = (long) number(line);
            } else if (game && line.startsWith("averageFPS")) {
                float v = number(line);
                if (frames > bestFrames && v > 0) { best = v; bestFrames = frames; }
            }
        }
        return best;
    }
    private static float number(String line) {
        try { return Float.parseFloat(line.substring(line.indexOf('=') + 1).trim()); }
        catch (NumberFormatException e) { return -1; }
    }
}
