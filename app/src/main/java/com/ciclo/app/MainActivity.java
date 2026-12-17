package com.ciclo.app;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.BounceInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Iterator;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class MainActivity extends Activity {

    static final String[] FLOWS = {"Manchado", "Leve", "Medio", "Abundante"};
    static final String[] SYMPTOMS = {"Cólicos", "Dolor de cabeza", "Hinchazón", "Pechos sensibles",
            "Acné", "Cansancio", "Antojos", "Dolor lumbar"};
    static final String[] MOODS = {"Bien", "Con energía", "Sensible", "Irritable", "Triste", "Ansiosa"};
    static final String[] LH = {"Negativa", "Positiva"};
    static final String[] SEX = {"Con protección", "Sin protección"};
    static final int FERTILE = 0xFF2E9E8A;

    // Colores del tema activo
    private int BG, CARD, INK, MUTED, LINE, ACCENT, ACCENT_SOFT, ON_ACCENT;
    private Themes.Theme theme;

    private Store store;
    private ScrollView scroll;
    private LinearLayout root;
    private LocalDate sel;

    // Mascota y animación
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private MascotView mascot;
    private FrameLayout mascotBox;
    private TextView bubble;
    private String mood = "feliz";
    private boolean celebrate, popIn;
    private String lastChip;
    private Updater.Release update;
    private int downloading = -1;
    private boolean showingCrash;
    private boolean authSignup = true;
    private String authEmail = "";
    private final Runnable hideBubble = () -> {
        if (bubble != null) fade(bubble, false);
    };
    private final Runnable blinker = new Runnable() {
        @Override
        public void run() {
            if (mascot != null) {
                mascot.setBlink(true);
                MascotView m = mascot;
                handler.postDelayed(() -> m.setBlink(false), 130);
            }
            handler.postDelayed(this, 2500 + rnd.nextInt(3000));
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String crash = CicloApp.takeCrash(this);
        if (crash != null) {
            showCrash(crash);
            return;
        }
        store = new Store(this);
        sel = LocalDate.now();
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        scroll = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(40));
        root.setClipChildren(false);
        scroll.setClipChildren(false);
        scroll.addView(root);
        setContentView(scroll);
        UpdateJob.schedule(this);
        if (android.os.Build.VERSION.SDK_INT >= 33 && Updater.configured()
                && !getSharedPreferences("ciclo", MODE_PRIVATE).getBoolean("asked_notif", false)) {
            getSharedPreferences("ciclo", MODE_PRIVATE).edit().putBoolean("asked_notif", true).apply();
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (showingCrash) return;
        if (sel.isAfter(LocalDate.now())) sel = LocalDate.now();
        render();
        handler.removeCallbacks(blinker);
        if (motion()) handler.postDelayed(blinker, 2000);
        if (Account.signedIn(this)) {
            new Thread(() -> {
                if (Account.sync(getApplicationContext())) runOnUiThread(() -> {
                    CycleWidget.refreshAll(this);
                    render();
                });
            }, "ciclo-sync").start();
        }
        if (downloading < 0) {
            Updater.checkAsync(r -> runOnUiThread(() -> {
                boolean changedState = (r == null) != (update == null);
                update = r;
                if (changedState && !isFinishing()) render();
            }));
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacksAndMessages(null);
    }

    /** Pantalla simple (sin temas ni mascota) que muestra el error de la última vez para poder enviarlo. */
    private void showCrash(String crash) {
        showingCrash = true;
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad * 2, pad, pad);
        TextView title = new TextView(this);
        title.setText("Ciclo se cerró la última vez");
        title.setTextSize(22);
        title.setTextColor(0xFF2A1F2B);
        box.addView(title);
        TextView msg = new TextView(this);
        msg.setText("Toca «Copiar error» y envíaselo a quien te pasó la app. No incluye tus datos.");
        msg.setTextSize(15);
        msg.setTextColor(0xFF5A4A55);
        msg.setPadding(0, pad / 2, 0, pad / 2);
        box.addView(msg);
        android.widget.Button copy = new android.widget.Button(this);
        copy.setText("Copiar error");
        copy.setOnClickListener(v -> {
            android.content.ClipboardManager cm = getSystemService(android.content.ClipboardManager.class);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Error de Ciclo", crash));
            Toast.makeText(this, "Copiado", Toast.LENGTH_SHORT).show();
        });
        box.addView(copy);
        android.widget.Button share = new android.widget.Button(this);
        share.setText("Compartir error");
        share.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, crash);
            startActivity(Intent.createChooser(i, "Enviar error"));
        });
        box.addView(share);
        android.widget.Button again = new android.widget.Button(this);
        again.setText("Volver a intentar");
        again.setOnClickListener(v -> recreate());
        box.addView(again);
        TextView trace = new TextView(this);
        trace.setText(crash);
        trace.setTextSize(11);
        trace.setTextIsSelectable(true);
        trace.setTypeface(Typeface.MONOSPACE);
        trace.setTextColor(0xFF333333);
        trace.setPadding(0, pad, 0, 0);
        box.addView(trace);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFFFFFFFF);
        sv.addView(box);
        setContentView(sv);
    }

    /** Respeta "quitar animaciones" del sistema. */
    private boolean motion() {
        return ValueAnimator.areAnimatorsEnabled();
    }

    private void applyTheme() {
        theme = Themes.get(store.theme());
        BG = theme.bg;
        CARD = theme.card;
        INK = theme.ink;
        MUTED = theme.muted;
        LINE = theme.line;
        ACCENT = theme.accent;
        ACCENT_SOFT = theme.accentSoft;
        ON_ACCENT = theme.onAccent;
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        scroll.setBackgroundColor(BG);
    }

    private void changed() {
        CycleWidget.refreshAll(this);
        Account.syncLater(this);
        render();
    }

    // ------------------------------------------------------------------ pantalla

    private void render() {
        applyTheme();
        root.removeAllViews();
        mascot = null;
        mascotBox = null;
        bubble = null;
        if (Account.configured() && !Account.signedIn(this) && !Account.guest(this)) {
            renderAuth();
            return;
        }
        LocalDate today = LocalDate.now();
        Cycles cy = new Cycles(store.periods(), today);
        mood = cy.mood();

        if (update != null) updateCard();

        // Estado + mascota
        String name = store.name();
        TextView brand = text(name.isEmpty() ? theme.label : name.toUpperCase(), 12, ACCENT, true);
        brand.setLetterSpacing(0.12f);
        root.addView(brand);
        LinearLayout status = card();
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setClipChildren(false);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        texts.addView(text(cy.title(), 28, INK, true));
        TextView sub = text(cy.subtitle(), 15, MUTED, false);
        sub.setPadding(0, dp(4), 0, 0);
        texts.addView(sub);
        head.addView(texts);
        if (theme.mascot != null) {
            mascotBox = new FrameLayout(this);
            mascotBox.setClipChildren(false);
            mascotBox.setClipToPadding(false);
            mascotBox.setLayoutParams(new LinearLayout.LayoutParams(dp(88), dp(92)));
            mascot = new MascotView(this, theme.mascot);
            mascot.setMood(mood);
            mascot.setContentDescription("Mascota " + theme.name + ". Tócala para que te diga algo.");
            mascot.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
            mascot.setOnClickListener(v -> {
                jump();
                say(pick(theme.phrases(mood)));
            });
            mascotBox.addView(mascot);
            head.addView(mascotBox);
        }
        status.setClipChildren(false);
        status.addView(head);
        if (theme.mascot != null) {
            bubble = text("", 14, INK, false);
            bubble.setPadding(dp(14), dp(10), dp(14), dp(10));
            bubble.setBackground(round(ACCENT_SOFT, dp(16), 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.topMargin = dp(10);
            bubble.setLayoutParams(lp);
            bubble.setVisibility(View.GONE);
            status.addView(bubble);
        }
        status.addView(bar(cy.progress()));

        // Acciones
        boolean doneToday = !cy.ongoing && cy.last != null && today.equals(cy.last.end);
        if (!doneToday) {
            status.addView(button(cy.ongoing ? "Terminó hoy" : "Me vino hoy", true, v -> {
                boolean ok = cy.ongoing ? store.endPeriod(today) : store.startPeriod(today);
                if (!ok) toast("Hoy ya está dentro de un periodo registrado");
                else celebrate = true;
                changed();
            }));
        }
        status.addView(button(cy.ongoing ? "Terminó otro día…" : "Me vino otro día…", false, v -> {
            if (cy.ongoing) {
                pickDate("¿Cuándo terminó?", today, cy.last.start, today, d -> {
                    if (store.endPeriod(d)) celebrate = true;
                    changed();
                });
            } else {
                LocalDate min = cy.last == null ? today.minusYears(1) : cy.last.end.plusDays(1);
                if (min.isAfter(today)) {
                    toast("El último periodo terminó hoy");
                    return;
                }
                pickDate("¿Cuándo empezó?", today, min, today, d -> {
                    if (!store.startPeriod(d)) toast("Esa fecha se solapa con otro periodo");
                    else celebrate = true;
                    changed();
                });
            }
        }));
        if (store.canUndoToday()) {
            status.addView(button("Deshacer lo de hoy", false, v -> {
                store.undoToday();
                changed();
            }));
        }

        fertilityCard(cy, today);

        // Registro del día
        section("Registro del día");
        LinearLayout log = card();
        log.addView(dateNav(today));
        JSONObject entry = store.log(sel);

        log.addView(label("Flujo"));
        chips(log, "f", FLOWS, 2, f -> f.equals(entry.optString("f")), f -> {
            if (f.equals(entry.optString("f"))) entry.remove("f");
            else put(entry, "f", f);
            saveEntry(entry);
        });

        log.addView(label("Síntomas"));
        JSONArray sy = entry.optJSONArray("sy");
        chips(log, "sy", SYMPTOMS, 2, s -> contains(sy, s), s -> {
            JSONArray next = new JSONArray();
            boolean had = false;
            if (sy != null) {
                for (int i = 0; i < sy.length(); i++) {
                    String x = sy.optString(i);
                    if (x.equals(s)) had = true;
                    else next.put(x);
                }
            }
            if (!had) next.put(s);
            if (next.length() == 0) entry.remove("sy");
            else put(entry, "sy", next);
            saveEntry(entry);
        });

        log.addView(label("Ánimo"));
        chips(log, "m", MOODS, 3, m -> m.equals(entry.optString("m")), m -> {
            if (m.equals(entry.optString("m"))) entry.remove("m");
            else put(entry, "m", m);
            saveEntry(entry);
        });

        log.addView(label("Prueba de ovulación"));
        chips(log, "lh", LH, 2, x -> x.equals(entry.optString("lh")), x -> {
            if (x.equals(entry.optString("lh"))) entry.remove("lh");
            else put(entry, "lh", x);
            saveEntry(entry);
        });
        TextView lhHint = text("Se venden en farmacias. Un positivo indica que ovularás en unas 24–36 horas "
                + "y hace que las estimaciones sean mucho más precisas.", 13, MUTED, false);
        lhHint.setPadding(dp(4), dp(4), dp(4), 0);
        log.addView(lhHint);

        log.addView(label("Relación sexual"));
        chips(log, "sx", SEX, 2, x -> x.equals(entry.optString("sx")), x -> {
            if (x.equals(entry.optString("sx"))) entry.remove("sx");
            else put(entry, "sx", x);
            saveEntry(entry);
        });
        lastChip = null;

        // Números
        section("Tus números");
        LinearLayout stats = card();
        if (cy.lengths.isEmpty()) {
            stats.addView(text("Necesito al menos dos inicios de periodo para calcular tu ciclo. "
                    + "Si recuerdas fechas anteriores, añádelas abajo y el rango será útil desde ya.", 15, MUTED, false));
        } else {
            stats.addView(statRow("Ciclo promedio", Math.round(cy.avg) + " días"));
            stats.addView(statRow("Rango", cy.min == cy.max ? cy.min + " días" : cy.min + "–" + cy.max + " días"));
            stats.addView(statRow("Ciclos usados", cy.recent.size() + (cy.recent.size() == 1 ? " (poco fiable aún)" : "")));
        }
        if (!cy.durations.isEmpty()) {
            stats.addView(statRow("Duración del periodo", "~" + Math.round(cy.avgDuration()) + " días"));
        }
        if (cy.irregularFlag() || cy.longPeriodFlag()) {
            LinearLayout note = new LinearLayout(this);
            note.setOrientation(LinearLayout.VERTICAL);
            note.setPadding(dp(14), dp(12), dp(14), dp(12));
            note.setBackground(round(ACCENT_SOFT, dp(14), 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(12);
            note.setLayoutParams(lp);
            String msg = cy.irregularFlag()
                    ? "Tus ciclos salen del rango típico (21–35 días) o varían mucho entre sí."
                    : "Algún periodo ha durado más de 8 días.";
            note.addView(text(msg + " Vale la pena comentarlo con tu ginecóloga: el resumen exportado le sirve.",
                    14, INK, false));
            stats.addView(note);
        }

        // Historial
        section("Historial");
        LinearLayout hist = card();
        if (cy.periods.isEmpty()) hist.addView(text("Todavía no hay periodos.", 15, MUTED, false));
        for (int i = cy.periods.size() - 1; i >= 0; i--) {
            Store.Period p = cy.periods.get(i);
            String range = Cycles.fmt(p.start) + " → " + (p.end == null ? "en curso" : Cycles.fmt(p.end));
            StringBuilder det = new StringBuilder(String.valueOf(p.start.getYear()));
            if (p.end != null) det.append(" · ").append(p.end.toEpochDay() - p.start.toEpochDay() + 1).append(" días");
            if (i < cy.lengths.size()) det.append(" · ciclo de ").append(cy.lengths.get(i)).append(" días");
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(10), 0, dp(10));
            row.addView(text(range, 16, INK, true));
            row.addView(text(det.toString(), 13, MUTED, false));
            LocalDate start = p.start;
            row.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setMessage("¿Borrar el periodo que empezó el " + Cycles.fmtY(start) + "?")
                        .setPositiveButton("Borrar", (d, w) -> {
                            store.delete(start);
                            changed();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show();
                return true;
            });
            hist.addView(row);
        }
        if (!cy.periods.isEmpty()) hist.addView(text("Mantén pulsado un periodo para borrarlo.", 12, MUTED, false));
        hist.addView(button("Añadir un periodo pasado", false, v ->
                pickDate("¿Cuándo empezó?", today.minusDays(28), today.minusYears(2), today.minusDays(1), s ->
                        pickDate("¿Cuándo terminó?", s.plusDays(4).isAfter(today) ? today : s.plusDays(4), s, today, e -> {
                            if (!store.addPast(s, e)) toast("Se solapa con otro periodo registrado");
                            changed();
                        }))));

        // Cuenta
        if (Account.configured()) {
            section("Tu cuenta");
            LinearLayout acc = card();
            if (Account.signedIn(this)) {
                acc.addView(text(Account.email(this), 16, INK, true));
                TextView info = text("Tus datos se guardan en este teléfono y en tu cuenta privada. "
                        + "Si cambias de móvil, inicia sesión y los recuperas.", 14, MUTED, false);
                info.setPadding(0, dp(4), 0, 0);
                acc.addView(info);
                acc.addView(button("Cerrar sesión", false, v -> new AlertDialog.Builder(this)
                        .setMessage("Se borrarán los datos de este teléfono, pero seguirán en tu cuenta. "
                                + "Podrás recuperarlos al volver a iniciar sesión.")
                        .setPositiveButton("Cerrar sesión", (d, w) -> {
                            Account.signOut(this);
                            CycleWidget.refreshAll(this);
                            render();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show()));
                TextView del = text("Borrar mi cuenta", 14, 0xFFB3261E, false);
                del.setGravity(Gravity.CENTER);
                del.setPadding(0, dp(14), 0, dp(4));
                del.setOnClickListener(v -> confirmDelete());
                acc.addView(del);
            } else {
                acc.addView(text("Estás usando Ciclo sin cuenta: tus datos solo están en este teléfono "
                        + "y se pierden si lo cambias o desinstalas la app.", 14, MUTED, false));
                acc.addView(button("Crear cuenta o iniciar sesión", false, v -> {
                    Account.setGuest(this, false);
                    authSignup = true;
                    render();
                }));
            }
        }

        // Diseño
        section("Diseño");
        LinearLayout design = card();
        design.addView(themeGrid());
        design.addView(label("Nombre en el widget"));
        design.addView(nameField());

        root.addView(button("Exportar resumen para el médico", true, v -> share(cy)));

        String privacy = Account.signedIn(this)
                ? "Tus datos se guardan en este teléfono y en tu cuenta; solo tú puedes acceder a ellos. "
                : "Tus datos se guardan solo en este teléfono. ";
        TextView foot = text(privacy + "Esta app estima rangos, no fechas exactas, y no sirve como método "
                + "anticonceptivo.\nVersión " + BuildConfig.VERSION_NAME, 12, MUTED, false);
        foot.setPadding(dp(4), dp(18), dp(4), 0);
        root.addView(foot);

        // Animaciones tras dibujar
        if (popIn) {
            popIn = false;
            if (motion()) {
                root.setAlpha(0f);
                root.animate().alpha(1f).setDuration(200).setInterpolator(new DecelerateInterpolator()).start();
                if (mascot != null) {
                    mascot.setScaleX(0.6f);
                    mascot.setScaleY(0.6f);
                    mascot.animate().scaleX(1f).scaleY(1f).setStartDelay(80).setDuration(320)
                            .setInterpolator(new OvershootInterpolator(2.5f)).start();
                }
            }
        }
        if (celebrate) {
            celebrate = false;
            handler.post(() -> {
                jump();
                burst();
                say(pick(theme.phrases(mood)));
            });
        }
    }

    // ------------------------------------------------------------------ cuentas

    private void renderAuth() {
        String key = theme.mascot != null ? theme.mascot : "fresita";
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setGravity(Gravity.CENTER_HORIZONTAL);
        top.setPadding(0, dp(24), 0, dp(8));
        mascotBox = new FrameLayout(this);
        mascotBox.setClipChildren(false);
        mascotBox.setLayoutParams(new LinearLayout.LayoutParams(dp(110), dp(118)));
        mascot = new MascotView(this, key);
        mascot.setMood("feliz");
        mascot.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        mascot.setOnClickListener(v -> jump());
        mascotBox.addView(mascot);
        top.addView(mascotBox);
        TextView t = text("Ciclo", 32, INK, true);
        t.setPadding(0, dp(10), 0, 0);
        top.addView(t);
        TextView st = text(authSignup
                ? "Crea tu cuenta para que tus datos te acompañen aunque cambies de teléfono."
                : "Inicia sesión para recuperar tus datos.", 15, MUTED, false);
        st.setGravity(Gravity.CENTER);
        st.setPadding(dp(12), dp(6), dp(12), 0);
        top.addView(st);
        root.addView(top);

        LinearLayout c = card();
        LinearLayout tabs = new LinearLayout(this);
        for (int i = 0; i < 2; i++) {
            boolean signup = i == 0;
            boolean on = signup == authSignup;
            TextView tab = text(signup ? "Crear cuenta" : "Iniciar sesión", 15, on ? ON_ACCENT : INK, on);
            tab.setGravity(Gravity.CENTER);
            tab.setMinHeight(dp(44));
            tab.setBackground(round(on ? ACCENT : BG, dp(999), on ? 0 : LINE));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(dp(3), 0, dp(3), dp(6));
            tab.setLayoutParams(lp);
            tab.setOnClickListener(v -> {
                authSignup = signup;
                render();
            });
            tabs.addView(tab);
        }
        c.addView(tabs);

        EditText email = field("Correo", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        email.setText(authEmail);
        EditText pass = field(authSignup ? "Contraseña (mínimo 6 caracteres)" : "Contraseña",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        c.addView(email);
        c.addView(pass);
        TextView error = text("", 14, 0xFFB3261E, false);
        error.setPadding(dp(4), dp(8), dp(4), 0);
        error.setVisibility(View.GONE);
        c.addView(error);
        android.text.TextWatcher clear = new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int d, int e) {
            }

            public void onTextChanged(CharSequence a, int b, int d, int e) {
                error.setVisibility(View.GONE);
            }

            public void afterTextChanged(android.text.Editable a) {
            }
        };
        email.addTextChangedListener(clear);
        pass.addTextChangedListener(clear);

        TextView go = button(authSignup ? "Crear cuenta" : "Entrar", true, null);
        go.setOnClickListener(v -> {
            String em = email.getText().toString().trim();
            String pw = pass.getText().toString();
            authEmail = em;
            String bad = !em.contains("@") ? "Escribe tu correo."
                    : pw.length() < 6 ? "La contraseña debe tener al menos 6 caracteres." : null;
            if (bad != null) {
                error.setText(bad);
                error.setVisibility(View.VISIBLE);
                return;
            }
            go.setEnabled(false);
            go.setText("Un momento…");
            boolean signup = authSignup;
            new Thread(() -> {
                String err = signup ? Account.signUp(getApplicationContext(), em, pw)
                        : Account.signIn(getApplicationContext(), em, pw);
                runOnUiThread(() -> {
                    if (err == null) {
                        CycleWidget.refreshAll(this);
                        popIn = true;
                        celebrate = true;
                        render();
                    } else {
                        go.setEnabled(true);
                        go.setText(signup ? "Crear cuenta" : "Entrar");
                        error.setText(err);
                        error.setVisibility(View.VISIBLE);
                    }
                });
            }, "ciclo-auth").start();
        });
        c.addView(go);

        if (!authSignup) {
            TextView forgot = text("¿Olvidaste tu contraseña?", 14, ACCENT, true);
            forgot.setGravity(Gravity.CENTER);
            forgot.setPadding(0, dp(14), 0, dp(2));
            forgot.setOnClickListener(v -> {
                String em = email.getText().toString().trim();
                if (!em.contains("@")) {
                    error.setText("Escribe tu correo arriba y vuelve a tocar aquí.");
                    error.setVisibility(View.VISIBLE);
                    return;
                }
                new Thread(() -> {
                    String err = Account.resetPassword(em);
                    runOnUiThread(() -> toast(err == null
                            ? "Te enviamos un correo para crear una contraseña nueva." : err));
                }).start();
            });
            c.addView(forgot);
        }

        TextView guest = text("Usar sin cuenta", 15, MUTED, false);
        guest.setGravity(Gravity.CENTER);
        guest.setPadding(0, dp(18), 0, dp(4));
        guest.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage("Sin cuenta, tus datos se guardan solo en este teléfono y se pierden si lo cambias "
                        + "o desinstalas la app. Puedes crear una cuenta más adelante desde «Tu cuenta».")
                .setPositiveButton("Continuar sin cuenta", (d, w) -> {
                    Account.setGuest(this, true);
                    render();
                })
                .setNegativeButton("Volver", null)
                .show());
        root.addView(guest);

        TextView foot = text("Tus datos de ciclo son privados: solo tú puedes verlos con tu cuenta. "
                + "No sirve como método anticonceptivo.", 12, MUTED, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(dp(12), dp(16), dp(12), 0);
        root.addView(foot);

        if (popIn) {
            popIn = false;
            if (motion()) {
                root.setAlpha(0f);
                root.animate().alpha(1f).setDuration(200).start();
            }
        }
    }

    private EditText field(String hint, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(type);
        e.setTextColor(INK);
        e.setHintTextColor(MUTED);
        e.setTextSize(16);
        e.setPadding(dp(16), dp(14), dp(16), dp(14));
        e.setBackground(round(BG, dp(14), LINE));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        e.setLayoutParams(lp);
        return e;
    }

    private void confirmDelete() {
        EditText pw = field("Tu contraseña", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(dp(20), dp(8), dp(20), 0);
        wrap.addView(pw);
        new AlertDialog.Builder(this)
                .setTitle("Borrar tu cuenta")
                .setMessage("Se borrarán para siempre tu cuenta y todos tus datos, en la nube y en este teléfono. "
                        + "No se puede deshacer. Escribe tu contraseña para confirmar.")
                .setView(wrap)
                .setPositiveButton("Borrar para siempre", (d, w) -> {
                    String p = pw.getText().toString();
                    new Thread(() -> {
                        String err = Account.deleteAccount(getApplicationContext(), p);
                        runOnUiThread(() -> {
                            toast(err == null ? "Tu cuenta se borró." : err);
                            CycleWidget.refreshAll(this);
                            render();
                        });
                    }).start();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ------------------------------------------------------------------ actualización

    private void updateCard() {
        LinearLayout c = card();
        c.setBackground(round(ACCENT_SOFT, dp(22), 0));
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) c.getLayoutParams();
        lp.topMargin = 0;
        lp.bottomMargin = dp(14);
        c.setLayoutParams(lp);
        c.addView(text("Hay una versión nueva · " + update.name, 17, INK, true));
        String notes = update.notes.trim();
        if (!notes.isEmpty()) {
            TextView n = text(notes.length() > 160 ? notes.substring(0, 160) + "…" : notes, 14, MUTED, false);
            n.setPadding(0, dp(4), 0, 0);
            c.addView(n);
        }
        if (downloading >= 0) {
            c.addView(text("Descargando… " + downloading + "%", 15, INK, false));
            c.addView(bar(downloading));
            return;
        }
        c.addView(button("Actualizar", true, v -> startUpdate()));
    }

    private void startUpdate() {
        if (!getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(this)
                    .setMessage("Para actualizarse, Android necesita que permitas a Ciclo instalar actualizaciones. "
                            + "Activa el permiso y vuelve a tocar «Actualizar». Solo se pide una vez.")
                    .setPositiveButton("Abrir ajustes", (d, w) -> startActivity(new Intent(
                            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            android.net.Uri.parse("package:" + getPackageName()))))
                    .setNegativeButton("Ahora no", null)
                    .show();
            return;
        }
        Updater.Release r = update;
        downloading = 0;
        render();
        new Thread(() -> Updater.downloadAndInstall(getApplicationContext(), r,
                pct -> runOnUiThread(() -> {
                    if (pct - downloading >= 5 || pct == 100) {
                        downloading = pct;
                        render();
                    }
                }),
                err -> runOnUiThread(() -> {
                    downloading = -1;
                    toast(err);
                    render();
                })), "ciclo-update").start();
    }

    // ------------------------------------------------------------------ mascota

    private void jump() {
        if (mascot == null || !motion()) return;
        MascotView m = mascot;
        m.animate().cancel();
        m.animate().translationY(-dp(16)).setDuration(150).setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> m.animate().translationY(0).setDuration(380)
                        .setInterpolator(new BounceInterpolator()).start())
                .start();
    }

    private void burst() {
        if (mascotBox == null || !motion()) return;
        boolean star = "lunita".equals(theme.mascot);
        FrameLayout box = mascotBox;
        for (int i = 0; i < 6; i++) {
            ParticleView p = new ParticleView(this, star, i % 2 == 0 ? ACCENT : 0xFFFFC94D);
            int size = dp(10 + rnd.nextInt(6));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size, Gravity.CENTER);
            p.setLayoutParams(lp);
            box.addView(p);
            p.setScaleX(0.5f);
            p.setScaleY(0.5f);
            p.animate()
                    .translationX(dp(rnd.nextInt(90) - 45))
                    .translationY(-dp(50 + rnd.nextInt(40)))
                    .scaleX(1f).scaleY(1f).alpha(0f)
                    .setStartDelay(i * 40L)
                    .setDuration(700)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> box.removeView(p))
                    .start();
        }
    }

    private void say(String s) {
        if (bubble == null) return;
        bubble.setText(s);
        handler.removeCallbacks(hideBubble);
        fade(bubble, true);
        handler.postDelayed(hideBubble, 3200);
    }

    private void fade(View v, boolean in) {
        if (!motion()) {
            v.setVisibility(in ? View.VISIBLE : View.GONE);
            return;
        }
        if (in) {
            v.setVisibility(View.VISIBLE);
            v.setAlpha(0f);
            v.setTranslationY(dp(6));
            v.animate().alpha(1f).translationY(0).setDuration(200).setInterpolator(new DecelerateInterpolator()).start();
        } else {
            v.animate().alpha(0f).setDuration(180).withEndAction(() -> v.setVisibility(View.GONE)).start();
        }
    }

    private String pick(String[] a) {
        return a[rnd.nextInt(a.length)];
    }

    // ------------------------------------------------------------------ diseño

    private View themeGrid() {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        int current = store.theme();
        for (int i = 0; i < Themes.ALL.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            for (int j = i; j < i + 2 && j < Themes.ALL.length; j++) {
                Themes.Theme t = Themes.ALL[j];
                boolean on = j == current;
                LinearLayout tile = new LinearLayout(this);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setGravity(Gravity.CENTER);
                tile.setPadding(dp(8), dp(12), dp(8), dp(10));
                GradientDrawable bg = round(t.bg, dp(18), 0);
                bg.setStroke(dp(on ? 2 : 1), on ? t.accent : t.line);
                tile.setBackground(bg);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                tile.setLayoutParams(lp);
                if (t.mascot != null) {
                    MascotView mv = new MascotView(this, t.mascot);
                    mv.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(46)));
                    tile.addView(mv);
                } else {
                    TextView aa = text("Aa", 22, t.accent, true);
                    aa.setGravity(Gravity.CENTER);
                    aa.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(46)));
                    tile.addView(aa);
                }
                TextView n = text(t.name + (on ? " ✓" : ""), 14, t.ink, on);
                n.setPadding(0, dp(6), 0, 0);
                tile.addView(n);
                tile.setContentDescription("Diseño " + t.name + (on ? ", seleccionado" : ""));
                ripple(tile, dp(18));
                int idx = j;
                tile.setOnClickListener(v -> {
                    if (idx == store.theme()) return;
                    store.setTheme(idx);
                    popIn = true;
                    changed();
                });
                row.addView(tile);
            }
            grid.addView(row);
        }
        return grid;
    }

    private View nameField() {
        EditText e = new EditText(this);
        e.setText(store.name());
        e.setHint("Su nombre (opcional)");
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setTextColor(INK);
        e.setHintTextColor(MUTED);
        e.setTextSize(16);
        e.setPadding(dp(16), dp(12), dp(16), dp(12));
        e.setBackground(round(BG, dp(14), LINE));
        Runnable save = () -> {
            String v = e.getText().toString().trim();
            if (v.length() > 16) v = v.substring(0, 16);
            if (!v.equals(store.name())) {
                store.setName(v);
                CycleWidget.refreshAll(this);
                Account.syncLater(this);
                toast("Nombre guardado en el widget");
            }
        };
        e.setOnEditorActionListener((v, id, ev) -> {
            save.run();
            e.clearFocus();
            return false;
        });
        e.setOnFocusChangeListener((v, has) -> {
            if (!has) save.run();
        });
        return e;
    }

    private View dateNav(LocalDate today) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev = text("‹", 26, INK, false);
        prev.setPadding(dp(4), 0, dp(16), 0);
        prev.setContentDescription("Día anterior");
        prev.setOnClickListener(v -> {
            sel = sel.minusDays(1);
            render();
        });
        String when = sel.equals(today) ? "Hoy" : sel.equals(today.minusDays(1)) ? "Ayer" : "";
        TextView mid = text((when.isEmpty() ? "" : when + " · ") + Cycles.fmtY(sel), 16, INK, true);
        mid.setGravity(Gravity.CENTER);
        mid.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        mid.setOnClickListener(v -> pickDate("Elegir día", sel, today.minusYears(2), today, d -> {
            sel = d;
            render();
        }));
        TextView next = text("›", 26, sel.isBefore(today) ? INK : LINE, false);
        next.setPadding(dp(16), 0, dp(4), 0);
        next.setContentDescription("Día siguiente");
        next.setOnClickListener(v -> {
            if (sel.isBefore(today)) {
                sel = sel.plusDays(1);
                render();
            }
        });
        row.addView(prev);
        row.addView(mid);
        row.addView(next);
        return row;
    }

    // ------------------------------------------------------------------ fertilidad (solo informativa)

    private Fertility fertility(Cycles cy, LocalDate today) {
        java.util.List<LocalDate> lh = new java.util.ArrayList<>(), rel = new java.util.ArrayList<>(),
                unp = new java.util.ArrayList<>();
        JSONObject all = store.allLogs();
        for (Iterator<String> it = all.keys(); it.hasNext(); ) {
            String k = it.next();
            JSONObject o = all.optJSONObject(k);
            if (o == null) continue;
            LocalDate d;
            try {
                d = LocalDate.parse(k);
            } catch (Exception e) {
                continue;
            }
            if ("Positiva".equals(o.optString("lh"))) lh.add(d);
            if (o.has("sx")) rel.add(d);
            if ("Sin protección".equals(o.optString("sx"))) unp.add(d);
        }
        return new Fertility(cy, lh, rel, unp, today);
    }

    private void fertilityCard(Cycles cy, LocalDate today) {
        Fertility fx = fertility(cy, today);
        section("Tu ciclo hoy");
        LinearLayout c = card();
        c.addView(text(fx.title(), 20, INK, true));
        TextView ex = text(fx.explain(), 15, MUTED, false);
        ex.setPadding(0, dp(6), 0, 0);
        c.addView(ex);

        if (fx.hasEstimate()) {
            String level = fx.chance(today);
            LinearLayout pill = new LinearLayout(this);
            pill.setGravity(Gravity.CENTER_VERTICAL);
            pill.setPadding(dp(14), dp(10), dp(14), dp(10));
            pill.setBackground(round(ACCENT_SOFT, dp(14), 0));
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
            plp.topMargin = dp(14);
            pill.setLayoutParams(plp);
            TextView pk = text("Probabilidad de embarazo hoy", 14, INK, false);
            pk.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            pill.addView(pk);
            pill.addView(text(level, 16, "Alta".equals(level) ? FERTILE : INK, true));
            c.addView(pill);

            c.addView(statRow("Ventana fértil", range(fx.fertStart, fx.fertEnd)));
            c.addView(statRow(fx.lowConfidence() ? "Ovulación posible" : "Ovulación probable", range(fx.ovStart, fx.ovEnd)));
            if (fx.lh != null) c.addView(statRow("Próxima regla", range(fx.nextStart, fx.nextEnd)));
            c.addView(dayStrip(fx, today));
        }

        String note = null;
        if (fx.suggestTest()) {
            note = "Si tuviste relaciones, una prueba de embarazo de farmacia sale de dudas: es fiable desde el primer "
                    + "día de retraso. Si los retrasos se repiten, coméntalo con tu ginecóloga.";
        } else if (fx.unprotectedInWindow && !Fertility.MENSTRUAL.equals(fx.phase)) {
            note = "Registraste una relación sin protección en tus días fértiles estimados. "
                    + "Si la regla se retrasa, una prueba de embarazo sale de dudas.";
        } else if (fx.lh != null) {
            note = "Calculado con tu prueba de ovulación positiva del " + Cycles.fmt(fx.lh) + ".";
        } else if (fx.hasEstimate() && fx.lowConfidence()) {
            note = "Tus ciclos varían mucho, así que la ventana es amplia. Una prueba de ovulación positiva "
                    + "la afina: regístrala abajo, en el registro del día.";
        }
        if (note != null) {
            TextView n = text(note, 14, INK, false);
            n.setPadding(dp(14), dp(12), dp(14), dp(12));
            n.setBackground(round(BG, dp(14), LINE));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(12);
            n.setLayoutParams(lp);
            c.addView(n);
        }
        TextView foot = text("Estimación orientativa. No sirve como método anticonceptivo.", 12, MUTED, false);
        foot.setPadding(dp(2), dp(12), 0, 0);
        c.addView(foot);
    }

    private static String range(LocalDate a, LocalDate b) {
        if (a.equals(b)) return Cycles.fmt(a);
        if (a.getMonthValue() == b.getMonthValue()) return a.getDayOfMonth() + "–" + Cycles.fmt(b);
        return Cycles.fmt(a) + " – " + Cycles.fmt(b);
    }

    /** Los próximos 14 días: regla, regla prevista, días fértiles y ovulación. */
    private View dayStrip(Fertility fx, LocalDate today) {
        String[] wd = {"L", "M", "X", "J", "V", "S", "D"};
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(12), 0, 0);
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(this);
            for (int i = 0; i < 7; i++) {
                LocalDate d = today.plusDays(r * 7 + i);
                String k = fx.kind(d);
                LinearLayout cell = new LinearLayout(this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                TextView w = text(wd[d.getDayOfWeek().getValue() - 1], 11, MUTED, false);
                w.setGravity(Gravity.CENTER);
                cell.addView(w);
                boolean isToday = d.equals(today);
                int fg = INK;
                GradientDrawable bg = new GradientDrawable();
                bg.setShape(GradientDrawable.OVAL);
                bg.setColor(0x00000000);
                switch (k) {
                    case "regla":
                        bg.setColor(ACCENT);
                        fg = ON_ACCENT;
                        break;
                    case "regla?":
                        bg.setStroke(dp(2), ACCENT, dp(3), dp(2));
                        break;
                    case "ovulacion":
                        bg.setColor(FERTILE);
                        fg = 0xFFFFFFFF;
                        break;
                    case "fertil":
                        bg.setColor(0x332E9E8A);
                        break;
                }
                if (isToday && k.isEmpty()) bg.setStroke(dp(2), INK);
                TextView n = text(String.valueOf(d.getDayOfMonth()), 14, fg, isToday);
                n.setGravity(Gravity.CENTER);
                n.setBackground(bg);
                LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(dp(34), dp(34));
                nl.topMargin = dp(2);
                nl.bottomMargin = dp(6);
                n.setLayoutParams(nl);
                String desc = Cycles.fmt(d) + (k.equals("regla") ? ", regla" : k.equals("regla?") ? ", regla prevista"
                        : k.equals("ovulacion") ? ", ovulación probable" : k.equals("fertil") ? ", día fértil" : "");
                n.setContentDescription(desc);
                cell.addView(n);
                row.addView(cell);
            }
            box.addView(row);
        }
        LinearLayout legend = new LinearLayout(this);
        legend.setGravity(Gravity.CENTER_VERTICAL);
        legend.setPadding(0, dp(4), 0, 0);
        legend.addView(legendDot(ACCENT, false));
        legend.addView(legendText("Regla"));
        legend.addView(legendDot(ACCENT, true));
        legend.addView(legendText("Prevista"));
        legend.addView(legendDot(0x332E9E8A, false));
        legend.addView(legendText("Fértil"));
        legend.addView(legendDot(FERTILE, false));
        legend.addView(legendText("Ovulación"));
        box.addView(legend);
        return box;
    }

    private View legendDot(int color, boolean dashed) {
        View v = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        if (dashed) g.setStroke(dp(2), color, dp(2), dp(1));
        else g.setColor(color);
        v.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(10), dp(10));
        lp.rightMargin = dp(4);
        v.setLayoutParams(lp);
        return v;
    }

    private View legendText(String s) {
        TextView t = text(s, 12, MUTED, false);
        t.setPadding(0, 0, dp(10), 0);
        return t;
    }

    private void saveEntry(JSONObject entry) {
        store.saveLog(sel, entry);
        Account.syncLater(this);
        int y = scroll.getScrollY();
        render();
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    // ------------------------------------------------------------------ exportar

    private void share(Cycles cy) {
        StringBuilder t = new StringBuilder("Resumen de ciclo menstrual · " + Cycles.fmtY(LocalDate.now()) + "\n\n");
        if (!cy.lengths.isEmpty()) {
            t.append("Ciclo promedio: ").append(Math.round(cy.avg)).append(" días (últimos ")
                    .append(cy.recent.size()).append(")\n");
            t.append("Rango: ").append(cy.min).append("–").append(cy.max).append(" días\n");
        }
        if (!cy.durations.isEmpty()) {
            t.append("Duración media del periodo: ").append(Math.round(cy.avgDuration())).append(" días\n");
        }
        t.append("\nPeriodos:\n");
        for (int i = 0; i < cy.periods.size(); i++) {
            Store.Period p = cy.periods.get(i);
            t.append("- ").append(Cycles.fmtY(p.start)).append(" → ")
                    .append(p.end == null ? "en curso" : Cycles.fmtY(p.end));
            if (i < cy.lengths.size()) t.append(" · ciclo de ").append(cy.lengths.get(i)).append(" días");
            t.append("\n");
        }
        JSONObject all = store.allLogs();
        TreeMap<String, JSONObject> sorted = new TreeMap<>();
        for (Iterator<String> it = all.keys(); it.hasNext(); ) {
            String k = it.next();
            JSONObject o = all.optJSONObject(k);
            if (o != null) sorted.put(k, o);
        }
        if (!sorted.isEmpty()) {
            t.append("\nRegistro diario:\n");
            for (String k : sorted.keySet()) {
                JSONObject o = sorted.get(k);
                StringBuilder line = new StringBuilder();
                if (o.has("f")) line.append("flujo ").append(o.optString("f").toLowerCase());
                JSONArray sy = o.optJSONArray("sy");
                if (sy != null && sy.length() > 0) {
                    if (line.length() > 0) line.append("; ");
                    for (int i = 0; i < sy.length(); i++) line.append(i > 0 ? ", " : "").append(sy.optString(i));
                }
                if (o.has("m")) line.append(line.length() > 0 ? "; " : "").append("ánimo ").append(o.optString("m").toLowerCase());
                if (o.has("lh")) line.append(line.length() > 0 ? "; " : "").append("prueba de ovulación ").append(o.optString("lh").toLowerCase());
                if (o.has("sx")) line.append(line.length() > 0 ? "; " : "").append("relación ").append(o.optString("sx").toLowerCase());
                t.append("- ").append(Cycles.fmtY(LocalDate.parse(k))).append(": ").append(line).append("\n");
            }
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "Resumen de ciclo");
        i.putExtra(Intent.EXTRA_TEXT, t.toString());
        startActivity(Intent.createChooser(i, "Compartir resumen"));
    }

    // ------------------------------------------------------------------ piezas de UI

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private GradientDrawable round(int fill, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radius);
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    /** Onda al tocar (feedback inmediato, lo gestiona el sistema). */
    private void ripple(View v, int radius) {
        GradientDrawable mask = round(0xFFFFFFFF, radius, 0);
        v.setForeground(new RippleDrawable(ColorStateList.valueOf((INK & 0x00FFFFFF) | 0x22000000), null, mask));
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        c.setBackground(round(CARD, dp(22), LINE));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        c.setLayoutParams(lp);
        root.addView(c);
        return c;
    }

    private void section(String s) {
        TextView t = text(s, 18, INK, true);
        t.setPadding(dp(4), dp(26), 0, 0);
        root.addView(t);
    }

    private TextView label(String s) {
        TextView t = text(s, 13, MUTED, true);
        t.setPadding(dp(2), dp(14), 0, dp(4));
        return t;
    }

    private View bar(int progress) {
        LinearLayout track = new LinearLayout(this);
        track.setBackground(round(LINE, dp(5), 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(10));
        lp.topMargin = dp(14);
        lp.bottomMargin = dp(6);
        track.setLayoutParams(lp);
        track.setWeightSum(100);
        View fill = new View(this);
        fill.setBackground(round(ACCENT, dp(5), 0));
        fill.setLayoutParams(new LinearLayout.LayoutParams(0, -1, progress));
        track.addView(fill);
        if (motion() && progress > 0) {
            fill.setPivotX(0);
            fill.setScaleX(0f);
            fill.animate().scaleX(1f).setDuration(450).setInterpolator(new DecelerateInterpolator()).start();
        }
        return track;
    }

    private TextView button(String s, boolean primary, View.OnClickListener l) {
        TextView b = text(s, 16, primary ? ON_ACCENT : INK, true);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(50));
        b.setPadding(dp(16), dp(12), dp(16), dp(12));
        b.setBackground(round(primary ? ACCENT : 0x00000000, dp(999), primary ? 0 : LINE));
        ripple(b, dp(999));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private View statRow(String k, String v) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, dp(6), 0, dp(6));
        TextView a = text(k, 15, MUTED, false);
        a.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(a);
        row.addView(text(v, 15, INK, true));
        return row;
    }

    private void chips(LinearLayout parent, String group, String[] items, int cols, Predicate<String> on,
                       Consumer<String> tap) {
        for (int i = 0; i < items.length; i += cols) {
            LinearLayout row = new LinearLayout(this);
            row.setClipChildren(false);
            for (int j = 0; j < cols; j++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                if (i + j >= items.length) {
                    View spacer = new View(this);
                    spacer.setLayoutParams(lp);
                    row.addView(spacer);
                    continue;
                }
                String item = items[i + j];
                boolean active = on.test(item);
                TextView c = text(item, 14, active ? ON_ACCENT : INK, active);
                c.setGravity(Gravity.CENTER);
                c.setMinHeight(dp(44));
                c.setPadding(dp(8), dp(8), dp(8), dp(8));
                c.setBackground(round(active ? ACCENT : BG, dp(999), active ? 0 : LINE));
                ripple(c, dp(999));
                c.setLayoutParams(lp);
                String key = group + ":" + item;
                c.setOnClickListener(v -> {
                    lastChip = key;
                    tap.accept(item);
                });
                if (key.equals(lastChip) && motion()) {
                    c.setScaleX(0.88f);
                    c.setScaleY(0.88f);
                    c.animate().scaleX(1f).scaleY(1f).setDuration(240)
                            .setInterpolator(new OvershootInterpolator(3f)).start();
                }
                row.addView(c);
            }
            parent.addView(row);
        }
    }

    private void pickDate(String title, LocalDate initial, LocalDate min, LocalDate max, Consumer<LocalDate> cb) {
        DatePickerDialog d = new DatePickerDialog(this, (v, y, m, day) -> cb.accept(LocalDate.of(y, m + 1, day)),
                initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        d.getDatePicker().setMinDate(millis(min));
        d.getDatePicker().setMaxDate(millis(max));
        d.setTitle(title);
        d.show();
    }

    private static long millis(LocalDate d) {
        return d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static boolean contains(JSONArray a, String s) {
        if (a == null) return false;
        for (int i = 0; i < a.length(); i++) if (s.equals(a.optString(i))) return true;
        return false;
    }

    private static void put(JSONObject o, String k, Object v) {
        try {
            o.put(k, v);
        } catch (JSONException ignored) {
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
