package com.dailyapps.vegplot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;

/** Garden model and all the planning rules. No Android classes in here. */
final class Plan {
    static final int FIRST_WEEK = -26, LAST_WEEK = 48;

    static final class Bed {
        int id;
        String name;
        int w, h; // cm
    }

    static final class Planting {
        int id, bed, year;
        String crop;
        int x, y, w, h;   // cm inside the bed
        int shift;        // weeks later (or earlier) than the usual date
        int done;         // bit set of finished jobs
        float harvested;  // kg

        Crop c() { return Crop.get(crop); }
        int start() { return c().out + shift; }          // in the ground from
        int finish() { return c().end + shift; }         // until
    }

    static final class Job {
        static final int SOW = 1, PLANT = 2, PICK = 4, CLEAR = 8;
        Planting p;
        int type, week;
        String text;
    }

    static final class Note {
        boolean good;
        String text;
        Planting a, b;
    }

    final List<Bed> beds = new ArrayList<>();
    final List<Planting> plantings = new ArrayList<>();
    int frostMonth = 4, frostDay = 20; // month 1-12
    int nextId = 1;

    Bed addBed(String name, int w, int h) {
        Bed b = new Bed();
        b.id = nextId++;
        b.name = name;
        b.w = w;
        b.h = h;
        beds.add(b);
        return b;
    }

    Planting add(Bed bed, int year, String crop, int x, int y, int w, int h) {
        Planting p = new Planting();
        p.id = nextId++;
        p.bed = bed.id;
        p.year = year;
        p.crop = crop;
        p.x = x;
        p.y = y;
        p.w = w;
        p.h = h;
        plantings.add(p);
        return p;
    }

    Bed bed(int id) {
        for (Bed b : beds) if (b.id == id) return b;
        return null;
    }

    List<Planting> in(int bed, int year) {
        List<Planting> out = new ArrayList<>();
        for (Planting p : plantings) if (p.bed == bed && p.year == year) out.add(p);
        return out;
    }

    List<Planting> season(int year) {
        List<Planting> out = new ArrayList<>();
        for (Planting p : plantings) if (p.year == year) out.add(p);
        return out;
    }

    /** Number of plants that fit, turning the rows whichever way holds more. */
    static int count(Planting p) {
        Crop c = p.c();
        int a = Math.max(1, p.w / c.inRow) * Math.max(1, p.h / c.rowGap);
        int b = Math.max(1, p.h / c.inRow) * Math.max(1, p.w / c.rowGap);
        return Math.max(a, b);
    }

    static float expectedKg(Planting p) {
        return p.c().kgPerM2 * p.w * p.h / 10000f;
    }

    GregorianCalendar date(int year, int week) {
        GregorianCalendar g = new GregorianCalendar(year, frostMonth - 1, frostDay, 12, 0);
        g.add(Calendar.DAY_OF_MONTH, week * 7);
        return g;
    }

    String dateText(int year, int week) {
        return new SimpleDateFormat("d MMM", Locale.UK).format(date(year, week).getTime());
    }

    /** The season worth planning now: once this one is nearly over, move to the next. */
    int currentSeason(GregorianCalendar today) {
        int y = today.get(Calendar.YEAR) - 1;
        while (date(y, 26).before(today)) y++;
        return y;
    }

    int weekOf(int year, GregorianCalendar day) {
        long ms = day.getTimeInMillis() - date(year, 0).getTimeInMillis();
        return (int) Math.floor(ms / (7 * 86400000.0));
    }

    static boolean touches(Planting a, Planting b, int gap) {
        return a.x < b.x + b.w + gap && b.x < a.x + a.w + gap
                && a.y < b.y + b.h + gap && b.y < a.y + a.h + gap;
    }

    static boolean sameTime(Planting a, Planting b) {
        return a.start() < b.finish() && b.start() < a.finish();
    }

    /** First other planting that wants the same soil at the same time. */
    Planting clash(Planting p) {
        for (Planting q : in(p.bed, p.year)) {
            if (q != p && touches(p, q, 0) && sameTime(p, q)) return q;
        }
        return null;
    }

    /** Delays p until the soil is free. Returns false if that is too late for the crop. */
    boolean fitAfter(Planting p) {
        int old = p.shift;
        for (int i = 0; i < 20; i++) {
            Planting q = clash(p);
            if (q == null) return true;
            p.shift = q.finish() - p.c().out;
            if (p.shift > p.c().maxLate || p.finish() > LAST_WEEK) break;
        }
        p.shift = old;
        return false;
    }

