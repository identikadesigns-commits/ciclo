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
import java.time.LocalTime;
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
    static final String[] SEX = {"Con protección", "Sin protección"};
    static final int FERTILE = RingArt.FERTILE, FERTILE_SOFT = 0x40278474;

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
    private final Runnable framer = new Runnable() {
        @Override
        public void run() {
            if (mascot != null && mascot.routine() != null) {
                mascot.nextFrame();
                handler.postDelayed(this, mascot.routine().frameMillis());
            } else {
                handler.postDelayed(this, 1000);
            }
        }
    };
    /** Cada cierto tiempo la mascota suelta algo con gracia (sin que haya que tocarla). */
    private final Runnable chatter = new Runnable() {
        @Override
        public void run() {
            if (mascot != null && (sheet == null || !sheet.isShowing())) say(quip());
            handler.postDelayed(this, 28000 + rnd.nextInt(22000));
        }
    };
    private String phaseNow = Fertility.SIN_DATOS;
    private View phaseCardView;

    private String quip() {
        return Quips.pick(theme, phaseNow, Routine.now(), rnd.nextLong());
    }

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
        if (motion()) {
            handler.postDelayed(blinker, 2000);
            handler.postDelayed(framer, 800);
        }
        handler.postDelayed(chatter, 1800);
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

        // Pantalla principal (orden de lectura):
        // 1 ¿cuándo me viene? → titular-respuesta bajo el anillo · 2 ¿dónde estoy? → anillo + semana
        // 3 ¿qué hago? → «Me vino hoy» + registrar cómo me siento · 4 ¿qué significa hoy? → tarjetas «Hoy».
        // Color: acento del tema = regla (y la acción de registrarla) · verde azulado = fertilidad
        // · borde punteado = previsto · aro de tinta = hoy.
        Fertility fx = fertility(cy, today);
        Summary sm = new Summary(cy);

        String name = store.name();
        TextView brand = text(name.isEmpty() ? theme.label : "Hola, " + name, 13, ACCENT, true);
        if (name.isEmpty()) brand.setLetterSpacing(0.12f);
        brand.setPadding(dp(4), 0, 0, dp(6));
        root.addView(brand);
        root.addView(weekStrip(cy, fx, today));

        LinearLayout hero = card();
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setClipChildren(false);
        FrameLayout ringBox = new FrameLayout(this);
        ringBox.setClipChildren(false);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(dp(208), dp(208));
        rl.topMargin = dp(6);
        ringBox.setLayoutParams(rl);
        RingView ring = new RingView(this, cy, fx, LINE, ACCENT, INK, CARD);
        ring.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        ring.setContentDescription("Anillo del ciclo. " + sm.sentence + ". " + fx.title());
        ringBox.addView(ring);
        if (theme.mascot != null) {
            mascotBox = new FrameLayout(this);
            mascotBox.setClipChildren(false);
            mascotBox.setClipToPadding(false);
            mascotBox.setLayoutParams(new FrameLayout.LayoutParams(dp(136), dp(136), Gravity.CENTER));
            mascot = new MascotView(this, theme.mascot);
            mascot.setMood(mood);
            Routine rt = Routine.now();
            mascot.setRoutine(rt);
            mascot.setContentDescription("Mascota " + theme.name + ", " + rt.label.toLowerCase()
                    + ". Tócala para que te diga algo.");
            mascot.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
            mascot.setOnClickListener(v -> {
                jump();
                say(quip());
            });
            mascotBox.addView(mascot);
            ringBox.addView(mascotBox);
        } else {
            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            mid.setGravity(Gravity.CENTER);
            mid.setLayoutParams(new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            TextView dn = text(cy.last == null ? "–" : String.valueOf(cy.dayOfCycle), 56, INK, true);
            dn.setGravity(Gravity.CENTER);
            dn.setIncludeFontPadding(false);
            mid.addView(dn);
            if (cy.last != null) {
                TextView dl = text("día del ciclo", 13, MUTED, false);
                dl.setGravity(Gravity.CENTER);
                mid.addView(dl);
            }
            ringBox.addView(mid);
        }
        hero.addView(ringBox);
        phaseNow = fx.phase;
        if (!Fertility.SIN_DATOS.equals(fx.phase)) {
            TextView pill = phasePill(fx, cy);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, -2);
            plp.topMargin = dp(10);
            pill.setLayoutParams(plp);
            pill.setOnClickListener(v -> {
                if (phaseCardView != null) scroll.smoothScrollTo(0, phaseCardView.getTop() - dp(12));
            });
            hero.addView(pill);
        }
        if (theme.mascot != null) {
            bubble = text("", 14, INK, false);
            bubble.setPadding(dp(14), dp(10), dp(14), dp(10));
            bubble.setBackground(round(ACCENT_SOFT, dp(16), 0));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, -2);
            blp.topMargin = dp(8);
            bubble.setLayoutParams(blp);
            bubble.setVisibility(View.GONE);
            hero.addView(bubble);
        }
        TextView headline = text(sm.sentence, 28, INK, true);
        headline.setGravity(Gravity.CENTER);
        headline.setPadding(0, dp(12), 0, 0);
        hero.addView(headline);
        TextView detail = text(sm.detail, 15, MUTED, false);
        detail.setGravity(Gravity.CENTER);
        detail.setPadding(dp(8), dp(4), dp(8), dp(6));
        hero.addView(detail);

        boolean doneToday = !cy.ongoing && cy.last != null && today.equals(cy.last.end);
        if (!doneToday) {
            hero.addView(button(cy.ongoing ? "Terminó hoy" : "Me vino hoy", true, v -> {
                boolean ok = cy.ongoing ? store.endPeriod(today) : store.startPeriod(today);
                if (!ok) toast("Hoy ya está dentro de un periodo registrado");
                else celebrate = true;
                changed();
            }));
        }
        LinearLayout acts = new LinearLayout(this);
        TextView other = button(cy.ongoing ? "Terminó otro día" : "Fue otro día", false, v -> otherDay(cy, today));
        TextView feel = button("Anotar síntomas", false, v -> {
            sel = today;
            openLog();
        });
        for (TextView b : new TextView[]{other, feel}) {
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, -2, 1);
            alp.topMargin = dp(10);
            alp.leftMargin = b == feel ? dp(8) : 0;
            b.setLayoutParams(alp);
            b.setTextSize(15);
            acts.addView(b);
        }
        hero.addView(acts);
        if (store.canUndoToday()) {
            TextView undo = text("Deshacer lo de hoy", 14, MUTED, false);
            undo.setGravity(Gravity.CENTER);
            undo.setMinHeight(dp(44));
            undo.setPadding(0, dp(12), 0, 0);
            undo.setOnClickListener(v -> {
                store.undoToday();
                changed();
            });
            hero.addView(undo);
        }

        section("Hoy");
        root.addView(insights(cy, fx, today));
        phaseCard(fx, cy, today);

        section("Calendario");
        calendarCard(cy, fx, today);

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
        if (sheetBox != null) fillSheet();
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

    // ------------------------------------------------------------------ inicio: semana, «Hoy», calendario

    private Fertility fertility(Cycles cy, LocalDate today) {
        java.util.List<LocalDate> rel = new java.util.ArrayList<>(), unp = new java.util.ArrayList<>();
        JSONObject all = store.allLogs();
        for (Iterator<String> it = all.keys(); it.hasNext(); ) {
            String k = it.next();
            JSONObject o = all.optJSONObject(k);
            if (o == null || !o.has("sx")) continue;
            try {
                LocalDate d = LocalDate.parse(k);
                rel.add(d);
                if ("Sin protección".equals(o.optString("sx"))) unp.add(d);
            } catch (Exception ignored) {
            }
        }
        return new Fertility(cy, rel, unp, today);
    }

    private void otherDay(Cycles cy, LocalDate today) {
        if (cy.ongoing) {
            pickDate("¿Cuándo terminó?", today, cy.last.start, today, d -> {
                if (store.endPeriod(d)) celebrate = true;
                changed();
            });
            return;
        }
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

    /** Qué es un día para el calendario: "regla" (registrada), "regla?" (prevista), "ovulacion", "fertil" o "". */
    private static String calKind(Cycles cy, Fertility fx, LocalDate d, LocalDate today) {
        for (Store.Period p : cy.periods) {
            LocalDate end = p.end != null ? p.end : today;
            if (!d.isBefore(p.start) && !d.isAfter(end)) return "regla";
        }
        String k = fx.kind(d);
        if ("regla".equals(k)) return d.isAfter(today) ? "regla?" : "";
        return k;
    }

    /** Número de día en círculo, con el mismo código en la semana y en el calendario. */
    private TextView dayCircle(LocalDate d, String kind, boolean isToday, int size) {
        int fg = INK;
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(0x00000000);
        switch (kind) {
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
                bg.setColor(FERTILE_SOFT);
                bg.setStroke(Math.max(1, dp(1)), FERTILE);
                break;
        }
        if (isToday && kind.isEmpty()) bg.setStroke(dp(2), INK);
        TextView n = text(String.valueOf(d.getDayOfMonth()), 14, fg, isToday || !kind.isEmpty());
        n.setGravity(Gravity.CENTER);
        n.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(size), dp(size));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        n.setLayoutParams(lp);
        String what = kind.equals("regla") ? ", regla" : kind.equals("regla?") ? ", regla prevista"
                : kind.equals("ovulacion") ? ", ovulación probable" : kind.equals("fertil") ? ", día fértil" : "";
        n.setContentDescription((isToday ? "Hoy, " : "") + Cycles.fmt(d) + what);
        return n;
    }

    private static final String[] WD = {"L", "M", "X", "J", "V", "S", "D"};

    /** La semana actual, de lunes a domingo; tocar un día pasado abre su registro. */
    private View weekStrip(Cycles cy, Fertility fx, LocalDate today) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, dp(2), 0, dp(4));
        LocalDate monday = today.minusDays(today.getDayOfWeek().getValue() - 1);
        for (int i = 0; i < 7; i++) {
            LocalDate d = monday.plusDays(i);
            boolean isToday = d.equals(today);
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView w = text(isToday ? "HOY" : WD[i], 11, isToday ? ACCENT : MUTED, isToday);
            w.setGravity(Gravity.CENTER);
            w.setPadding(0, 0, 0, dp(4));
            cell.addView(w);
            cell.addView(dayCircle(d, calKind(cy, fx, d, today), isToday, 38));
            if (!d.isAfter(today)) {
                cell.setOnClickListener(v -> {
                    sel = d;
                    openLog();
                });
            }
            row.addView(cell);
        }
        return row;
    }

    /** Tarjetas «Hoy», deslizables: día del ciclo · embarazo · próxima regla · ventana fértil. */
    private View insights(Cycles cy, Fertility fx, LocalDate today) {
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, dp(10), dp(20), 0);
        hs.addView(row);
        String level = fx.chance(today);
        row.addView(insight("Día del ciclo", cy.last == null ? "–" : String.valueOf(cy.dayOfCycle),
                fx.phase.equals(Fertility.SIN_DATOS) ? "" : fx.title().toLowerCase(), 0));
        if (Fertility.RETRASO.equals(fx.phase)) {
            // Con retraso, «Baja» se leería como «no estás embarazada»: no se muestra ningún nivel.
            row.addView(insight("Embarazo", "?", "con retraso, una prueba sale de dudas", 0));
        } else {
            row.addView(insight("Embarazo hoy", level == null ? "–" : level, "probabilidad de quedar hoy",
                    "Alta".equals(level) || "Media".equals(level) ? FERTILE_SOFT : 0));
        }
        if (cy.hasRange()) {
            row.addView(insight("Próxima regla", Cycles.fmt(cy.winStart), "hasta el " + Cycles.fmt(cy.winEnd), 0));
        }
        if (fx.hasEstimate()) {
            row.addView(insight("Días fértiles", range(fx.fertStart, fx.fertEnd),
                    (fx.lowConfidence() ? "ovulación posible " : "ovulación ") + range(fx.ovStart, fx.ovEnd), 0));
        }
        return hs;
    }

    private View insight(String k, String v, String sub, int tint) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        c.setBackground(round(tint != 0 ? blend(CARD, tint) : CARD, dp(20), LINE));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(146), -1);
        lp.rightMargin = dp(10);
        c.setLayoutParams(lp);
        c.addView(text(k, 13, MUTED, true));
        TextView big = text(v, 24, INK, true);
        big.setPadding(0, dp(6), 0, dp(2));
        big.setMaxLines(1);
        big.setEllipsize(android.text.TextUtils.TruncateAt.END);
        c.addView(big);
        if (!sub.isEmpty()) c.addView(text(sub, 13, MUTED, false));
        return c;
    }

    /** Mezcla un color semitransparente sobre un fondo opaco (para tarjetas teñidas). */
    private static int blend(int base, int over) {
        float a = ((over >>> 24) & 0xFF) / 255f;
        int r = Math.round(((over >> 16) & 0xFF) * a + ((base >> 16) & 0xFF) * (1 - a));
        int g = Math.round(((over >> 8) & 0xFF) * a + ((base >> 8) & 0xFF) * (1 - a));
        int b = Math.round((over & 0xFF) * a + (base & 0xFF) * (1 - a));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Color de cada etapa: el mismo en la píldora, la línea del ciclo y su lista. */
    private int phaseColor(String ph) {
        switch (ph) {
            case Fertility.MENSTRUAL: return ACCENT;
            case Fertility.FOLICULAR: return 0xFFE9B949;
            case Fertility.FERTIL: return 0xFF6CC3B0;
            case Fertility.OVULACION: return FERTILE;
            case Fertility.LUTEA: return 0xFFA48BD8;
            default: return MUTED;
        }
    }

    /** «● Fase folicular · día 6»: la etapa de hoy, a la vista bajo el anillo. */
    private TextView phasePill(Fertility fx, Cycles cy) {
        int col = phaseColor(fx.phase);
        String txt = fx.title() + (cy.last != null ? " · día " + cy.dayOfCycle : "");
        android.text.SpannableString sp = new android.text.SpannableString("●  " + txt);
        sp.setSpan(new android.text.style.ForegroundColorSpan(col), 0, 1, 0);
        TextView t = text("", 15, INK, true);
        t.setText(sp);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(40));
        t.setPadding(dp(16), dp(8), dp(16), dp(8));
        t.setBackground(round(blend(CARD, (col & 0x00FFFFFF) | 0x33000000), dp(999), 0));
        t.setContentDescription("Etapa de hoy: " + txt + ". Toca para ver todas las etapas.");
        ripple(t, dp(999));
        return t;
    }

    private void phaseCard(Fertility fx, Cycles cy, LocalDate today) {
        LinearLayout c = card();
        phaseCardView = c;
        TextView head = text("Tu ciclo ahora", 13, MUTED, true);
        c.addView(head);
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        GradientDrawable dg = new GradientDrawable();
        dg.setShape(GradientDrawable.OVAL);
        dg.setColor(phaseColor(fx.phase));
        dot.setBackground(dg);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(14), dp(14));
        dlp.rightMargin = dp(8);
        dot.setLayoutParams(dlp);
        titleRow.addView(dot);
        titleRow.addView(text(fx.title(), 22, INK, true));
        titleRow.setPadding(0, dp(4), 0, 0);
        c.addView(titleRow);

        java.util.List<Fertility.Seg> segs = fx.segments();
        if (!segs.isEmpty()) {
            int[] cols = new int[segs.size()];
            for (int i = 0; i < segs.size(); i++) cols[i] = phaseColor(segs.get(i).phase);
            PhaseBar bar = new PhaseBar(this, segs, cols, today, INK);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
            blp.topMargin = dp(8);
            bar.setLayoutParams(blp);
            bar.setContentDescription("Línea del ciclo con las etapas y el día de hoy");
            c.addView(bar);

            Fertility.Seg next = null;
            for (int i = 0; i < segs.size(); i++) {
                Fertility.Seg sg = segs.get(i);
                boolean now = sg.has(today);
                if (next == null && sg.a.isAfter(today)) next = sg;
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(dp(36));
                row.setPadding(dp(10), dp(4), dp(10), dp(4));
                if (now) row.setBackground(round(blend(CARD, (phaseColor(sg.phase) & 0x00FFFFFF) | 0x2A000000), dp(12), 0));
                View d = new View(this);
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(phaseColor(sg.phase));
                d.setBackground(g);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(10), dp(10));
                lp.rightMargin = dp(10);
                d.setLayoutParams(lp);
                row.addView(d);
                TextView n = text(Fertility.name(sg.phase), 15, INK, now);
                n.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                row.addView(n);
                String when = range(sg.a, sg.b);
                if (now) when += "  ·  hoy";
                row.addView(text(when, 14, now ? INK : MUTED, now));
                c.addView(row);
            }
            if (next != null) {
                long in = java.time.temporal.ChronoUnit.DAYS.between(today, next.a);
                TextView nx = text("Lo siguiente: " + Fertility.name(next.phase).toLowerCase()
                        + (in == 1 ? " mañana" : " en " + in + " días"), 15, INK, true);
                nx.setPadding(dp(2), dp(10), 0, 0);
                c.addView(nx);
            } else if (cy.hasRange()) {
                TextView nx = text("Lo siguiente: tu regla, entre el " + Cycles.fmt(cy.winStart) + " y el "
                        + Cycles.fmt(cy.winEnd), 15, INK, true);
                nx.setPadding(dp(2), dp(10), 0, 0);
                c.addView(nx);
            }
        }

        TextView ex = text(fx.explain(), 15, MUTED, false);
        ex.setPadding(0, dp(10), 0, 0);
        c.addView(ex);
        String note = null;
        if (fx.suggestTest()) {
            note = "Si tuviste relaciones, una prueba de embarazo de farmacia sale de dudas: es fiable desde el primer "
                    + "día de retraso. Si los retrasos se repiten, coméntalo con tu ginecóloga.";
        } else if (fx.unprotectedInWindow && !Fertility.MENSTRUAL.equals(fx.phase)) {
            note = "Anotaste una relación sin protección en tus días fértiles estimados. "
                    + "Si la regla se retrasa, una prueba de embarazo sale de dudas.";
        } else if (fx.hasEstimate() && fx.lowConfidence()) {
            note = "Tus ciclos varían bastante, así que los días fértiles son una franja amplia. "
                    + "Cuantos más ciclos registres, más afinada será.";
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
        if (fx.hasEstimate()) {
            TextView foot = text("Estimación orientativa. No sirve como método anticonceptivo.", 12, MUTED, false);
            foot.setPadding(dp(2), dp(12), 0, 0);
            c.addView(foot);
        }
    }

    /** Ánimos del día en orden: [{"h":"14:05","m":"Sensible"}]. Lee también el formato antiguo ("m": uno solo). */
    static JSONArray moods(JSONObject entry) {
        JSONArray ms = entry.optJSONArray("ms");
        JSONArray out = new JSONArray();
        if (ms != null) {
            for (int i = 0; i < ms.length(); i++) if (ms.optJSONObject(i) != null) out.put(ms.optJSONObject(i));
        } else if (entry.has("m")) {
            JSONObject it = new JSONObject();
            put(it, "h", "");
            put(it, "m", entry.optString("m"));
            out.put(it);
        }
        return out;
    }

    /** La lista de ánimos del día, con su hora; cada uno se puede quitar. */
    private View moodLog(JSONObject entry, JSONArray ms) {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(4), dp(6), dp(4), 0);
        for (int i = ms.length() - 1; i >= 0; i--) {
            JSONObject it = ms.optJSONObject(i);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(40));
            String h = it.optString("h");
            TextView time = text(h.isEmpty() ? "—" : h, 14, MUTED, false);
            time.setLayoutParams(new LinearLayout.LayoutParams(dp(56), -2));
            row.addView(time);
            TextView m = text(it.optString("m"), 15, INK, i == ms.length() - 1);
            m.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(m);
            TextView del = text("Quitar", 13, MUTED, false);
            del.setGravity(Gravity.CENTER);
            del.setMinHeight(dp(40));
            del.setPadding(dp(12), 0, dp(4), 0);
            del.setContentDescription("Quitar " + it.optString("m") + (h.isEmpty() ? "" : " de las " + h));
            int idx = i;
            del.setOnClickListener(v -> {
                JSONArray nx = new JSONArray();
                for (int k = 0; k < ms.length(); k++) if (k != idx) nx.put(ms.optJSONObject(k));
                entry.remove("m");
                if (nx.length() == 0) entry.remove("ms");
                else put(entry, "ms", nx);
                lastChip = null;
                saveEntry(entry);
            });
            row.addView(del);
            list.addView(row);
        }
        return list;
    }

    private java.time.YearMonth calMonth;

    private void calendarCard(Cycles cy, Fertility fx, LocalDate today) {
        if (calMonth == null) calMonth = java.time.YearMonth.from(today);
        LinearLayout c = card();
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev = text("‹", 26, INK, false);
        prev.setPadding(dp(8), 0, dp(16), 0);
        prev.setMinHeight(dp(44));
        prev.setGravity(Gravity.CENTER);
        prev.setContentDescription("Mes anterior");
        prev.setOnClickListener(v -> {
            calMonth = calMonth.minusMonths(1);
            keepScroll();
        });
        String[] months = {"enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
                "septiembre", "octubre", "noviembre", "diciembre"};
        TextView title = text(months[calMonth.getMonthValue() - 1] + " " + calMonth.getYear(), 17, INK, true);
        title.setGravity(Gravity.CENTER);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView next = text("›", 26, INK, false);
        next.setPadding(dp(16), 0, dp(8), 0);
        next.setMinHeight(dp(44));
        next.setGravity(Gravity.CENTER);
        next.setContentDescription("Mes siguiente");
        next.setOnClickListener(v -> {
            calMonth = calMonth.plusMonths(1);
            keepScroll();
        });
        head.addView(prev);
        head.addView(title);
        head.addView(next);
        c.addView(head);

        LinearLayout wd = new LinearLayout(this);
        wd.setPadding(0, dp(6), 0, dp(4));
        for (String s : WD) {
            TextView t = text(s, 12, MUTED, false);
            t.setGravity(Gravity.CENTER);
            t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            wd.addView(t);
        }
        c.addView(wd);

        LocalDate first = calMonth.atDay(1);
        int lead = first.getDayOfWeek().getValue() - 1;
        int days = calMonth.lengthOfMonth();
        for (int cell = 0; cell < lead + days; cell += 7) {
            LinearLayout row = new LinearLayout(this);
            for (int i = 0; i < 7; i++) {
                int n = cell + i - lead + 1;
                LinearLayout slot = new LinearLayout(this);
                slot.setGravity(Gravity.CENTER);
                slot.setPadding(0, dp(3), 0, dp(3));
                slot.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                if (n >= 1 && n <= days) {
                    LocalDate d = calMonth.atDay(n);
                    slot.addView(dayCircle(d, calKind(cy, fx, d, today), d.equals(today), 36));
                    if (!d.isAfter(today)) {
                        slot.setOnClickListener(v -> {
                            sel = d;
                            openLog();
                        });
                    }
                }
                row.addView(slot);
            }
            c.addView(row);
        }

        LinearLayout legend = new LinearLayout(this);
        legend.setGravity(Gravity.CENTER_VERTICAL);
        legend.setPadding(dp(4), dp(10), 0, 0);
        legend.addView(legendDot(ACCENT, false));
        legend.addView(legendText("Regla"));
        legend.addView(legendDot(ACCENT, true));
        legend.addView(legendText("Prevista"));
        legend.addView(legendDot(FERTILE_SOFT, false));
        legend.addView(legendText("Fértil"));
        legend.addView(legendDot(FERTILE, false));
        legend.addView(legendText("Ovulación"));
        c.addView(legend);
        TextView hint = text("Toca un día para anotar cómo te sentiste.", 12, MUTED, false);
        hint.setPadding(dp(4), dp(8), 0, 0);
        c.addView(hint);
    }

    private void keepScroll() {
        int y = scroll.getScrollY();
        render();
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private static String range(LocalDate a, LocalDate b) {
        if (a.equals(b)) return Cycles.fmt(a);
        if (a.getMonthValue() == b.getMonthValue()) return a.getDayOfMonth() + "–" + Cycles.fmt(b);
        return Cycles.fmt(a) + " – " + Cycles.fmt(b);
    }

    private View legendDot(int color, boolean dashed) {
        View v = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        if (dashed) g.setStroke(dp(2), color, dp(2), dp(1));
        else g.setColor(color);
        if (color == FERTILE_SOFT) g.setStroke(Math.max(1, dp(1)), FERTILE);
        v.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(12), dp(12));
        lp.rightMargin = dp(5);
        v.setLayoutParams(lp);
        return v;
    }

    private View legendText(String s) {
        TextView t = text(s, 12, MUTED, false);
        t.setPadding(0, 0, dp(12), 0);
        return t;
    }

    // ------------------------------------------------------------------ registro del día (hoja inferior)

    private android.app.Dialog sheet;
    private LinearLayout sheetBox;

    private void openLog() {
        if (sheet != null && sheet.isShowing()) {
            fillSheet();
            return;
        }
        sheet = new android.app.Dialog(this);
        sheet.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        ScrollView sv = new ScrollView(this);
        sheetBox = new LinearLayout(this);
        sheetBox.setOrientation(LinearLayout.VERTICAL);
        sheetBox.setPadding(dp(20), dp(10), dp(20), dp(24));
        sheetBox.setClipChildren(false);
        sv.addView(sheetBox);
        sheet.setContentView(sv);
        android.view.Window w = sheet.getWindow();
        if (w != null) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(CARD);
            float r = dp(28);
            bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
            w.setBackgroundDrawable(bg);
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setWindowAnimations(android.R.style.Animation_InputMethod);
        }
        sheet.setOnDismissListener(d -> {
            sheet = null;
            sheetBox = null;
        });
        fillSheet();
        sheet.show();
    }

    private void fillSheet() {
        if (sheetBox == null) return;
        LinearLayout box = sheetBox;
        box.removeAllViews();
        LocalDate today = LocalDate.now();
        View grip = new View(this);
        grip.setBackground(round(LINE, dp(3), 0));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(dp(40), dp(5));
        glp.gravity = Gravity.CENTER_HORIZONTAL;
        glp.bottomMargin = dp(12);
        grip.setLayoutParams(glp);
        box.addView(grip);

        LinearLayout nav = new LinearLayout(this);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev = text("‹", 26, INK, false);
        prev.setMinHeight(dp(44));
        prev.setGravity(Gravity.CENTER);
        prev.setPadding(dp(4), 0, dp(16), 0);
        prev.setContentDescription("Día anterior");
        prev.setOnClickListener(v -> {
            sel = sel.minusDays(1);
            fillSheet();
        });
        String when = sel.equals(today) ? "Hoy" : sel.equals(today.minusDays(1)) ? "Ayer" : Cycles.fmtY(sel);
        TextView mid = text(when.equals(Cycles.fmtY(sel)) ? when : when + " · " + Cycles.fmt(sel), 20, INK, true);
        mid.setGravity(Gravity.CENTER);
        mid.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView next = text("›", 26, sel.isBefore(today) ? INK : LINE, false);
        next.setMinHeight(dp(44));
        next.setGravity(Gravity.CENTER);
        next.setPadding(dp(16), 0, dp(4), 0);
        next.setContentDescription("Día siguiente");
        next.setOnClickListener(v -> {
            if (sel.isBefore(today)) {
                sel = sel.plusDays(1);
                fillSheet();
            }
        });
        nav.addView(prev);
        nav.addView(mid);
        nav.addView(next);
        box.addView(nav);

        JSONObject entry = store.log(sel);
        box.addView(label("Flujo"));
        chips(box, "f", FLOWS, 2, f -> f.equals(entry.optString("f")), f -> {
            if (f.equals(entry.optString("f"))) entry.remove("f");
            else put(entry, "f", f);
            saveEntry(entry);
        });
        box.addView(label("Síntomas"));
        JSONArray sy = entry.optJSONArray("sy");
        chips(box, "sy", SYMPTOMS, 2, s -> contains(sy, s), s -> {
            JSONArray nx = new JSONArray();
            boolean had = false;
            if (sy != null) {
                for (int i = 0; i < sy.length(); i++) {
                    String x = sy.optString(i);
                    if (x.equals(s)) had = true;
                    else nx.put(x);
                }
            }
            if (!had) nx.put(s);
            if (nx.length() == 0) entry.remove("sy");
            else put(entry, "sy", nx);
            saveEntry(entry);
        });
        boolean isToday = sel.equals(today);
        box.addView(label(isToday ? "Ánimo · ¿cómo te sientes ahora?" : "Ánimo de ese día"));
        JSONArray ms = moods(entry);
        String lastMood = ms.length() == 0 ? "" : ms.optJSONObject(ms.length() - 1).optString("m");
        chips(box, "m", MOODS, 3, m -> m.equals(lastMood), m -> {
            JSONArray nx = moods(entry);
            String hh = isToday ? LocalTime.now().withSecond(0).withNano(0).toString() : "";
            JSONObject before = nx.length() == 0 ? null : nx.optJSONObject(nx.length() - 1);
            if (before != null && m.equals(before.optString("m")) && hh.equals(before.optString("h"))) return;
            JSONObject it = new JSONObject();
            put(it, "h", hh);
            put(it, "m", m);
            nx.put(it);
            entry.remove("m");
            put(entry, "ms", nx);
            saveEntry(entry);
        });
        if (ms.length() > 0) box.addView(moodLog(entry, ms));
        else {
            TextView hint = text("Puedes anotar varias veces al día: cada toque queda con su hora.", 12, MUTED, false);
            hint.setPadding(dp(4), dp(4), 0, 0);
            box.addView(hint);
        }
        box.addView(label("Relación sexual"));
        chips(box, "sx", SEX, 2, x -> x.equals(entry.optString("sx")), x -> {
            if (x.equals(entry.optString("sx"))) entry.remove("sx");
            else put(entry, "sx", x);
            saveEntry(entry);
        });
        lastChip = null;
        box.addView(button("Listo", true, v -> {
            if (sheet != null) sheet.dismiss();
        }));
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
                JSONArray ms = moods(o);
                if (ms.length() > 0) {
                    line.append(line.length() > 0 ? "; " : "").append("ánimo ");
                    for (int i = 0; i < ms.length(); i++) {
                        JSONObject it = ms.optJSONObject(i);
                        if (i > 0) line.append(", ");
                        if (!it.optString("h").isEmpty()) line.append(it.optString("h")).append(" ");
                        line.append(it.optString("m").toLowerCase());
                    }
                }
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
