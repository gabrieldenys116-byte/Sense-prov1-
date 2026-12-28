package com.sensi.gamespace.core;

import java.util.*;

/** Banco de celulares: marca -> modelos, mais códigos (Build.MODEL) -> nome comercial. */
public final class Catalog {
    public final Map<String, TreeSet<String>> brands = new LinkedHashMap<>();
    public final Map<String, String[]> codes = new HashMap<>();

    public void add(String brand, String model) {
        brand = brand.trim(); model = model.trim();
        if (brand.isEmpty() || model.isEmpty()) return;
        brands.computeIfAbsent(brand, k -> new TreeSet<>(String.CASE_INSENSITIVE_ORDER)).add(model);
    }

    /** Aceita "Marca|m1;m2" ou o CSV de aparelhos do Google Play. Retorna quantos foram lidos. */
    public int load(String text) {
        int n = 0;
        boolean google = text.replace("\uFEFF", "").startsWith("Retail Branding");
        for (String line : text.replace("\uFEFF", "").split("\r?\n")) {
            if (google) {
                List<String> c = csv(line);
                if (c.size() < 4) continue;
                String brand = brandFor(c.get(0));
                if (brand == null || c.get(1).trim().isEmpty()) continue;
                add(brand, c.get(1));
                codes.put(c.get(3).trim().toLowerCase(Locale.ROOT), new String[]{brand, c.get(1).trim()});
                n++;
            } else {
                String[] p = line.split("\\|", 2);
                if (p.length < 2) continue;
                for (String m : p[1].split(";")) if (!m.trim().isEmpty()) { add(p[0], m); n++; }
            }
        }
        return n;
    }

    public static String brandFor(String raw) {
        switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "samsung": return "Samsung Galaxy";
            case "motorola": return "Motorola Moto";
            case "xiaomi": return "Xiaomi";
            case "redmi": return "Redmi";
            case "poco": return "POCO";
            case "infinix": return "Infinix";
            case "tecno": return "Tecno";
            case "realme": return "Realme";
            case "oppo": return "OPPO";
            case "vivo": return "Vivo";
            case "asus": return "ASUS ROG";
            case "oneplus": return "OnePlus";
            case "huawei": return "Huawei";
            case "honor": return "Honor";
            default: return null;
        }
    }

    static List<String> csv(String line) {
        List<String> out = new ArrayList<>(); StringBuilder b = new StringBuilder(); boolean q = false;
        for (char ch : line.toCharArray()) {
            if (ch == '"') q = !q;
            else if (ch == ',' && !q) { out.add(b.toString()); b.setLength(0); }
            else b.append(ch);
        }
        out.add(b.toString());
        return out;
    }

    public List<String[]> search(String query, String brandFilter) {
        String[] words = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
        List<String[]> out = new ArrayList<>();
        for (Map.Entry<String, TreeSet<String>> e : brands.entrySet()) {
            if (brandFilter != null && !brandFilter.equals(e.getKey())) continue;
            for (String m : e.getValue()) {
                String full = (e.getKey() + " " + m).toLowerCase(Locale.ROOT);
                boolean ok = true;
                for (String w : words) ok &= full.contains(w);
                if (ok) out.add(new String[]{e.getKey(), m});
                if (out.size() >= 100) return out;
            }
        }
        return out;
    }
}