    private static boolean rotates(String family) {
        return !family.equals(Crop.SALAD) && !family.equals(Crop.OTHER);
    }

    List<Note> notes(int bed, int year) {
        List<Note> out = new ArrayList<>();
        List<Planting> now = in(bed, year);
        for (int i = 0; i < now.size(); i++) {
            Planting a = now.get(i);
            Planting c = null;
            for (int j = i + 1; j < now.size(); j++) {
                Planting b = now.get(j);
                if (touches(a, b, 0) && sameTime(a, b)) {
                    c = b;
                    out.add(note(false, a.c().name + " and " + b.c().name.toLowerCase(Locale.UK)
                            + " want the same soil at the same time.", a, b));
                }
                String[] pair = Crop.pair(a.crop, b.crop);
                if (pair != null && touches(a, b, 25) && sameTime(a, b)) {
                    out.add(note(pair[2].equals("+"), a.c().name + " beside " + b.c().name.toLowerCase(Locale.UK)
                            + ": " + pair[3] + ".", a, b));
                }
            }
            if (rotates(a.c().family)) {
                for (int back = 1; back <= 2; back++) {
                    Planting hit = null;
                    for (Planting q : in(bed, year - back)) {
                        if (q.c().family.equals(a.c().family) && touches(a, q, 0)) hit = q;
                    }
                    if (hit != null) {
                        out.add(note(false, "Rotation: " + a.c().name.toLowerCase(Locale.UK) + " follows "
                                + hit.c().name.toLowerCase(Locale.UK) + " (" + a.c().family.toLowerCase(Locale.UK)
                                + ") from " + (year - back) + " in the same spot.", a, hit));
                        break;
                    }
                }
            }
        }
        return out;
    }

    private static Note note(boolean good, String text, Planting a, Planting b) {
        Note n = new Note();
        n.good = good;
        n.text = text;
        n.a = a;
        n.b = b;
        return n;
    }

    List<Job> jobs(int year) {
        List<Job> out = new ArrayList<>();
        for (Planting p : season(year)) {
            Crop c = p.c();
            Bed b = bed(p.bed);
            String where = b == null ? "" : " in " + b.name;
            String name = c.name.toLowerCase(Locale.UK);
            int n = count(p);
            if (c.indoors != Crop.NONE) {
                out.add(job(p, Job.SOW, c.indoors + p.shift, "Sow " + name + " under cover (" + n + " plants)"));
                out.add(job(p, Job.PLANT, p.start(), "Plant out " + n + " " + name + where));
            } else {
                out.add(job(p, Job.PLANT, p.start(), "Sow or plant " + name + where + " (" + n + ")"));
            }
            out.add(job(p, Job.PICK, c.pick + p.shift, "Start harvesting " + name + where));
            out.add(job(p, Job.CLEAR, p.finish(), "Clear " + name + where));
        }
        Collections.sort(out, new Comparator<Job>() {
            @Override
            public int compare(Job a, Job b) {
                return a.week != b.week ? Integer.compare(a.week, b.week) : a.text.compareTo(b.text);
            }
        });
        return out;
    }

    private static Job job(Planting p, int type, int week, String text) {
        Job j = new Job();
        j.p = p;
        j.type = type;
        j.week = week;
        j.text = text;
        return j;
    }

    /**
     * Copies last season's layout into {@code year}, each bed taking the previous bed's crops
     * (classic rotation). Returns the number of blocks copied.
     */
    int rotateFrom(int year) {
        int made = 0;
        int n = beds.size();
        for (int i = 0; i < n; i++) {
            Bed from = beds.get(i), to = beds.get((i + 1) % n);
            for (Planting p : in(from.id, year - 1)) {
                int x = p.x * to.w / from.w, y = p.y * to.h / from.h;
                int w = Math.max(10, p.w * to.w / from.w / 10 * 10);
                int h = Math.max(10, p.h * to.h / from.h / 10 * 10);
                x = Math.max(0, Math.min(to.w - w, x / 10 * 10));
                y = Math.max(0, Math.min(to.h - h, y / 10 * 10));
                Planting q = add(to, year, p.crop, x, y, w, h);
                q.shift = p.shift;
                made++;
            }
        }
        return made;
    }
}
