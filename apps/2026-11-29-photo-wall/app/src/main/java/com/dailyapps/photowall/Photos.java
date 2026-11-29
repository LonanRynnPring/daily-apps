package com.dailyapps.photowall;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.LruCache;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Copies picked photos into the app (downscaled, upright) so walls keep working
 * even if the original is moved, and keeps decoded bitmaps in a memory cache.
 */
public final class Photos {
    private Photos() {}

    private static LruCache<String, Bitmap> cache;

    private static LruCache<String, Bitmap> cache() {
        if (cache == null) {
            int kb = (int) Math.min(Integer.MAX_VALUE, Runtime.getRuntime().maxMemory() / 1024 / 4);
            cache = new LruCache<String, Bitmap>(kb) {
                @Override
                protected int sizeOf(String key, Bitmap b) { return Math.max(1, b.getByteCount() / 1024); }
            };
        }
        return cache;
    }

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "photos");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File thumbDir(Context c) {
        File d = new File(c.getFilesDir(), "thumbs");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static Bitmap get(Context c, String name) {
        if (name == null || name.isEmpty()) return null;
        Bitmap b = cache().get(name);
        if (b != null) return b;
        File f = new File(dir(c), name);
        if (!f.exists()) return null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            b = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        } catch (Throwable t) {
            b = null;
        }
        if (b != null) cache().put(name, b);
        return b;
    }

    /** Imports an image from a content Uri. Returns the stored file name. */
    public static String importUri(Context c, Uri uri, int maxDim) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        InputStream in = c.getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("Can't open the photo");
        try { BitmapFactory.decodeStream(in, null, bounds); } finally { in.close(); }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new Exception("Not a photo this phone can read");

        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        in = c.getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("Can't open the photo");
        Bitmap b;
        try { b = BitmapFactory.decodeStream(in, null, o); } finally { in.close(); }
        if (b == null) throw new Exception("Couldn't read the photo");

        int orientation = ExifInterface.ORIENTATION_NORMAL;
        try {
            InputStream ein = c.getContentResolver().openInputStream(uri);
            if (ein != null) {
                try {
                    ExifInterface exif = new ExifInterface(ein);
                    orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                } finally {
                    ein.close();
                }
            }
        } catch (Exception ignored) {
        }

        Matrix m = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90: m.postRotate(90); break;
            case ExifInterface.ORIENTATION_ROTATE_180: m.postRotate(180); break;
            case ExifInterface.ORIENTATION_ROTATE_270: m.postRotate(270); break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: m.postScale(-1, 1); break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL: m.postScale(1, -1); break;
            case ExifInterface.ORIENTATION_TRANSPOSE: m.postRotate(90); m.postScale(-1, 1); break;
            case ExifInterface.ORIENTATION_TRANSVERSE: m.postRotate(270); m.postScale(-1, 1); break;
            default: break;
        }
        float scale = Math.min(1f, maxDim / (float) Math.max(b.getWidth(), b.getHeight()));
        if (scale < 1f) m.postScale(scale, scale);
        if (!m.isIdentity()) {
            Bitmap r = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
            if (r != b) b.recycle();
            b = r;
        }
        String name = UUID.randomUUID().toString() + ".jpg";
        FileOutputStream out = new FileOutputStream(new File(dir(c), name));
        try {
            b.compress(Bitmap.CompressFormat.JPEG, 90, out);
        } finally {
            out.close();
        }
        cache().put(name, b);
        return name;
    }

    /** Deletes photo files and thumbnails no wall uses any more. */
    public static void cleanUp(Context c, List<Wall> walls) {
        Set<String> used = new HashSet<>();
        Set<String> ids = new HashSet<>();
        for (Wall w : walls) {
            ids.add(w.id + ".png");
            if (!w.bgPhoto.isEmpty()) used.add(w.bgPhoto);
            for (Item it : w.items) if (!it.photo.isEmpty()) used.add(it.photo);
        }
        File[] files = dir(c).listFiles();
        if (files != null) for (File f : files) if (!used.contains(f.getName())) f.delete();
        File[] thumbs = thumbDir(c).listFiles();
        if (thumbs != null) for (File f : thumbs) if (!ids.contains(f.getName())) f.delete();
    }

    public static Bitmap loadThumb(Context c, Wall w) {
        File f = new File(thumbDir(c), w.id + ".png");
        if (!f.exists()) return null;
        try {
            return BitmapFactory.decodeFile(f.getAbsolutePath());
        } catch (Throwable t) {
            return null;
        }
    }

    public static void saveThumb(Context c, Wall w, Bitmap b) {
        try {
            FileOutputStream out = new FileOutputStream(new File(thumbDir(c), w.id + ".png"));
            try {
                b.compress(Bitmap.CompressFormat.PNG, 100, out);
            } finally {
                out.close();
            }
        } catch (Exception ignored) {
        }
    }
}
