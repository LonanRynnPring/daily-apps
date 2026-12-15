package com.dailyapps.boxpress;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** Fits pieces onto paper (tiling large ones) and writes a true-size PDF. */
public final class Sheets {
    public static final String[] PAPER_NAMES = {"A4", "US Letter", "A3"};
    private static final float[][] PAPER_MM = {{210, 297}, {215.9f, 279.4f}, {297, 420}};
    private static final float MARGIN = 8, FOOT = 10, OVERLAP = 10;

    public static final class Page {
        Piece piece;
        boolean turned;
        int col, row, cols, rows;
    }

    private Sheets() {
    }

    public static float pageW(int paper) {
        return PAPER_MM[Math.floorMod(paper, 3)][0];
    }

    public static float pageH(int paper) {
        return PAPER_MM[Math.floorMod(paper, 3)][1];
    }

    private static int count(float size, float room) {
        if (size <= room) return 1;
        return (int) Math.ceil((size - OVERLAP) / (room - OVERLAP));
    }

    public static List<Page> plan(List<Piece> pieces, int paper) {
        List<Page> pages = new ArrayList<>();
        float aw = pageW(paper) - 2 * MARGIN, ah = pageH(paper) - 2 * MARGIN - FOOT;
        for (Piece piece : pieces) {
            float[] b = piece.bounds();
            float w = b[2] - b[0], h = b[3] - b[1];
            int c1 = count(w, aw), r1 = count(h, ah);
            int c2 = count(h, aw), r2 = count(w, ah);
            boolean turned = c2 * r2 < c1 * r1;
            int cols = turned ? c2 : c1, rows = turned ? r2 : r1;
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    Page p = new Page();
                    p.piece = piece;
                    p.turned = turned;
                    p.col = c;
                    p.row = r;
                    p.cols = cols;
                    p.rows = rows;
                    pages.add(p);
                }
            }
        }
        return pages;
    }

    public static boolean onePageEach(List<Piece> pieces, int paper) {
        return plan(pieces, paper).size() == pieces.size();
    }

    /** Cut lines solid, fold lines dashed. unit is the size of 1 mm-ish line in canvas units. */
    public static void lines(Canvas c, Piece piece, Paint paint, float width, int colour) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(colour);
        for (float[] l : piece.cutLines()) c.drawLine(l[0], l[1], l[2], l[3], paint);
        paint.setStrokeWidth(width * 0.8f);
        paint.setPathEffect(new DashPathEffect(new float[]{2.4f, 1.6f}, 0));
        android.graphics.Path folds = new android.graphics.Path();
        for (Panel p : piece.panels) {
            if (p.parent == null) continue;
            folds.moveTo(p.ax, p.ay);
            folds.lineTo(p.bx, p.by);
        }
        c.drawPath(folds, paint);
        paint.setPathEffect(null);
    }

    public static void writePdf(OutputStream out, BoxSpec spec, List<Piece> pieces,
                                int paper, boolean colour) throws IOException {
        float pt = 72f / 25.4f;
        List<Page> pages = plan(pieces, paper);
        PdfDocument doc = new PdfDocument();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        try {
            float pw = pageW(paper), ph = pageH(paper);
            float aw = pw - 2 * MARGIN, ah = ph - 2 * MARGIN - FOOT;
            for (int i = 0; i < pages.size(); i++) {
                Page page = pages.get(i);
                PdfDocument.Page sheet = doc.startPage(new PdfDocument.PageInfo.Builder(
                        Math.round(pw * pt), Math.round(ph * pt), i + 1).create());
                Canvas c = sheet.getCanvas();
                c.scale(pt, pt);
                float[] b = page.piece.bounds();
                float w = b[2] - b[0], h = b[3] - b[1];
                float dw = page.turned ? h : w, dh = page.turned ? w : h;
                // Centre single pages; tiled pieces start at the top left.
                float startX = page.cols == 1 ? MARGIN + (aw - dw) / 2 : MARGIN;
                float startY = page.rows == 1 ? MARGIN + (ah - dh) / 2 : MARGIN;
                c.save();
                c.clipRect(MARGIN - 0.5f, MARGIN - 0.5f, pw - MARGIN + 0.5f, MARGIN + ah + 0.5f);
                c.translate(startX - page.col * (aw - OVERLAP), startY - page.row * (ah - OVERLAP));
                if (page.turned) {
                    c.translate(h, 0);
                    c.rotate(90);
                }
                c.translate(-b[0], -b[1]);
                if (colour) {
                    for (Panel p : page.piece.panels) Art.decorate(c, p, spec, paint);
                }
                lines(c, page.piece, paint, 0.3f, 0xFF000000);
                c.restore();
                if (page.cols * page.rows > 1) marks(c, paint, pw, ah);
                footer(c, paint, page, i + 1, pages.size(), ph);
                doc.finishPage(sheet);
            }
            doc.writeTo(out);
        } finally {
            doc.close();
        }
    }

    /** Alignment crosses in the overlap strips of tiled pages. */
    private static void marks(Canvas c, Paint paint, float pw, float ah) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(0.2f);
        paint.setColor(0xFF777777);
        float[][] at = {
                {MARGIN + OVERLAP / 2, MARGIN + OVERLAP / 2},
                {pw - MARGIN - OVERLAP / 2, MARGIN + OVERLAP / 2},
                {MARGIN + OVERLAP / 2, MARGIN + ah - OVERLAP / 2},
                {pw - MARGIN - OVERLAP / 2, MARGIN + ah - OVERLAP / 2}};
        for (float[] m : at) {
            c.drawLine(m[0] - 3, m[1], m[0] + 3, m[1], paint);
            c.drawLine(m[0], m[1] - 3, m[0], m[1] + 3, paint);
            c.drawCircle(m[0], m[1], 1.5f, paint);
        }
    }

    private static void footer(Canvas c, Paint paint, Page page, int n, int total, float ph) {
        float y = ph - MARGIN - 3;
        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(0xFF000000);
        paint.setStrokeWidth(0.4f);
        c.drawLine(MARGIN, y, MARGIN + 50, y, paint);
        c.drawLine(MARGIN, y - 2, MARGIN, y + 2, paint);
        c.drawLine(MARGIN + 50, y - 2, MARGIN + 50, y + 2, paint);
        String text = "= 50 mm (print at 100%)   Solid: cut  Dashed: fold   "
                + page.piece.name + "  page " + n + "/" + total;
        if (page.cols * page.rows > 1) {
            text += "  row " + (page.row + 1) + " col " + (page.col + 1) + ", overlap 10 mm";
        }
        paint.setFlags(Paint.ANTI_ALIAS_FLAG | Paint.LINEAR_TEXT_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTextSize(100);
        c.save();
        c.translate(MARGIN + 53, y + 1);
        c.scale(0.028f, 0.028f);
        c.drawText(text, 0, 0, paint);
        c.restore();
    }
}
