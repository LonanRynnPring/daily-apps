package com.dailyapps.mandalapad;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Arrays;
import java.util.Comparator;

public class Store {
    public static void write(File f, Doc d) {
        try {
            FileOutputStream os = new FileOutputStream(f);
            os.write(d.serialize().getBytes("UTF-8"));
            os.close();
        } catch (Exception e) {
            // best effort
        }
    }

    public static Doc read(File f) {
        try {
            FileInputStream is = new FileInputStream(f);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = is.read(buf)) > 0) bo.write(buf, 0, r);
            is.close();
            return Doc.parse(new String(bo.toByteArray(), "UTF-8"));
        } catch (Exception e) {
            return new Doc();
        }
    }

    public static File current(Context c) {
        return new File(c.getFilesDir(), "current.txt");
    }

    public static File saveNew(Context c, Doc d) {
        File f = new File(c.getFilesDir(), "d_" + System.currentTimeMillis() + ".txt");
        write(f, d);
        return f;
    }

    public static File[] list(Context c) {
        File[] fs = c.getFilesDir().listFiles();
        if (fs == null) return new File[0];
        int cnt = 0;
        for (File f : fs) if (f.getName().startsWith("d_")) cnt++;
        File[] out = new File[cnt];
        int j = 0;
        for (File f : fs) if (f.getName().startsWith("d_")) out[j++] = f;
        Arrays.sort(out, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return b.getName().compareTo(a.getName());
            }
        });
        return out;
    }
}
