package com.dailyapps.sundial;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfDocument;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;

public class MainActivity extends Activity implements SensorEventListener {
    static final int BG = 0xFF12161D, PANEL = 0xFF1D232D, TEXT = 0xFFE8E4D8, DIM = 0xFF9AA3B2, ACC = 0xFFFFB454;
    static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};

    static final Object[][] CITIES = {
            {"London", 51.51, -0.13, 0.0}, {"Edinburgh", 55.95, -3.19, 0.0}, {"Dublin", 53.35, -6.26, 0.0},
            {"Reykjavik", 64.15, -21.94, 0.0}, {"Paris", 48.86, 2.35, 1.0}, {"Berlin", 52.52, 13.40, 1.0},
            {"Madrid", 40.42, -3.70, 1.0}, {"Rome", 41.90, 12.50, 1.0}, {"Stockholm", 59.33, 18.07, 1.0},
            {"Lagos", 6.52, 3.38, 1.0}, {"Athens", 37.98, 23.73, 2.0}, {"Helsinki", 60.17, 24.94, 2.0},
            {"Cairo", 30.04, 31.24, 2.0}, {"Cape Town", -33.92, 18.42, 2.0}, {"Istanbul", 41.01, 28.98, 3.0},
            {"Moscow", 55.76, 37.62, 3.0}, {"Nairobi", -1.29, 36.82, 3.0}, {"Dubai", 25.20, 55.27, 4.0},
            {"Delhi", 28.61, 77.21, 5.5}, {"Bangkok", 13.75, 100.50, 7.0}, {"Singapore", 1.35, 103.82, 8.0},
            {"Beijing", 39.90, 116.41, 8.0}, {"Perth", -31.95, 115.86, 8.0}, {"Tokyo", 35.68, 139.69, 9.0},
            {"Seoul", 37.57, 126.98, 9.0}, {"Sydney", -33.87, 151.21, 10.0}, {"Melbourne", -37.81, 144.96, 10.0},
            {"Brisbane", -27.47, 153.03, 10.0}, {"Auckland", -36.85, 174.76, 12.0}, {"Honolulu", 21.31, -157.86, -10.0},
            {"Anchorage", 61.22, -149.90, -9.0}, {"Vancouver", 49.28, -123.12, -8.0}, {"Los Angeles", 34.05, -118.24, -8.0},
            {"Denver", 39.74, -104.99, -7.0}, {"Chicago", 41.88, -87.63, -6.0}, {"Mexico City", 19.43, -99.13, -6.0},
            {"New York", 40.71, -74.01, -5.0}, {"Toronto", 43.65, -79.38, -5.0}, {"Bogota", 4.71, -74.07, -5.0},
            {"Sao Paulo", -23.55, -46.63, -3.0}, {"Buenos Aires", -34.60, -58.38, -3.0}};

    Dial dial = new Dial();
    SharedPreferences sp;
    FrameLayout content;
    TextView[] tabs = new TextView[4];
    int tab = -1;
    Handler handler = new Handler();

    // dial tab state
    DialView dv;
    TextView info, timeLbl, dateLbl;
    SeekBar timeSeek, dateSeek;
    Button playBtn;
    int doy, minutes;
    boolean playing;
    Runnable ticker;

    // align tab
    AlignView av;
    SensorManager sm;
    Sensor rot;
    double lastWallFace = 180;
    boolean haveWall;
    Button useWallBtn;

    // make tab
    CorrView cv;

    boolean updating;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("sundial", MODE_PRIVATE);
        load();
        sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        rot = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        Calendar now = Calendar.getInstance();
        doy = now.get(Calendar.DAY_OF_YEAR);
        if (doy > 365) doy = 365;
        minutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(PANEL);
        String[] names = {"Dial", "Design", "Align", "Make"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(names[i]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(15);
            t.setPadding(0, dp(14), 0, dp(14));
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    showTab(idx);
                }
            });
            bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            tabs[i] = t;
        }
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        showTab(0);
    }

    int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    // ------------------------------------------------------------ persistence
    void load() {
        dial.lat = Double.parseDouble(sp.getString("lat", "51.51"));
        dial.lon = Double.parseDouble(sp.getString("lon", "-0.13"));
        dial.utcOff = Double.parseDouble(sp.getString("utc", "0"));
        dial.dst = sp.getBoolean("dst", false);
        dial.type = sp.getInt("type", 0);
        dial.wallAz = sp.getInt("wallAz", 180);
        dial.plateW = sp.getInt("pw", 170);
        dial.plateH = sp.getInt("ph", 140);
        dial.styleLen = sp.getInt("sl", 70);
        dial.roman = sp.getBoolean("roman", false);
        dial.corrected = sp.getBoolean("corr", true);
        dial.half = sp.getBoolean("half", true);
        dial.firstHour = sp.getInt("fh", 6);
        dial.lastHour = sp.getInt("lh", 18);
        dial.place = sp.getString("place", "London");
        dial.compute();
    }

    void save() {
        sp.edit().putString("lat", String.valueOf(dial.lat)).putString("lon", String.valueOf(dial.lon))
                .putString("utc", String.valueOf(dial.utcOff)).putBoolean("dst", dial.dst)
                .putInt("type", dial.type).putInt("wallAz", (int) Math.round(dial.wallAz))
                .putInt("pw", (int) dial.plateW).putInt("ph", (int) dial.plateH).putInt("sl", (int) dial.styleLen)
                .putBoolean("roman", dial.roman).putBoolean("corr", dial.corrected).putBoolean("half", dial.half)
                .putInt("fh", dial.firstHour).putInt("lh", dial.lastHour).putString("place", dial.place).apply();
        dial.compute();
    }

    // ------------------------------------------------------------ tabs
    void showTab(int i) {
        stopPlay();
        stopSensor();
        tab = i;
        for (int k = 0; k < 4; k++) {
            tabs[k].setTextColor(k == i ? ACC : DIM);
            tabs[k].setTypeface(null, k == i ? Typeface.BOLD : Typeface.NORMAL);
        }
        content.removeAllViews();
        if (i == 0) content.addView(buildDial());
        else if (i == 1) content.addView(buildDesign());
        else if (i == 2) content.addView(buildAlign());
        else content.addView(buildMake());
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopPlay();
        stopSensor();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tab == 2) startSensor();
    }

    // ------------------------------------------------------------ UI helpers
    TextView tv(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    Button btn(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(TEXT);
        b.setTextSize(14);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF2C3440);
        g.setCornerRadius(dp(10));
        b.setBackground(g);
        b.setMinHeight(dp(44));
        b.setMinimumHeight(dp(44));
        b.setOnClickListener(l);
        return b;
    }

    void styleBtn(Button b, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? ACC : 0xFF2C3440);
        g.setCornerRadius(dp(10));
        b.setBackground(g);
        b.setTextColor(on ? 0xFF1A1305 : TEXT);
    }

    LinearLayout.LayoutParams lp(int w, int h, float wt, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, wt);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    interface IntCb {
        void on(int v);
    }

    SeekBar seek(LinearLayout parent, final String label, final String unit, final int min, final int max, int cur, final IntCb cb) {
        final TextView t = tv(label + ": " + cur + unit, 14, TEXT);
        t.setPadding(0, dp(10), 0, 0);
        parent.addView(t);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(cur - min);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                int v = p + min;
                t.setText(label + ": " + v + unit);
                if (user) cb.on(v);
            }

            public void onStartTrackingTouch(SeekBar s) {
            }

            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        parent.addView(sb);
        return sb;
    }

    CheckBox check(LinearLayout parent, String label, boolean on, final CompoundButton.OnCheckedChangeListener l) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setTextColor(TEXT);
        c.setTextSize(14);
        c.setChecked(on);
        c.setOnCheckedChangeListener(l);
        parent.addView(c);
        return c;
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    // ------------------------------------------------------------ DIAL TAB
    View buildDial() {
        dial.compute();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        dv = new DialView(this);
        dv.d = dial;
        col.addView(dv, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(PANEL);
        box.setPadding(dp(12), dp(6), dp(12), dp(6));
        info = tv("", 13, TEXT);
        box.addView(info);
        timeLbl = tv("", 13, DIM);
        box.addView(timeLbl);
        timeSeek = new SeekBar(this);
        timeSeek.setMax(1439);
        timeSeek.setProgress(minutes);
        timeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (u) {
                    minutes = p;
                    refreshLive();
                }
            }

            public void onStartTrackingTouch(SeekBar s) {
            }

            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        box.addView(timeSeek);
        dateLbl = tv("", 13, DIM);
        box.addView(dateLbl);
        dateSeek = new SeekBar(this);
        dateSeek.setMax(364);
        dateSeek.setProgress(doy - 1);
        dateSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (u) {
                    doy = p + 1;
                    refreshLive();
                }
            }

            public void onStartTrackingTouch(SeekBar s) {
            }

            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        box.addView(dateSeek);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(btn("Now", new View.OnClickListener() {
            public void onClick(View v) {
                Calendar c = Calendar.getInstance();
                doy = Math.min(365, c.get(Calendar.DAY_OF_YEAR));
                minutes = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
                syncSeeks();
                refreshLive();
            }
        }), lp(0, -2, 1f, 0, 0, 4, 0));
        row.addView(btn("21 Jun", dayJump(172)), lp(0, -2, 1f, 2, 0, 2, 0));
        row.addView(btn("22 Sep", dayJump(265)), lp(0, -2, 1f, 2, 0, 2, 0));
        row.addView(btn("21 Dec", dayJump(355)), lp(0, -2, 1f, 2, 0, 2, 0));
        playBtn = btn("\u25b6 Day", new View.OnClickListener() {
            public void onClick(View v) {
                if (playing) stopPlay();
                else startPlay();
            }
        });
        row.addView(playBtn, lp(0, -2, 1.2f, 4, 0, 0, 0));
        box.addView(row, new LinearLayout.LayoutParams(-1, -2));
        col.addView(box, new LinearLayout.LayoutParams(-1, -2));
        refreshLive();
        return col;
    }

    View.OnClickListener dayJump(final int d) {
        return new View.OnClickListener() {
            public void onClick(View v) {
                doy = d;
                syncSeeks();
                refreshLive();
            }
        };
    }

    void syncSeeks() {
        timeSeek.setProgress(minutes);
        dateSeek.setProgress(doy - 1);
    }

    void startPlay() {
        playing = true;
        playBtn.setText("\u275a\u275a Stop");
        ticker = new Runnable() {
            public void run() {
                if (!playing) return;
                minutes += 6;
                if (minutes >= 1440) minutes = 0;
                syncSeeks();
                refreshLive();
                handler.postDelayed(this, 40);
            }
        };
        handler.post(ticker);
    }

    void stopPlay() {
        playing = false;
        if (ticker != null) handler.removeCallbacks(ticker);
        if (playBtn != null) playBtn.setText("\u25b6 Day");
    }

    static String dateStr(int doy) {
        GregorianCalendar c = new GregorianCalendar();
        c.set(Calendar.DAY_OF_YEAR, doy);
        return c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)];
    }

    void refreshLive() {
        double ch = minutes / 60.0;
        Dial.Live L = dial.live(doy, ch);
        dv.live = L;
        dv.invalidate();
        timeLbl.setText("Clock time at " + dial.place + ": " + Sun.hm(ch) + (dial.dst ? " (summer time)" : ""));
        dateLbl.setText("Date: " + dateStr(doy));
        StringBuilder sb = new StringBuilder();
        double dialRead = L.tApp + dial.K;
        if (!dial.ok) {
            sb.append(dial.warn);
        } else if (!L.up) {
            sb.append("Sun is below the horizon (").append(String.format(Locale.US, "%.0f", L.alt)).append("\u00b0).");
        } else if (!L.lit) {
            sb.append(String.format(Locale.US, "Sun is up (alt %.0f\u00b0, az %.0f\u00b0) but not shining on this face.", L.alt, L.az));
        } else {
            double diff = Sun.wrap180((ch - dialRead) * 15) / 15.0 * 60;
            sb.append("Shadow reads ").append(Sun.hm(dialRead)).append(dial.corrected ? " (clock scale)" : " (sun time)")
                    .append(String.format(Locale.US, ". Sun alt %.0f\u00b0, az %.0f\u00b0.", L.alt, L.az));
            sb.append("\n").append(Math.abs(diff) < 0.5 ? "Dial and clock agree."
                    : String.format(Locale.US, "Clock is %.0f min %s the dial.", Math.abs(diff), diff > 0 ? "ahead of" : "behind"));
        }
        sb.append(String.format(Locale.US, "\nDeclination %.1f\u00b0, equation of time %+.1f min.", L.dec, L.eot));
        info.setText(sb.toString());
    }

    // ------------------------------------------------------------ DESIGN TAB
    Button[] typeBtns;

    View buildDesign() {
        ScrollView sv = new ScrollView(this);
        final LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(14), dp(16), dp(24));
        sv.addView(col);
        col.addView(tv("Where will it stand?", 18, ACC));
        final TextView placeLbl = tv(dial.place, 15, TEXT);
        placeLbl.setPadding(0, dp(6), 0, dp(4));
        col.addView(placeLbl);
        final EditText latE = numField(String.valueOf(dial.lat));
        final EditText lonE = numField(String.valueOf(dial.lon));
        final EditText utcE = numField(String.valueOf(dial.utcOff));
        Button city = btn("Choose a city\u2026", null);
        final String[] names = new String[CITIES.length];
        for (int i = 0; i < CITIES.length; i++) names[i] = (String) CITIES[i][0];
        city.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this).setTitle("City")
                        .setItems(names, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface dd, int which) {
                                Object[] c = CITIES[which];
                                updating = true;
                                dial.place = (String) c[0];
                                dial.lat = (Double) c[1];
                                dial.lon = (Double) c[2];
                                dial.utcOff = (Double) c[3];
                                latE.setText(String.valueOf(dial.lat));
                                lonE.setText(String.valueOf(dial.lon));
                                utcE.setText(String.valueOf(dial.utcOff));
                                placeLbl.setText(dial.place);
                                updating = false;
                                save();
                                buildDesignSummary();
                            }
                        }).show();
            }
        });
        col.addView(city, lp(-1, -2, 0, 0, 0, 0, 6));
        col.addView(tv("Latitude (north +, south \u2212)", 13, DIM));
        col.addView(latE);
        col.addView(tv("Longitude (east +, west \u2212)", 13, DIM));
        col.addView(lonE);
        col.addView(tv("Clock offset from UTC, hours (standard time)", 13, DIM));
        col.addView(utcE);
        watch(latE, 0, placeLbl);
        watch(lonE, 1, placeLbl);
        watch(utcE, 2, placeLbl);
        check(col, "Daylight saving (summer time) in force", dial.dst, new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean on) {
                dial.dst = on;
                save();
                buildDesignSummary();
            }
        });

        TextView h2 = tv("Kind of dial", 18, ACC);
        h2.setPadding(0, dp(18), 0, dp(6));
        col.addView(h2);
        LinearLayout tr = new LinearLayout(this);
        typeBtns = new Button[3];
        for (int i = 0; i < 3; i++) {
            final int k = i;
            typeBtns[i] = btn(Dial.TYPES[i], new View.OnClickListener() {
                public void onClick(View v) {
                    dial.type = k;
                    save();
                    for (int j = 0; j < 3; j++) styleBtn(typeBtns[j], j == dial.type);
                    buildDesignSummary();
                }
            });
            styleBtn(typeBtns[i], i == dial.type);
            tr.addView(typeBtns[i], lp(0, -2, 1f, 2, 0, 2, 0));
        }
        col.addView(tr);
        seek(col, "Wall faces (compass bearing, 180 = due south)", "\u00b0", 0, 359, (int) dial.wallAz, new IntCb() {
            public void on(int v) {
                dial.wallAz = v;
                save();
                buildDesignSummary();
            }
        });
        col.addView(tv("Only used for the vertical wall dial. Measure a real wall on the Align tab.", 12, DIM));

        TextView h3 = tv("Plate and gnomon", 18, ACC);
        h3.setPadding(0, dp(18), 0, 0);
        col.addView(h3);
        seek(col, "Plate width", " mm", 80, 190, (int) dial.plateW, new IntCb() {
            public void on(int v) {
                dial.plateW = v;
                save();
                buildDesignSummary();
            }
        });
        seek(col, "Plate height", " mm", 80, 245, (int) dial.plateH, new IntCb() {
            public void on(int v) {
                dial.plateH = v;
                save();
                buildDesignSummary();
            }
        });
        seek(col, "Style (gnomon edge) length", " mm", 30, 150, (int) dial.styleLen, new IntCb() {
            public void on(int v) {
                dial.styleLen = v;
                save();
                buildDesignSummary();
            }
        });

        TextView h4 = tv("Hours and style", 18, ACC);
        h4.setPadding(0, dp(18), 0, 0);
        col.addView(h4);
        seek(col, "First hour", ":00", 3, 11, dial.firstHour, new IntCb() {
            public void on(int v) {
                dial.firstHour = v;
                save();
                buildDesignSummary();
            }
        });
        seek(col, "Last hour", ":00", 13, 21, dial.lastHour, new IntCb() {
            public void on(int v) {
                dial.lastHour = v;
                save();
                buildDesignSummary();
            }
        });
        check(col, "Roman numerals", dial.roman, new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean on) {
                dial.roman = on;
                save();
            }
        });
        check(col, "Half-hour and quarter-hour marks", dial.half, new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean on) {
                dial.half = on;
                save();
            }
        });
        check(col, "Build the longitude and summer-time offset into the hour lines (reads clock hours, off only by the equation of time)", dial.corrected, new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean on) {
                dial.corrected = on;
                save();
                buildDesignSummary();
            }
        });
        summary = tv("", 14, TEXT);
        summary.setPadding(dp(12), dp(12), dp(12), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(PANEL);
        g.setCornerRadius(dp(10));
        summary.setBackground(g);
        col.addView(summary, lp(-1, -2, 0, 0, 16, 0, 0));
        buildDesignSummary();
        return sv;
    }

    TextView summary;

    void buildDesignSummary() {
        if (summary == null) return;
        dial.compute();
        String s = dial.ok ? dial.styleDesc() : dial.warn;
        if (dial.ok) s += String.format(Locale.US, "\n\nPlate %.0f \u00d7 %.0f mm.", dial.plateW, dial.plateH);
        summary.setText(s);
    }

    EditText numField(String v) {
        EditText e = new EditText(this);
        e.setText(v);
        e.setTextColor(TEXT);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        e.setSingleLine(true);
        return e;
    }

    void watch(final EditText e, final int which, final TextView placeLbl) {
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                if (updating) return;
                try {
                    double v = Double.parseDouble(s.toString());
                    if (which == 0 && Math.abs(v) <= 89) dial.lat = v;
                    else if (which == 1 && Math.abs(v) <= 180) dial.lon = v;
                    else if (which == 2 && Math.abs(v) <= 14) dial.utcOff = v;
                    else return;
                    dial.place = "Custom location";
                    placeLbl.setText(dial.place);
                    save();
                    buildDesignSummary();
                } catch (NumberFormatException ex) {
                    // ignore partial input
                }
            }
        });
    }

    // ------------------------------------------------------------ ALIGN TAB
    View buildAlign() {
        dial.compute();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        av = new AlignView(this);
        col.addView(av, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(PANEL);
        box.setPadding(dp(12), dp(8), dp(12), dp(8));
        String how;
        if (dial.type == 0)
            how = "Lay the phone flat on the finished dial with its top edge along the noon line. Turn the dial until the amber marker sits under the white index, and keep the bubble centred.";
        else if (dial.type == 1)
            how = "Hold the phone upright with its back flat against the wall. It reads which way the wall faces so you can set it on the Design tab.";
        else
            how = "Lay the phone on the tilted plate, top edge toward the high edge. Tilt until the reading matches the target, facing true " + (dial.lat >= 0 ? "north" : "south") + ".";
        TextView t = tv(how, 12, DIM);
        box.addView(t);
        useWallBtn = btn("Use this wall direction in the design", new View.OnClickListener() {
            public void onClick(View v) {
                if (!haveWall) return;
                dial.wallAz = Math.round(lastWallFace);
                save();
                toast("Wall direction set to " + (int) dial.wallAz + "\u00b0");
            }
        });
        if (dial.type == 1) box.addView(useWallBtn, lp(-1, -2, 0, 0, 6, 0, 0));
        col.addView(box, new LinearLayout.LayoutParams(-1, -2));
        startSensor();
        return col;
    }

    void startSensor() {
        if (av == null || tab != 2) return;
        if (rot == null) {
            av.has = false;
            av.invalidate();
            return;
        }
        sm.registerListener(this, rot, SensorManager.SENSOR_DELAY_UI);
    }

    void stopSensor() {
        if (sm != null) sm.unregisterListener(this);
    }

    public void onAccuracyChanged(Sensor s, int a) {
    }

    public void onSensorChanged(SensorEvent e) {
        if (av == null || tab != 2) return;
        float[] R = new float[9];
        SensorManager.getRotationMatrixFromVector(R, e.values);
        double decl = 0;
        try {
            decl = new GeomagneticField((float) dial.lat, (float) dial.lon, 0f, System.currentTimeMillis()).getDeclination();
        } catch (Exception ex) {
            decl = 0;
        }
        av.has = true;
        float[] o = new float[3];
        double ref = dial.lat >= 0 ? 0 : 180;
        String pole = dial.lat >= 0 ? "north" : "south";
        if (dial.type == 1) {
            float[] r2 = new float[9];
            SensorManager.remapCoordinateSystem(R, SensorManager.AXIS_X, SensorManager.AXIS_Z, r2);
            SensorManager.getOrientation(r2, o);
            double back = Sun.wrap360(Math.toDegrees(o[0]) + decl);
            double face = Sun.wrap360(back + 180);
            lastWallFace = face;
            haveWall = true;
            av.heading = back;
            av.hasTarget = false;
            av.tiltX = Math.toDegrees(Math.asin(clamp(R[6])));
            av.tiltY = Math.toDegrees(Math.asin(clamp(R[8])));
            double off = Sun.wrap180(face - (dial.lat >= 0 ? 180 : 0));
            String card = dial.lat >= 0 ? "south" : "north";
            av.l1 = String.format(Locale.US, "Wall faces %.0f\u00b0", face);
            av.l2 = Math.abs(off) < 0.5 ? "Facing due " + card
                    : String.format(Locale.US, "%.0f\u00b0 %s of due %s", Math.abs(off), (dial.lat >= 0 ? off > 0 : off < 0) ? "west" : "east", card);
            double lean = Math.hypot(av.tiltX, av.tiltY);
            av.l3 = lean < 1 ? "Phone is upright" : String.format(Locale.US, "Phone leaning %.1f\u00b0 \u2013 hold it upright", lean);
        } else if (dial.type == 0) {
            SensorManager.getOrientation(R, o);
            double top = Sun.wrap360(Math.toDegrees(o[0]) + decl);
            av.heading = top;
            av.hasTarget = true;
            av.target = ref;
            av.tiltX = Math.toDegrees(Math.asin(clamp(R[6])));
            av.tiltY = Math.toDegrees(Math.asin(clamp(R[7])));
            double delta = Sun.wrap180(top - ref);
            av.l1 = String.format(Locale.US, "Noon line points %.0f\u00b0", top);
            av.l2 = Math.abs(delta) < 1.0 ? "Aligned with true " + pole
                    : String.format(Locale.US, "Turn the dial %.0f\u00b0 %s", Math.abs(delta), delta > 0 ? "anticlockwise" : "clockwise");
            double tilt = Math.hypot(av.tiltX, av.tiltY);
            av.l3 = tilt < 0.7 ? "Level" : String.format(Locale.US, "Not level: %.1f\u00b0 off", tilt);
        } else {
            double facing = Sun.wrap360(Math.toDegrees(Math.atan2(R[2], R[5])) + decl);
            double tilt = Math.toDegrees(Math.acos(clamp(R[8])));
            double want = 90 - Math.abs(dial.lat);
            av.heading = facing;
            av.hasTarget = true;
            av.target = ref;
            av.tiltX = 0;
            av.tiltY = tilt - want;
            av.l1 = String.format(Locale.US, "Plate tilt %.1f\u00b0 (target %.1f\u00b0)", tilt, want);
            double delta = Sun.wrap180(facing - ref);
            av.l2 = Math.abs(delta) < 1.0 ? "Facing true " + pole : String.format(Locale.US, "Facing %.0f\u00b0 \u2013 turn %.0f\u00b0 %s", facing, Math.abs(delta), delta > 0 ? "anticlockwise" : "clockwise");
            av.l3 = Math.abs(tilt - want) < 0.7 ? "Tilt is right" : (tilt > want ? "Lower the plate" : "Raise the plate");
        }
        av.invalidate();
    }

    static double clamp(double v) {
        return Math.max(-1, Math.min(1, v));
    }

    // ------------------------------------------------------------ MAKE TAB
    View buildMake() {
        dial.compute();
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(14), dp(16), dp(24));
        sv.addView(col);
        col.addView(tv("Print and build", 18, ACC));
        col.addView(tv(dial.ok ? dial.styleDesc() : dial.warn, 14, TEXT));
        LinearLayout r = new LinearLayout(this);
        r.addView(btn("PDF \u2013 A4", new View.OnClickListener() {
            public void onClick(View v) {
                savePdf(false);
            }
        }), lp(0, -2, 1f, 0, 10, 4, 0));
        r.addView(btn("PDF \u2013 US Letter", new View.OnClickListener() {
            public void onClick(View v) {
                savePdf(true);
            }
        }), lp(0, -2, 1f, 4, 10, 0, 0));
        col.addView(r);
        col.addView(btn("Share design summary", new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, summaryText());
                startActivity(Intent.createChooser(i, "Share"));
            }
        }), lp(-1, -2, 0, 0, 8, 0, 0));
        col.addView(tv("The PDF is true size: page 1 is the dial plate with a 100 mm check ruler (print at 100 %, not 'fit to page'), page 2 is the gnomon template with a glue tab. Saved to Downloads/Sundial.", 12, DIM));

        TextView h = tv("Reading it like a clock", 18, ACC);
        h.setPadding(0, dp(18), 0, dp(4));
        col.addView(h);
        col.addView(tv(dial.corrected
                ? "Longitude and summer time are built into your hour lines, so only the equation of time is left. Add the correction below to the dial reading."
                : "Hour lines show sun time. Add the correction below (equation of time, longitude and summer time together) to the dial reading.", 13, DIM));
        cv = new CorrView(this);
        cv.d = dial;
        cv.sel = doy;
        col.addView(cv, lp(-1, 180 * 3 / 2, 0, 0, 8, 0, 8));
        col.addView(tv("Minutes to add to the dial reading through the year", 12, DIM));
        StringBuilder sb = new StringBuilder();
        int[] mid = {15, 46, 74, 105, 135, 166, 196, 227, 258, 288, 319, 349};
        for (int m = 0; m < 12; m++) {
            double c = dial.corrMinutes(mid[m]);
            sb.append(String.format(Locale.US, "%s 15   %s\n", MONTHS[m], fmtCorr(c)));
        }
        TextView tb = tv(sb.toString(), 14, TEXT);
        tb.setTypeface(Typeface.MONOSPACE);
        tb.setPadding(0, dp(8), 0, 0);
        col.addView(tb);

        TextView h2 = tv("Building it", 18, ACC);
        h2.setPadding(0, dp(14), 0, dp(4));
        col.addView(h2);
        col.addView(tv(instructions(), 14, TEXT));
        return sv;
    }

    static String fmtCorr(double c) {
        int m = (int) Math.floor(Math.abs(c));
        int s = (int) Math.round((Math.abs(c) - m) * 60);
        if (s == 60) {
            m++;
            s = 0;
        }
        return String.format(Locale.US, "%s%d min %02d s", c < 0 ? "\u2212" : "+", m, s);
    }

    String instructions() {
        StringBuilder s = new StringBuilder();
        if (dial.type == 0) {
            s.append("1. Print, cut out and glue the plate to a flat, rigid board.\n");
            s.append("2. Cut out the gnomon triangle, fold the tab and glue it along the dashed 'gnomon base' line with the sharp angle at the dot where the hour lines meet.\n");
            s.append("3. Put the dial on a level, sunny spot. Turn it until the noon line points to true " + (dial.lat >= 0 ? "north" : "south") + " (use the Align tab; a magnetic compass is off by the local declination).\n");
        } else if (dial.type == 1) {
            s.append("1. Print and glue the plate to a board or wall plate, with the dot at the top.\n");
            s.append("2. Glue the gnomon along the dashed line so the sharp angle sits at the dot and the style slopes down and out from the wall.\n");
            s.append("3. Fix it to the wall with the noon line exactly vertical (use a plumb line). The wall must face " + (int) dial.wallAz + "\u00b0.\n");
        } else {
            s.append("1. Print the plate and glue it to a rigid disc or board.\n");
            s.append("2. Push a straight rod, " + (int) dial.styleLen + " mm long, through the centre dot at exactly 90\u00b0 to the plate.\n");
            s.append("3. Tilt the plate " + String.format(Locale.US, "%.1f", 90 - Math.abs(dial.lat)) + "\u00b0 from flat, with the 12 at the lower edge, facing true " + (dial.lat >= 0 ? "north" : "south") + ". Read the shadow of the rod on the upper face in spring and summer; in autumn and winter the sun shines on the underside, so you need a second reading plate.\n");
        }
        s.append("4. Read the time at the shadow edge of the style, then add the correction for today's date.");
        return s.toString();
    }

    String summaryText() {
        StringBuilder s = new StringBuilder();
        s.append("Sundial design: ").append(Dial.TYPES[dial.type]).append(" dial for ").append(dial.place).append("\n");
        s.append(String.format(Locale.US, "Latitude %.2f, longitude %.2f, UTC%+.1f%s\n", dial.lat, dial.lon, dial.utcOff, dial.dst ? " + summer time" : ""));
        s.append(String.format(Locale.US, "Plate %.0f x %.0f mm, hours %d:00 to %d:00\n", dial.plateW, dial.plateH, dial.firstHour, dial.lastHour));
        if (dial.ok) s.append(dial.styleDesc()).append("\n");
        s.append("Add to the dial reading to get clock time:\n");
        int[] mid = {15, 46, 74, 105, 135, 166, 196, 227, 258, 288, 319, 349};
        for (int m = 0; m < 12; m++) s.append(MONTHS[m]).append(" 15: ").append(fmtCorr(dial.corrMinutes(mid[m]))).append("\n");
        return s.toString();
    }

    // ------------------------------------------------------------ PDF
    void savePdf(boolean letter) {
        dial.compute();
        if (!dial.ok) {
            toast("This design can't be drawn: " + dial.warn);
            return;
        }
        if (Build.VERSION.SDK_INT < 29) {
            toast("PDF saving needs Android 10 or newer. Use 'Share design summary' instead.");
            return;
        }
        try {
            final float MM = 72f / 25.4f;
            int pw = letter ? 612 : 595, ph = letter ? 792 : 842;
            PdfDocument doc = new PdfDocument();
            PdfDocument.Page pg = doc.startPage(new PdfDocument.PageInfo.Builder(pw, ph, 1).create());
            Canvas c = pg.getCanvas();
            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setColor(Color.BLACK);
            tp.setTextSize(13);
            tp.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            c.drawText("Sundial \u2013 " + Dial.TYPES[dial.type] + " \u2013 " + dial.place, 10 * MM, 10 * MM, tp);
            tp.setTypeface(Typeface.SANS_SERIF);
            tp.setTextSize(8);
            c.drawText(String.format(Locale.US, "Latitude %.2f, longitude %.2f. Print at 100%%: this ruler must measure 100 mm.", dial.lat, dial.lon), 10 * MM, 15 * MM, tp);
            Paint rulerP = new Paint(Paint.ANTI_ALIAS_FLAG);
            rulerP.setColor(Color.BLACK);
            rulerP.setStrokeWidth(0.8f);
            c.drawLine(10 * MM, 18 * MM, 110 * MM, 18 * MM, rulerP);
            for (int k = 0; k <= 10; k++) c.drawLine((10 + k * 10) * MM, 17 * MM, (10 + k * 10) * MM, 19 * MM, rulerP);
            DialView.draw(c, dial, null, MM, (pw - (float) dial.plateW * MM) / 2f, 22 * MM, true);
            doc.finishPage(pg);

            PdfDocument.Page pg2 = doc.startPage(new PdfDocument.PageInfo.Builder(pw, ph, 2).create());
            gnomonPage(pg2.getCanvas(), MM);
            doc.finishPage(pg2);

            ContentValues cvals = new ContentValues();
            cvals.put(MediaStore.Downloads.DISPLAY_NAME, "sundial_" + dial.place.replace(' ', '_') + "_" + System.currentTimeMillis() + ".pdf");
            cvals.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
            cvals.put(MediaStore.Downloads.RELATIVE_PATH, "Download/Sundial");
            Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cvals);
            if (u == null) throw new Exception("no uri");
            OutputStream os = getContentResolver().openOutputStream(u);
            doc.writeTo(os);
            os.close();
            doc.close();
            toast("Saved to Downloads/Sundial");
        } catch (Exception ex) {
            toast("Could not save the PDF");
        }
    }

    void gnomonPage(Canvas c, float MM) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.BLACK);
        p.setTextSize(13);
        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        c.drawText("Gnomon template (actual size)", 10 * MM, 10 * MM, p);
        p.setTypeface(Typeface.SANS_SERIF);
        p.setTextSize(9);
        String[] lines = instructions().split("\n");
        float y = 17 * MM;
        for (String l : lines) {
            String[] w = DialView.wrap(l, 95);
            for (String part : w) {
                c.drawText(part, 10 * MM, y, p);
                y += 11;
            }
        }
        y += 8 * MM;
        if (dial.type == 2) {
            c.drawText("Equatorial dial: use a straight rod " + (int) dial.styleLen + " mm long instead of a gnomon.", 10 * MM, y, p);
            return;
        }
        float b = (float) dial.gB * MM, h = (float) dial.gH * MM;
        float x0 = 20 * MM, y0 = y + h + 6 * MM;
        Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
        s.setStyle(Paint.Style.STROKE);
        s.setStrokeWidth(0.9f);
        s.setColor(Color.BLACK);
        Path tri = new Path();
        tri.moveTo(x0, y0);
        tri.lineTo(x0 + b, y0);
        tri.lineTo(x0 + b, y0 - h);
        tri.close();
        c.drawPath(tri, s);
        // glue tab below the base
        Path tab = new Path();
        tab.moveTo(x0, y0);
        tab.lineTo(x0 + 4 * MM, y0 + 9 * MM);
        tab.lineTo(x0 + b - 4 * MM, y0 + 9 * MM);
        tab.lineTo(x0 + b, y0);
        c.drawPath(tab, s);
        p.setTextSize(9);
        c.drawText("fold here, glue the tab to the dashed line on the dial", x0 + 6 * MM, y0 + 15 * MM, p);
        c.drawText(String.format(Locale.US, "base %.1f mm", dial.gB), x0 + b / 2f - 18 * MM, y0 - 2 * MM, p);
        c.drawText(String.format(Locale.US, "height %.1f mm", dial.gH), x0 + b + 3 * MM, y0 - h / 2f, p);
        c.drawText(String.format(Locale.US, "%.1f\u00b0", dial.ang), x0 + 8 * MM, y0 - 2 * MM - 3 * MM, p);
        c.drawText("style edge", x0 + b / 2f - 14 * MM, y0 - h / 2f - 5 * MM, p);
    }
}
