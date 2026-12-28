package com.sensi.gamespace;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import com.sensi.gamespace.core.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class MainActivity extends Activity {
    private static final int IMPORT = 7;
    private final Catalog catalog = new Catalog();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Monitor monitor = new Monitor();
    private DisplayControl display;
    private LinearLayout content;
    private String brand, model;
    private int style, tier = 1, hz = 60, tab;
    private int[] sensi;
    private long monitorRun;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        display = new DisplayControl(this);
        display.recover();
        loadCatalog();
        detect();
        float rate = getWindowManager().getDefaultDisplay().getRefreshRate();
        for (int r : new int[]{60, 90, 120, 144, 165}) if (Math.abs(rate - r) < Math.abs(rate - hz)) hz = r;

        LinearLayout root = Ui.column(this);
        root.setPadding(dp(12), dp(8), dp(12), 0);
        root.addView(Ui.title(this, "◢ SENSI GAME SPACE PRO — ULTRA ◣"));
        LinearLayout tabs = new LinearLayout(this);
        String[] names = {"🎯 Sensi", "🖥 Tela", "📊 Monitor", "🎮 Painel"};
        for (int i = 0; i < names.length; i++) {
            int n = i;
            Button t = Ui.button(this, names[i], () -> open(n));
            t.setTextSize(11); t.setAllCaps(false);
            tabs.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        root.addView(tabs);
        content = Ui.column(this);
        ScrollView sc = new ScrollView(this);
        sc.addView(content);
        root.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        open(getIntent().getIntExtra("tab", 0));
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); open(i.getIntExtra("tab", tab)); }
    @Override protected void onResume() { super.onResume(); if (content != null) open(tab); }
    @Override protected void onPause() { super.onPause(); monitorRun++; monitor.stop(this); }

    private int dp(int v) { return Ui.dp(this, v); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private void add(View v) { content.addView(v); }
    private void label(String s) { add(Ui.text(this, s, 14, Color.WHITE)); }
    private void action(String s, Runnable r) { add(Ui.button(this, s, r)); }

    private void open(int n) {
        tab = n; monitorRun++;
        content.removeAllViews();
        content.setAlpha(0); content.animate().alpha(1).setDuration(250);
        if (n == 0) sensiTab(); else if (n == 1) screenTab(); else if (n == 2) monitorTab(); else panelTab();
    }

    // ---------- Banco de celulares ----------
    private void loadCatalog() {
        try (InputStream in = getAssets().open("devices.txt")) { catalog.load(read(in)); }
        catch (IOException e) { toast("Falha ao abrir o banco"); }
        for (String name : new String[]{"custom.txt", "imported.txt"}) {
            try (InputStream in = openFileInput(name)) { catalog.load(read(in)); }
            catch (IOException ignored) { }
        }
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) > 0; ) {
            out.write(buf, 0, n);
            if (out.size() > 20_000_000) throw new IOException("Arquivo grande demais");
        }
        byte[] b = out.toByteArray();
        boolean utf16 = b.length > 1 && ((b[0] == -1 && b[1] == -2) || (b[0] == -2 && b[1] == -1));
        return new String(b, utf16 ? StandardCharsets.UTF_16 : StandardCharsets.UTF_8);
    }

    private void detect() {
        String[] hit = catalog.codes.get(Build.MODEL.toLowerCase(Locale.ROOT));
        if (hit != null) { brand = hit[0]; model = hit[1]; return; }
        brand = Catalog.brandFor(Build.BRAND);
        if (brand == null) brand = Build.MANUFACTURER;
        model = Build.MODEL;
        // Só troca o código pelo nome comercial quando a correspondência é exata.
        for (String m : catalog.brands.getOrDefault(brand, new TreeSet<>()))
            if (m.equalsIgnoreCase(Build.MODEL) || (brand + " " + m).equalsIgnoreCase(Build.MODEL)) model = m;
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req != IMPORT || res != RESULT_OK || data == null) return;
        try (InputStream in = getContentResolver().openInputStream(data.getData())) {
            String text = read(in);
            int n = new Catalog().load(text);
            if (n == 0) { toast("Nenhum aparelho reconhecido no arquivo"); return; }
            try (OutputStream out = openFileOutput("imported.txt", MODE_PRIVATE)) { out.write(text.getBytes(StandardCharsets.UTF_8)); }
            catalog.load(text); detect(); open(0);
            toast(n + " registros importados");
        } catch (IOException e) { toast("Erro: " + e.getMessage()); }
    }

    private void newDevice() {
        LinearLayout box = Ui.column(this);
        EditText b = new EditText(this), m = new EditText(this);
        b.setHint("Marca"); m.setHint("Modelo"); box.addView(b); box.addView(m);
        new AlertDialog.Builder(this).setTitle("Cadastrar modelo").setView(box).setPositiveButton("Salvar", (d, w) -> {
            String bn = b.getText().toString().replaceAll("[|;\n]", " ").trim(), mn = m.getText().toString().replaceAll("[|;\n]", " ").trim();
            if (bn.isEmpty() || mn.isEmpty()) { toast("Preencha marca e modelo"); return; }
            try (OutputStream out = openFileOutput("custom.txt", MODE_APPEND)) { out.write((bn + "|" + mn + "\n").getBytes(StandardCharsets.UTF_8)); }
            catch (IOException e) { toast("Erro ao salvar"); return; }
            catalog.add(bn, mn); brand = bn; model = mn; open(0);
        }).setNegativeButton("Cancelar", null).show();
    }

    // ---------- Sensi ----------
    private String key() { return brand + " " + model; }
    private SharedPreferences saved() { return getSharedPreferences("sensi", MODE_PRIVATE); }

    private Spinner spinner(String[] items, int selected, java.util.function.IntConsumer onPick) {
        Spinner s = new Spinner(this);
        s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items));
        s.setSelection(selected);
        s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> a, View v, int pos, long id) { onPick.accept(pos); }
            public void onNothingSelected(AdapterView<?> a) { }
        });
        return s;
    }

    private void sensiTab() {
        TextView selected = Ui.title(this, "📱 " + key());
        add(selected);
        sensi = null;
        List<String> brands = new ArrayList<>(catalog.brands.keySet());
        brands.add(0, "Todas as marcas");
        String[] filter = {null};
        EditText search = new EditText(this);
        search.setHint("Pesquisar celular..."); search.setSingleLine();
        LinearLayout results = Ui.column(this);
        TextView out = Ui.text(this, "", 16, Color.WHITE);
        Runnable find = () -> {
            results.removeAllViews();
            String q = search.getText().toString();
            if (q.trim().isEmpty() && filter[0] == null) return;
            List<String[]> hits = catalog.search(q, filter[0]);
            for (String[] h : hits.subList(0, Math.min(8, hits.size())))
                results.addView(Ui.button(this, h[0] + " " + h[1], () -> {
                    brand = h[0]; model = h[1]; selected.setText("📱 " + key());
                    results.removeAllViews(); sensi = null; out.setText(""); showSaved(out);
                }));
            if (hits.size() > 8) results.addView(Ui.text(this, "+ " + (hits.size() - 8) + " — digite mais para filtrar", 12, Color.GRAY));
        };
        add(spinner(brands.toArray(new String[0]), 0, i -> { filter[0] = i == 0 ? null : brands.get(i); find.run(); }));
        add(search);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { find.run(); }
            public void afterTextChanged(Editable e) { }
        });
        add(results);
        action("＋ CADASTRAR MODELO", this::newDevice);
        action("⇪ IMPORTAR BANCO (CSV/TXT)", () -> startActivityForResult(
                new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), IMPORT));
        label("Categoria do aparelho");
        add(spinner(new String[]{"Entrada", "Intermediário", "Topo de linha"}, tier, i -> tier = i));
        label("Taxa de atualização da tela");
        int[] rates = {60, 90, 120, 144, 165};
        add(spinner(new String[]{"60 Hz", "90 Hz", "120 Hz", "144 Hz", "165 Hz"}, Math.max(0, Arrays.binarySearch(rates, hz)), i -> hz = rates[i]));
        label("Estilo");
        add(spinner(SensiEngine.STYLES, style, i -> style = i));
        action("⚡ GERAR SENSI", () -> generate(out, 0));
        action("🔄 NOVA SENSI", () -> generate(out, System.nanoTime()));
        add(out);
        action("💾 SALVAR SENSI", () -> {
            if (sensi == null) { toast("Gere uma sensi primeiro"); return; }
            saved().edit().putString(key(), out.getText().toString()).apply();
            toast("Salva para " + key());
        });
        action("📋 COPIAR CONFIGURAÇÃO", () -> {
            if (out.getText().length() == 0) { toast("Nada para copiar"); return; }
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Sensi", out.getText()));
            toast("Copiado");
        });
        add(Ui.text(this, "Valores calculados como ponto de partida (escala 0–200). Ajuste no treino. "
                + "DPI alto pode ser desconfortável; teste antes.", 12, Color.GRAY));
        showSaved(out);
    }

    private void showSaved(TextView out) {
        String s = saved().getString(key(), null);
        if (s != null) out.setText(s);
    }

    private void generate(TextView out, long extra) {
        int dpi = getResources().getDisplayMetrics().densityDpi;
        sensi = SensiEngine.generate(hz, dpi, tier, style, (key() + style + tier + hz).hashCode() + extra);
        StringBuilder b = new StringBuilder("SENSI " + SensiEngine.STYLES[style].toUpperCase(new Locale("pt", "BR")) + " — " + key() + "\n");
        for (int i = 0; i < sensi.length; i++) b.append(SensiEngine.LABELS[i]).append(": ").append(sensi[i]).append('\n');
        b.append("(DPI baseado no aparelho em uso: ").append(dpi).append(")");
        out.setText(b);
        out.setAlpha(0); out.animate().alpha(1).setDuration(400);
    }

    // ---------- Resolução ----------
    private void screenTab() {
        add(Ui.title(this, "RESOLUÇÃO PRO"));
        if (!display.hasPermission()) {
            String cmd = "adb shell pm grant " + getPackageName() + " android.permission.WRITE_SECURE_SETTINGS";
            label("Para mudar resolução/DPI sem root, conceda a permissão uma única vez via ADB:\n\n" + cmd);
            action("COPIAR COMANDO", () -> {
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("adb", cmd));
                toast("Copiado");
            });
            return;
        }
        int[] init, now;
        try { init = display.read(true); now = display.read(false); }
        catch (Exception e) {
            label("É preciso liberar o acesso às funções de tela do Android. Isso altera a configuração de sistema "
                    + "hidden_api_policy (vale para todos os apps) até você desfazer.");
            action("LIBERAR E FECHAR O APP", () -> {
                if (display.unlockIfNeeded()) { finishAndRemoveTask(); android.os.Process.killProcess(android.os.Process.myPid()); }
                else toast("Este aparelho não permite: " + e.getClass().getSimpleName());
            });
            return;
        }
        label("Original: " + describe(init) + "\nAtual: " + describe(now));
        for (ResolutionCalc.Profile p : ResolutionCalc.PROFILES) {
            int[] t = ResolutionCalc.fit(p.w, p.dpWidth, init[0], init[1]);
            profile(p.name, "Referência: " + p.w + "x" + p.h + " · ~" + p.ppi + " ppi · " + ResolutionCalc.ratio(p.w, p.h)
                    + "\nNeste aparelho: " + describe(t) + "\nEscala: " + p.dpWidth + " dp de largura", t, init, now);
        }
        profile("Original do aparelho", describe(init), init, init, now);
        add(Ui.title(this, "Personalizada"));
        EditText w = number("Largura", now[0]), h = number("Altura", now[1]), d = number("DPI", now[2]);
        buttons(() -> new int[]{value(w), value(h), value(d)}, init, now);
        action("↺ RESTAURAR ORIGINAL", () -> {
            try { display.restoreOriginal(); toast("Restaurado"); open(1); }
            catch (Exception e) { toast("Falhou: " + e.getMessage()); }
        });
        action("Desfazer liberação de API interna", () -> { display.relock(); toast("Desfeito"); });
        add(Ui.text(this, "Perfis de iPhone são só referência de resolução e escala: a tela continua sendo a do seu Android.", 12, Color.GRAY));
    }

    private void profile(String name, String desc, int[] target, int[] init, int[] now) {
        add(Ui.title(this, name));
        label(desc);
        buttons(() -> target, init, now);
    }

    private interface Target { int[] get(); }

    private void buttons(Target t, int[] init, int[] now) {
        action("APLICAR RESOLUÇÃO", () -> { int[] v = t.get(); apply(new int[]{v[0], v[1], scaled(v[0], now)}, init, 15); });
        action("APLICAR DPI", () -> apply(new int[]{now[0], now[1], t.get()[2]}, init, 15));
        action("TESTAR CONFIGURAÇÃO (10 s)", () -> apply(t.get(), init, 10));
    }

    /** Ao mudar só a resolução, mantém o mesmo tamanho visual. */
    private static int scaled(int newW, int[] now) { return Math.round((float) now[2] * newW / now[0]); }

    private void apply(int[] v, int[] init, int seconds) {
        boolean factory = Arrays.equals(v, init);
        String problem = factory ? null : ResolutionCalc.validate(v[0], v[1], v[2], init[0], init[1]);
        if (problem != null) { toast(problem); return; }
        AlertDialog[] dialog = new AlertDialog[1];
        try {
            display.applyWithTimeout(v, seconds, () -> {
                if (dialog[0] != null && !isDestroyed()) dialog[0].dismiss();
                toast("Configuração anterior restaurada");
                if (tab == 1) open(1);
            });
        } catch (Exception e) { toast("O Android recusou: " + e.getMessage()); return; }
        dialog[0] = new AlertDialog.Builder(this).setTitle("Manter " + describe(v) + "?")
                .setMessage("Volta sozinho em " + seconds + " segundos.")
                .setCancelable(false)
                .setPositiveButton("Manter", (d, x) -> { display.confirm(); open(1); })
                .setNegativeButton("Voltar", (d, x) -> { display.revert(); open(1); }).show();
    }

    private static String describe(int[] v) {
        return v[0] + "x" + v[1] + " · " + v[2] + " dpi · " + ResolutionCalc.ratio(v[0], v[1]);
    }

    private EditText number(String hint, int value) {
        label(hint);
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER); e.setText(String.valueOf(value));
        add(e);
        return e;
    }

    private static int value(EditText e) {
        try { return Integer.parseInt(e.getText().toString()); } catch (NumberFormatException x) { return 0; }
    }

    // ---------- Monitor ----------
    private void monitorTab() {
        LinearLayout gauges = new LinearLayout(this);
        GaugeView cpu = new GaugeView(this, "CPU freq"), gpu = new GaugeView(this, "GPU");
        gauges.addView(cpu, new LinearLayout.LayoutParams(0, dp(150), 1));
        gauges.addView(gpu, new LinearLayout.LayoutParams(0, dp(150), 1));
        add(gauges);
        TextView info = Ui.text(this, "Lendo...", 16, Color.WHITE);
        info.setPadding(dp(12), dp(12), dp(12), dp(12));
        add(info);
        Ui.rgb(info);
        long run = monitorRun;
        Context app = getApplicationContext();
        new Thread(() -> {
            while (run == monitorRun) {
                Monitor.Sample s = monitor.read(app);
                main.post(() -> {
                    if (run != monitorRun) return;
                    cpu.set(s.cpu); gpu.set(s.gpu);
                    info.setText("FPS do jogo: " + Monitor.na(s.fps, "")
                            + "\nRAM usada: " + s.ramUsed + " MB\nRAM livre: " + s.ramFree + " MB"
                            + "\nBateria: " + s.battery + "%\nTemperatura da bateria: " + Monitor.na(s.temp, " °C")
                            + "\nEstado térmico: " + s.thermal + "\nFrequência da tela: " + Monitor.na(s.hz, " Hz")
                            + "\nResolução: " + s.width + "x" + s.height + "\nDPI: " + s.dpi);
                });
                SystemClock.sleep(2000);
            }
        }).start();
        add(Ui.text(this, "N/D = o Android deste aparelho não libera o dado. FPS é experimental e exige:\n"
                + "adb shell pm grant " + getPackageName() + " android.permission.DUMP", 12, Color.GRAY));
    }

    // ---------- Painel ----------
    private void panelTab() {
        add(Ui.title(this, "Painel flutuante"));
        label("Abre uma janela sobre os jogos. Arraste, minimize e ajuste a transparência.");
        action("▶ ABRIR PAINEL", () -> {
            if (!Settings.canDrawOverlays(this)) {
                toast("Permita 'Sobrepor a outros apps' e volte");
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
                return;
            }
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1);
            startForegroundService(new Intent(this, OverlayService.class));
        });
        action("■ FECHAR PAINEL", () -> stopService(new Intent(this, OverlayService.class)));
        action(GamerMode.active(this) ? "🎮 DESLIGAR MODO GAMER" : "🎮 LIGAR MODO GAMER", () -> { GamerMode.toggle(this); open(3); });
        label("Modo gamer = Não Perturbe. O painel aberto também mantém a tela ligada. Ele não promete aumentar FPS.");
    }
}
