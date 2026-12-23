package com.dailyapps.starhop;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Handler;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements SensorEventListener, SkyView.Listener {
    private static final int BG = 0xFF0B0F1A, PANEL = 0xFF141B2D, TEXT = 0xFFE8ECF5, SUB = 0xFF93A0B8,
            ACC = 0xFF7FB2FF, GOOD = 0xFF7BD88F, WARN = 0xFFFFB86B;
    private static final int[] SPEEDS = {0, 60, 600, 3600, 14400};
    private static final String[] SPEED_LABELS = {"\u25B6 Play", "\u25A0 1m/s", "\u25A0 10m/s", "\u25A0 1h/s", "\u25A0 4h/s"};

    private SharedPreferences sp;
    private float density;
    private double lat = 51.51, lon = -0.13, decl = 0;
    private String place = "London";
    private long timeMs;
    private boolean follow = true;
    private int speedIdx = 0;
    private boolean liveOn = false;
    private int sensorAcc = 3;
    private int tab = 0;
    private int tick = 0;

    private SkyView sky;
    private FrameLayout content;
    private TextView[] tabViews = new TextView[4];
    private TextView infoTv;
    private TextView speedChip, liveChip, linesChip, namesChip, gridChip, deepChip;
    private SensorManager sm;
    private Sensor rotSensor;
    private final float[] rm = new float[9];
    private final Handler handler = new Handler();
    private String rsKey = "";
    private String rsText = "";
    private final SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat dayFmt = new SimpleDateFormat("EEE d MMM", Locale.getDefault());
    private final SimpleDateFormat dayTimeFmt = new SimpleDateFormat("EEE d MMM HH:mm", Locale.getDefault());

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            long now = System.currentTimeMillis();
            if (SPEEDS[speedIdx] > 0) {
                timeMs += SPEEDS[speedIdx] * 100L;
            } else if (follow) {
                timeMs = now;
            }
            sky.setTime(timeMs);
            tick++;
            if (tab == 0 && tick % 3 == 0) updateInfo();
            handler.postDelayed(this, 100);
        }
    };

    // ------------------------------------------------------------ lifecycle

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        density = getResources().getDisplayMetrics().density;
        sp = getSharedPreferences("starhop", MODE_PRIVATE);
        try {
            lat = Double.parseDouble(sp.getString("lat", "51.51"));
            lon = Double.parseDouble(sp.getString("lon", "-0.13"));
        } catch (NumberFormatException ignored) {
        }
        place = sp.getString("place", "London");
        Theme.red = sp.getBoolean("red", false);
        timeMs = System.currentTimeMillis();
        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        sky = new SkyView(this);
        sky.listener = this;
        sky.lines = sp.getBoolean("lines", true);
        sky.names = sp.getBoolean("names", true);
        sky.grid = sp.getBoolean("grid", false);
        sky.deep = sp.getBoolean("deep", true);
        sky.magLimit = sp.getFloat("mag", 3.6f);
        applyLocation();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        buildUi();
        showTab(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(ticker);
        if (liveOn && rotSensor != null) sm.registerListener(this, rotSensor, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
        sm.unregisterListener(this);
    }

    private void applyLocation() {
        try {
            decl = new GeomagneticField((float) lat, (float) lon, 0f, System.currentTimeMillis()).getDeclination();
        } catch (RuntimeException e) {
            decl = 0;
        }
        sky.setLocation(lat, lon, decl);
        sky.placeLabel = place;
    }

    // ------------------------------------------------------------ sensors

    @Override
    public void onSensorChanged(SensorEvent e) {
        if (e.sensor.getType() != Sensor.TYPE_ROTATION_VECTOR) return;
        float[] v = e.values;
        if (v.length > 4) {
            float[] t = new float[4];
            System.arraycopy(v, 0, t, 0, 4);
            v = t;
        }
        SensorManager.getRotationMatrixFromVector(rm, v);
        sky.setLiveMatrix(rm);
    }

    @Override
    public void onAccuracyChanged(Sensor s, int acc) {
        sensorAcc = acc;
    }

    private void setLive(boolean on) {
        if (on) {
            if (rotSensor == null) {
                Toast.makeText(this, "This phone has no rotation sensor, so Live aim is unavailable.", Toast.LENGTH_LONG).show();
                return;
            }
            sm.registerListener(this, rotSensor, SensorManager.SENSOR_DELAY_GAME);
        } else {
            sm.unregisterListener(this);
        }
        liveOn = on;
        sky.setLive(on);
        if (liveChip != null) style(liveChip, on);
        updateInfo();
    }

    // ------------------------------------------------------------ helpers

    private int dp(int v) { return Math.round(v * density); }
    private int t(int c) { return Theme.tone(c); }

    private TextView tv(String s, int sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(sp);
        v.setTextColor(t(color));
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private void style(TextView v, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(18));
        g.setColor(t(on ? 0xFF2F5FA8 : 0xFF1B2438));
        v.setBackground(g);
        v.setTextColor(t(on ? 0xFFFFFFFF : 0xFFB8C4DC));
    }

    private TextView chip(String label, boolean on, View.OnClickListener l) {
        TextView v = new TextView(this);
        v.setText(label);
        v.setTextSize(13);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(44));
        v.setPadding(dp(6), dp(6), dp(6), dp(6));
        v.setOnClickListener(l);
        style(v, on);
        return v;
    }

    private LinearLayout row(TextView... chips) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(dp(4), dp(2), dp(4), dp(2));
        for (TextView c : chips) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(3), dp(2), dp(3), dp(2));
            r.addView(c, lp);
        }
        return r;
    }

    private LinearLayout card(String title, String body, int titleColor) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(12));
        g.setColor(t(PANEL));
        c.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(10), dp(5), dp(10), dp(5));
        c.setLayoutParams(lp);
        if (title != null) c.addView(tv(title, 16, titleColor, true));
        if (body != null) {
            TextView b = tv(body, 14, TEXT, false);
            b.setPadding(0, dp(4), 0, 0);
            b.setLineSpacing(0, 1.12f);
            c.addView(b);
        }
        return c;
    }

    private String hmStr(long ms) { return ms < 0 ? "--:--" : hm.format(new Date(ms)); }

    private String durStr(long a, long b) {
        long m = (b - a) / 60000L;
        return (m / 60) + " h " + (m % 60) + " m";
    }

    private long dayStart(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private long windowStart(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        if (c.get(Calendar.HOUR_OF_DAY) < 12) c.add(Calendar.DAY_OF_YEAR, -1);
        c.set(Calendar.HOUR_OF_DAY, 12);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    // ------------------------------------------------------------ UI skeleton

    private void buildUi() {
        getWindow().setStatusBarColor(t(BG));
        getWindow().setNavigationBarColor(t(BG));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(t(BG));
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(t(0xFF0F1626));
        String[] names = {"Sky", "Tonight", "Events", "Setup"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView v = tv(names[i], 14, SUB, true);
            v.setGravity(Gravity.CENTER);
            v.setMinHeight(dp(52));
            v.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View x) { showTab(idx); }
            });
            tabViews[i] = v;
            bar.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);
    }

    private void showTab(int i) {
        tab = i;
        content.removeAllViews();
        View v;
        switch (i) {
            case 1: v = buildTonightTab(); break;
            case 2: v = buildEventsTab(); break;
            case 3: v = buildSetupTab(); break;
            default: v = buildSkyTab(); break;
        }
        content.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        for (int k = 0; k < 4; k++) tabViews[k].setTextColor(t(k == i ? ACC : SUB));
        if (i == 0) updateInfo();
    }

    // ------------------------------------------------------------ sky tab

    private View buildSkyTab() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        if (sky.getParent() != null) ((ViewGroup) sky.getParent()).removeView(sky);
        v.addView(sky, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        infoTv = tv("", 13, TEXT, false);
        infoTv.setPadding(dp(12), dp(8), dp(12), dp(8));
        infoTv.setBackgroundColor(t(PANEL));
        infoTv.setMinLines(4);
        infoTv.setMaxLines(5);
        v.addView(infoTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        speedChip = chip(SPEED_LABELS[speedIdx], speedIdx > 0, new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                speedIdx = (speedIdx + 1) % SPEEDS.length;
                if (speedIdx > 0) follow = false;
                speedChip.setText(SPEED_LABELS[speedIdx]);
                style(speedChip, speedIdx > 0);
            }
        });
        v.addView(row(
                chip("\u22121 d", false, shift(-86400000L)),
                chip("\u22121 h", false, shift(-3600000L)),
                chip("Now", false, new View.OnClickListener() {
                    @Override
                    public void onClick(View x) {
                        follow = true;
                        speedIdx = 0;
                        timeMs = System.currentTimeMillis();
                        speedChip.setText(SPEED_LABELS[0]);
                        style(speedChip, false);
                        sky.setTime(timeMs);
                        updateInfo();
                    }
                }),
                chip("+1 h", false, shift(3600000L)),
                chip("+1 d", false, shift(86400000L)),
                speedChip));

        liveChip = chip("Live aim", liveOn, new View.OnClickListener() {
            @Override
            public void onClick(View x) { setLive(!liveOn); }
        });
        linesChip = chip("Lines", sky.lines, new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                sky.lines = !sky.lines;
                sp.edit().putBoolean("lines", sky.lines).apply();
                style(linesChip, sky.lines);
                sky.invalidate();
            }
        });
        namesChip = chip("Names", sky.names, new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                sky.names = !sky.names;
                sp.edit().putBoolean("names", sky.names).apply();
                style(namesChip, sky.names);
                sky.invalidate();
            }
        });
        gridChip = chip("Grid", sky.grid, new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                sky.grid = !sky.grid;
                sp.edit().putBoolean("grid", sky.grid).apply();
                style(gridChip, sky.grid);
                sky.invalidate();
            }
        });
        deepChip = chip("Deep sky", sky.deep, new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                sky.deep = !sky.deep;
                sp.edit().putBoolean("deep", sky.deep).apply();
                style(deepChip, sky.deep);
                sky.invalidate();
            }
        });
        TextView allChip = chip("All-sky", false, new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                setLive(false);
                sky.allSky();
                updateInfo();
            }
        });
        v.addView(row(liveChip, allChip, linesChip, namesChip, gridChip, deepChip));
        return v;
    }

    private View.OnClickListener shift(final long delta) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                follow = false;
                speedIdx = 0;
                if (speedChip != null) {
                    speedChip.setText(SPEED_LABELS[0]);
                    style(speedChip, false);
                }
                timeMs += delta;
                sky.setTime(timeMs);
                updateInfo();
            }
        };
    }

    @Override
    public void onSelect(Astro.Obj o) {
        updateInfo();
    }

    private String typeLabel(Astro.Obj o) {
        return o.type;
    }

    private String fmtMag(double m) {
        return String.format(Locale.US, "%.1f", m);
    }

    private void updateInfo() {
        if (infoTv == null || tab != 0) return;
        StringBuilder sb = new StringBuilder();
        Astro.Obj o = sky.selected;
        if (o != null) {
            double[] p = Astro.posOf(o, timeMs, lat, lon);
            sb.append(o.name).append("  \u00B7  ").append(typeLabel(o));
            if (o.kind != Astro.KIND_BODY || o.id > 1) sb.append("  \u00B7  mag ").append(fmtMag(p[2]));
            if (o.kind == Astro.KIND_BODY && o.id == Astro.MOON) {
                Astro.Eq q = Astro.body(Astro.MOON, Astro.dayNum(timeMs));
                sb.append("  \u00B7  ").append(Math.round(q.illum * 100)).append("% lit, ")
                        .append(Astro.phaseName(q.lon - q.sunLon).toLowerCase(Locale.US));
            } else if (o.kind == Astro.KIND_BODY && o.id >= Astro.MERCURY && o.id <= Astro.MARS) {
                Astro.Eq q = Astro.body(o.id, Astro.dayNum(timeMs));
                sb.append("  \u00B7  ").append(Math.round(q.illum * 100)).append("% lit");
            }
            sb.append('\n');
            sb.append(String.format(Locale.US, "Alt %.0f\u00B0   Az %.0f\u00B0 %s", p[0], p[1], Astro.compass(p[1])));
            if (p[0] < 0) sb.append("   (below the horizon)");
            sb.append('\n').append(riseSetText(o)).append('\n').append(sky.offsetText(o));
        } else {
            double[] sa = Astro.posOf(Astro.BODIES[Astro.SUN], timeMs, lat, lon);
            Astro.Eq mq = Astro.body(Astro.MOON, Astro.dayNum(timeMs));
            String light = sa[0] > 0 ? "daytime" : (sa[0] > -6 ? "civil twilight" : (sa[0] > -12 ? "nautical twilight"
                    : (sa[0] > -18 ? "astronomical twilight" : "full night")));
            sb.append(String.format(Locale.US, "Sun %.0f\u00B0 (%s)  \u00B7  Moon %d%% lit, %s", sa[0], light,
                    Math.round(mq.illum * 100), Astro.phaseName(mq.lon - mq.sunLon).toLowerCase(Locale.US)));
            sb.append("\nTap a star, planet or deep-sky target for details. Drag to look around, pinch to zoom.");
            sb.append("\nLive aim: hold the phone up and it follows what you point at.");
        }
        if (liveOn && sensorAcc <= 1) sb.append("\nCompass is inaccurate: wave the phone in a figure 8 to calibrate.");
        infoTv.setText(sb.toString());
    }

    private String riseSetText(Astro.Obj o) {
        long ds = dayStart(timeMs);
        String key = o.name + "|" + ds + "|" + lat + "|" + lon;
        if (!key.equals(rsKey)) {
            Astro.RS r = Astro.riseSet(o, ds, lat, lon);
            String s;
            if (r.always) s = "Up all day (circumpolar or midnight sun)";
            else if (r.never) s = "Does not rise on this date at this place";
            else {
                s = "Rises " + hmStr(r.rise) + "  \u00B7  Highest " + hmStr(r.transit)
                        + (r.transit >= 0 ? String.format(Locale.US, " (%.0f\u00B0)", r.transitAlt) : "")
                        + "  \u00B7  Sets " + hmStr(r.set);
            }
            rsKey = key;
            rsText = s;
        }
        return rsText;
    }

    // ------------------------------------------------------------ tonight tab

    private View scroller(LinearLayout inner) {
        ScrollView sv = new ScrollView(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(0, dp(8), 0, dp(16));
        sv.addView(inner, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.setBackgroundColor(t(BG));
        return sv;
    }

    private View buildTonightTab() {
        LinearLayout l = new LinearLayout(this);
        long ws = windowStart(timeMs);
        Astro.Night n = Astro.tonight(ws, lat, lon);
        TextView h = tv("Tonight  \u00B7  " + dayFmt.format(new Date(ws)) + " evening", 20, TEXT, true);
        h.setPadding(dp(14), dp(6), dp(14), 0);
        l.addView(h);
        TextView h2 = tv(place + String.format(Locale.US, "  (%.2f\u00B0, %.2f\u00B0)", lat, lon), 13, SUB, false);
        h2.setPadding(dp(14), 0, dp(14), dp(4));
        l.addView(h2);

        StringBuilder s = new StringBuilder();
        if (n.sunAlwaysUp) s.append("The Sun does not set in this 24 hours (midnight sun).");
        else if (n.sunAlwaysDown) s.append("The Sun stays below the horizon (polar night).");
        else s.append("Sunset ").append(hmStr(n.sunset)).append("   \u00B7   Sunrise ").append(hmStr(n.sunrise));
        s.append("\nCivil dusk ").append(hmStr(n.civDusk)).append("   \u00B7   dawn ").append(hmStr(n.civDawn));
        s.append("\nNautical dusk ").append(hmStr(n.nauDusk)).append("   \u00B7   dawn ").append(hmStr(n.nauDawn));
        if (n.astDusk >= 0 && n.astDawn >= 0) {
            s.append("\nFully dark ").append(hmStr(n.astDusk)).append(" to ").append(hmStr(n.astDawn))
                    .append("  (").append(durStr(n.astDusk, n.astDawn)).append(")");
        } else {
            s.append("\nNo full astronomical darkness tonight at this latitude and season.");
        }
        if (n.moonFreeStart >= 0) {
            s.append("\nDark and Moonless ").append(hmStr(n.moonFreeStart)).append(" to ").append(hmStr(n.moonFreeEnd))
                    .append("  (").append(durStr(n.moonFreeStart, n.moonFreeEnd)).append(")");
        } else {
            s.append("\nThe Moon is up for all of the dark hours: faint objects will be washed out.");
        }
        l.addView(card("Darkness", s.toString(), ACC));

        Astro.BodyNight mb = n.bodies[Astro.MOON];
        StringBuilder ms = new StringBuilder();
        ms.append(n.moonPhase).append("  \u00B7  ").append(Math.round(n.moonIllum * 100)).append("% lit");
        ms.append("\nRises ").append(hmStr(mb.rise)).append("   \u00B7   Sets ").append(hmStr(mb.set));
        LinearLayout moonCard = card("Moon", ms.toString(), 0xFFEFEFE6);
        attachShow(moonCard, Astro.MOON, mb);
        l.addView(moonCard);

        // visible first
        for (int pass = 0; pass < 2; pass++) {
            for (int id = Astro.MERCURY; id <= Astro.NEPTUNE; id++) {
                Astro.BodyNight b = n.bodies[id];
                if ((pass == 0) != b.visible) continue;
                StringBuilder ps = new StringBuilder();
                if (b.visible) {
                    ps.append(String.format(Locale.US, "Best around %s: %.0f\u00B0 up in the %s, mag %.1f",
                            hmStr(b.bestMs), b.bestAlt, Astro.compass(b.bestAz), b.mag));
                    if (id <= Astro.VENUS) {
                        ps.append(String.format(Locale.US, "\n%.0f%% lit  \u00B7  ", b.illum * 100)
                                + (b.bestMs - ws < 12 * 3600000L ? "evening sky" : "morning sky"));
                    }
                    ps.append("\nRises ").append(hmStr(b.rise)).append("   \u00B7   Sets ").append(hmStr(b.set));
                } else {
                    ps.append(b.note);
                }
                if (id >= Astro.URANUS) ps.append("\nNeeds binoculars or a telescope.");
                String title = Astro.BODY_NAMES[id] + (b.visible ? "" : "  \u00B7  not visible tonight");
                LinearLayout c = card(title, ps.toString(), b.visible ? GOOD : SUB);
                if (b.visible) attachShow(c, id, b);
                l.addView(c);
            }
        }
        TextView foot = tv("Tap a card to see it in the sky at its best time. Times use this phone's clock zone. "
                + "Positions are approximate (planets within a few arcminutes).", 12, SUB, false);
        foot.setPadding(dp(14), dp(6), dp(14), dp(6));
        l.addView(foot);
        return scroller(l);
    }

    private void attachShow(LinearLayout card, final int id, final Astro.BodyNight b) {
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                follow = false;
                speedIdx = 0;
                if (b.visible) timeMs = b.bestMs;
                setLive(false);
                sky.setTime(timeMs);
                sky.setSelected(Astro.BODIES[id]);
                sky.centerOn(Astro.BODIES[id], 35);
                showTab(0);
            }
        });
    }

    // ------------------------------------------------------------ events tab

    private View buildEventsTab() {
        LinearLayout l = new LinearLayout(this);
        TextView h = tv("Coming up", 20, TEXT, true);
        h.setPadding(dp(14), dp(6), dp(14), dp(4));
        l.addView(h);
        long now = timeMs;

        StringBuilder ph = new StringBuilder();
        String[] pn = {"New Moon", "First quarter", "Full Moon", "Last quarter"};
        List<long[]> phases = Astro.moonPhases(now, 8);
        for (long[] p : phases) {
            if (ph.length() > 0) ph.append('\n');
            ph.append(dayTimeFmt.format(new Date(p[0]))).append("   ").append(pn[(int) p[1]]);
        }
        l.addView(card("Moon phases", ph.toString(), 0xFFEFEFE6));

        List<Astro.Approach> aps = Astro.approaches(now, 90, lat, lon);
        StringBuilder as = new StringBuilder();
        int shown = 0;
        for (Astro.Approach a : aps) {
            if (shown >= 14) break;
            if (as.length() > 0) as.append("\n\n");
            as.append(dayTimeFmt.format(new Date(a.ms))).append('\n');
            as.append(Astro.BODY_NAMES[a.a]).append(" and ").append(Astro.BODY_NAMES[a.b])
                    .append(String.format(Locale.US, " are %.1f\u00B0 apart", a.sep));
            as.append("  \u00B7  ").append(a.evening ? "evening sky" : "morning sky");
            if (a.sunAlt > -3) as.append("  \u00B7  daylight here");
            shown++;
        }
        if (shown == 0) as.append("No close meetings in the next 90 days.");
        LinearLayout ac = card("Close meetings (next 90 days)", as.toString(), ACC);
        l.addView(ac);

        StringBuilder ms = new StringBuilder();
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        int year = cal.get(Calendar.YEAR);
        class Sh {
            long ms;
            String[] f;
        }
        java.util.ArrayList<Sh> list = new java.util.ArrayList<Sh>();
        for (String[] f : Astro.SHOWERS) {
            for (int y = year; y <= year + 1; y++) {
                Calendar c = Calendar.getInstance();
                c.set(y, Integer.parseInt(f[1]) - 1, Integer.parseInt(f[2]), 2, 0, 0);
                if (c.getTimeInMillis() > now - 2 * 86400000L) {
                    Sh s = new Sh();
                    s.ms = c.getTimeInMillis();
                    s.f = f;
                    list.add(s);
                    break;
                }
            }
        }
        java.util.Collections.sort(list, new java.util.Comparator<Sh>() {
            @Override
            public int compare(Sh a, Sh b) { return a.ms < b.ms ? -1 : (a.ms > b.ms ? 1 : 0); }
        });
        for (int i = 0; i < Math.min(5, list.size()); i++) {
            Sh s = list.get(i);
            double ill = Astro.moonIllum(s.ms);
            String rating = ill < 0.25 ? "dark skies, a good year" : (ill < 0.6 ? "some moonlight" : "bright Moon will wash out fainter meteors");
            if (ms.length() > 0) ms.append("\n\n");
            ms.append(s.f[0]).append("  \u00B7  peak ").append(dayFmt.format(new Date(s.ms)))
                    .append("\nUp to ").append(s.f[3]).append(" an hour under perfect skies, from ").append(s.f[4])
                    .append("\nMoon ").append(Math.round(ill * 100)).append("% lit: ").append(rating);
        }
        l.addView(card("Meteor showers", ms.toString(), WARN));
        TextView foot = tv("Close meetings are geocentric: the Moon can appear up to about 1\u00B0 further from a planet depending on where you stand.",
                12, SUB, false);
        foot.setPadding(dp(14), dp(6), dp(14), dp(6));
        l.addView(foot);
        return scroller(l);
    }

    // ------------------------------------------------------------ setup tab

    private View buildSetupTab() {
        LinearLayout l = new LinearLayout(this);
        TextView h = tv("Setup", 20, TEXT, true);
        h.setPadding(dp(14), dp(6), dp(14), dp(4));
        l.addView(h);

        final TextView placeTv = tv(place + String.format(Locale.US, "\nLatitude %.3f\u00B0, longitude %.3f\u00B0 (east is positive)", lat, lon), 14, TEXT, false);
        LinearLayout pc = card("Where are you?", null, ACC);
        pc.addView(placeTv);
        final EditText latEt = field(String.format(Locale.US, "%.4f", lat), "Latitude (north +)");
        final EditText lonEt = field(String.format(Locale.US, "%.4f", lon), "Longitude (east +)");
        LinearLayout fr = new LinearLayout(this);
        fr.setOrientation(LinearLayout.HORIZONTAL);
        fr.addView(latEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        fr.addView(lonEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pc.addView(fr);
        pc.addView(row(chip("Choose a city", false, new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                new AlertDialog.Builder(MainActivity.this).setTitle("Choose a city").setItems(Astro.PLACE_NAMES,
                        new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface d, int which) {
                                setPlace(Astro.PLACE_NAMES[which], Astro.PLACE_POS[which][0], Astro.PLACE_POS[which][1]);
                                showTab(3);
                            }
                        }).show();
            }
        }), chip("Use these numbers", false, new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                try {
                    double la = Double.parseDouble(latEt.getText().toString().trim());
                    double lo = Double.parseDouble(lonEt.getText().toString().trim());
                    if (la < -90 || la > 90 || lo < -180 || lo > 180) throw new NumberFormatException();
                    setPlace("My place", la, lo);
                    showTab(3);
                } catch (NumberFormatException e) {
                    Toast.makeText(MainActivity.this, "Latitude must be -90 to 90 and longitude -180 to 180.", Toast.LENGTH_LONG).show();
                }
            }
        })));
        l.addView(pc);

        LinearLayout dc = card("Display", null, ACC);
        final TextView redChip = chip("Night-vision red mode: " + (Theme.red ? "on" : "off"), Theme.red, null);
        redChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                Theme.red = !Theme.red;
                sp.edit().putBoolean("red", Theme.red).apply();
                buildUi();
                showTab(3);
            }
        });
        dc.addView(row(redChip));
        TextView ml = tv(String.format(Locale.US, "Faintest star shown: magnitude %.1f", sky.magLimit), 14, TEXT, false);
        ml.setPadding(0, dp(8), 0, 0);
        dc.addView(ml);
        SeekBar sb = new SeekBar(this);
        sb.setMax(25);
        sb.setProgress((int) Math.round((sky.magLimit - 2.0) * 10));
        final TextView mlf = ml;
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                sky.magLimit = 2.0 + p / 10.0;
                mlf.setText(String.format(Locale.US, "Faintest star shown: magnitude %.1f", sky.magLimit));
                sky.invalidate();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) { }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                sp.edit().putFloat("mag", (float) sky.magLimit).apply();
            }
        });
        dc.addView(sb);
        l.addView(dc);

        String sens = rotSensor == null ? "No rotation sensor found: Live aim is unavailable, but free-look still works."
                : String.format(Locale.US, "Live aim uses the rotation sensor. Magnetic declination here is %+.1f\u00B0 and is corrected for, so the view is aligned to true north. Keep the phone away from magnets and metal.", decl);
        l.addView(card("Sensors", sens, ACC));
        l.addView(card("How it works",
                "Sky: a planetarium of 140+ bright stars, 31 constellations, the Sun, Moon and planets, plus a few deep-sky showpieces. "
                        + "Drag to look around, pinch to zoom, tap an object for rise, set and where to point. Use the time buttons or the play speeds to watch the sky turn.\n\n"
                        + "Tonight: when it is dark, when the Moon is out of the way, and which planets are worth looking at.\n\n"
                        + "Events: Moon phases, planet meetings and meteor showers with the Moon's glare rated.\n\n"
                        + "Everything is calculated on the phone, so it works with no signal. Red mode keeps your eyes dark-adapted outside.",
                SUB));
        return scroller(l);
    }

    private EditText field(String value, String hint) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setTextSize(14);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        e.setTextColor(t(TEXT));
        e.setHintTextColor(t(SUB));
        return e;
    }

    private void setPlace(String name, double la, double lo) {
        place = name;
        lat = la;
        lon = lo;
        sp.edit().putString("lat", String.valueOf(la)).putString("lon", String.valueOf(lo)).putString("place", name).apply();
        rsKey = "";
        applyLocation();
        Toast.makeText(this, "Location set to " + name, Toast.LENGTH_SHORT).show();
    }
}
