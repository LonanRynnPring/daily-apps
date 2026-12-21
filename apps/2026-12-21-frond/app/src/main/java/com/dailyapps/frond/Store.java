package com.dailyapps.frond;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.util.ArrayList;

public class Store {
    private final SharedPreferences sp;
    private final File dir;

    public Store(Context c) {
        sp = c.getSharedPreferences("frond", Context.MODE_PRIVATE);
        dir = c.getFilesDir();
    }

    public void saveCurrent(Design d) {
        sp.edit().putString("cur", d.toCode()).apply();
    }

    public Design loadCurrent() {
        return Design.fromCode(sp.getString("cur", null));
    }

    public File thumb(long id) {
        return new File(dir, "t" + id + ".png");
    }

    public ArrayList<Design> list() {
        ArrayList<Design> out = new ArrayList<>();
        String s = sp.getString("lib", "");
        if (s.length() == 0) return out;
        for (String line : s.split("\n")) {
            Design d = Design.fromCode(line);
            if (d != null) out.add(d);
        }
        return out;
    }

    private void write(ArrayList<Design> l) {
        StringBuilder b = new StringBuilder();
        for (Design d : l) {
            if (b.length() > 0) b.append('\n');
            b.append(d.toCode());
        }
        sp.edit().putString("lib", b.toString()).apply();
    }

    /** Replaces the entry with the same id or inserts at the top. */
    public void put(Design d) {
        ArrayList<Design> l = list();
        boolean found = false;
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).id == d.id) {
                l.set(i, d.copy());
                found = true;
                break;
            }
        }
        if (!found) l.add(0, d.copy());
        write(l);
    }

    public boolean has(long id) {
        for (Design d : list()) if (d.id == id) return true;
        return false;
    }

    public void delete(long id) {
        ArrayList<Design> l = list();
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).id == id) {
                l.remove(i);
                break;
            }
        }
        write(l);
        File t = thumb(id);
        if (t.exists()) t.delete();
    }
}
