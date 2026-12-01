package com.dailyapps.lightmeter;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Scene EV reference (tap to meter manually), Sunny 16 and metering tips. */
final class GuidePage {
    private final MainActivity a;
    private final ScrollView root;
    private final TextView sunnyText;
    private final LinearLayout scenes;

    GuidePage(MainActivity act) {
        a = act;
        root = new ScrollView(a);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 14);
        col.setPadding(pad, Ui.dp(a, 4), pad, pad);
        root.addView(col);

        LinearLayout s = Ui.card(a);
        s.addView(Ui.heading(a, "Sunny 16 at your ISO"));
        sunnyText = Ui.text(a, "", 14, Ui.TEXT);
        sunnyText.setTypeface(Typeface.MONOSPACE);
        s.addView(sunnyText);
        col.addView(s, Ui.matchWrap(a, 4));

        LinearLayout sc = Ui.card(a);
        sc.addView(Ui.heading(a, "Scene EV chart – tap to meter by eye"));
        scenes = new LinearLayout(a);
        scenes.setOrientation(LinearLayout.VERTICAL);
        sc.addView(scenes);
        col.addView(sc, Ui.matchWrap(a, 12));

        for (int i = 0; i < Exposure.SCENE_EV.length; i++) {
            final double ev = Exposure.SCENE_EV[i];
            LinearLayout r = Ui.row(a);
            r.setBackground(Ui.round(Ui.CARD2, Ui.dp(a, 10)));
            r.setPadding(Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8));
            r.setMinimumHeight(Ui.dp(a, 48));
            TextView evT = Ui.text(a, (ev > 0 ? "" : "") + (int) ev, 20, Ui.ACCENT);
            evT.setTypeface(Typeface.DEFAULT_BOLD);
            evT.setGravity(Gravity.CENTER);
            r.addView(evT, new LinearLayout.LayoutParams(Ui.dp(a, 48), LinearLayout.LayoutParams.WRAP_CONTENT));
            TextView name = Ui.text(a, Exposure.SCENE_NAME[i], 14, Ui.TEXT);
            r.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            r.setOnClickListener(v -> {
                a.source = 1;
                a.manualEv = (float) ev;
                a.buzz(15);
                a.showTab(0);
            });
            scenes.addView(r, Ui.matchWrap(a, 6));
        }

        LinearLayout t = Ui.card(a);
        t.addView(Ui.heading(a, "Metering tips"));
        String tips =
                "• The light sensor sits next to the front camera. For incident metering, stand where your subject is and point the screen back towards the camera.\n\n"
              + "• Incident readings ignore how dark or bright the subject is, so snow stays white and black cats stay black – no compensation needed.\n\n"
              + "• Use Hold (or tap the gauge) to freeze a reading before you walk back to the camera.\n\n"
              + "• Mark shadows and highlights to measure contrast. Slide film holds about 5 stops, digital 8–12, colour negative 10+.\n\n"
              + "• Calibrate once against your camera's meter (Calibrate → Match a reference EV). Phone sensors can be off by a stop or two.\n\n"
              + "• For long exposures, send the reading to Long / ND, stack your filters and pick your film: it adds reciprocity correction and times the bulb exposure for you.\n\n"
              + "• EV₁₀₀ is the exposure value at ISO 100. Each +1 EV is twice the light.";
        t.addView(Ui.text(a, tips, 14, Ui.TEXT));
        col.addView(t, Ui.matchWrap(a, 12));
    }

    View view() { return root; }

    void refresh() {
        int isoIdx = a.isoIdx;
        double iso = Exposure.isoValue(isoIdx);
        int sh = Exposure.nearestSh(1.0 / iso, true);
        String shL = Exposure.SH_LABELS[sh];
        String[] rows = {
                "Snow / sand     f/22  " + shL,
                "Bright sun      f/16  " + shL,
                "Slight overcast f/11  " + shL,
                "Overcast        f/8   " + shL,
                "Heavy overcast  f/5.6 " + shL,
                "Open shade      f/4   " + shL
        };
        StringBuilder sb = new StringBuilder("ISO " + Exposure.ISO_LABELS[isoIdx] + " (change it on the Meter tab)\n\n");
        for (String r : rows) sb.append(r).append('\n');
        sunnyText.setText(sb.toString().trim());
    }
}
