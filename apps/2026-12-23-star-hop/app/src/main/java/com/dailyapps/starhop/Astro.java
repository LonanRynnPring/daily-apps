package com.dailyapps.starhop;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

/** Low-precision positional astronomy: Sun, Moon, planets, a bright-star catalogue and event searches. */
final class Astro {
    private Astro() {}

    static final double RAD = Math.PI / 180.0;
    static final int SUN = 0, MOON = 1, MERCURY = 2, VENUS = 3, MARS = 4, JUPITER = 5, SATURN = 6, URANUS = 7, NEPTUNE = 8;
    static final String[] BODY_NAMES = {"Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn", "Uranus", "Neptune"};
    static final int[] BODY_COLORS = {0xFFFFD54F, 0xFFEFEFE6, 0xFFBDB6A8, 0xFFFFF3C4, 0xFFFF7043, 0xFFF5DEB3, 0xFFE6CE8B, 0xFF9AE6EA, 0xFF6A8CFF};

    static final int KIND_BODY = 0, KIND_STAR = 1, KIND_DEEP = 2;

    /** A thing in the sky. For stars and deep-sky objects ra/dec are J2000 degrees. */
    static final class Obj {
        final String name;
        final int kind;
        final int id;
        final double ra, dec, mag;
        final char cls;
        final String type;

        Obj(String name, int kind, int id, double ra, double dec, double mag, char cls, String type) {
            this.name = name;
            this.kind = kind;
            this.id = id;
            this.ra = ra;
            this.dec = dec;
            this.mag = mag;
            this.cls = cls;
            this.type = type;
        }
    }

    static final class Eq {
        double ra, dec, mag, dist, illum, lon, sunLon;
        boolean waxing;
    }

    static final class Constellation {
        String name;
        int[][] chains;
    }

    static final Obj[] BODIES = new Obj[9];
    static final List<Obj> STARS = new ArrayList<Obj>();
    static final List<Obj> DEEP = new ArrayList<Obj>();
    static final List<Constellation> CONSTELLATIONS = new ArrayList<Constellation>();

    // ---------------------------------------------------------------- catalogue

    private static final String STAR_DATA =
            "Sirius,6.752,-16.716,-1.46,b;Canopus,6.399,-52.696,-0.74,w;Arcturus,14.261,19.182,-0.05,o;"
            + "Rigil Kent,14.660,-60.835,-0.01,y;Vega,18.616,38.784,0.03,b;Capella,5.278,45.998,0.08,y;"
            + "Rigel,5.242,-8.202,0.13,b;Procyon,7.655,5.225,0.34,w;Achernar,1.629,-57.237,0.46,b;"
            + "Betelgeuse,5.919,7.407,0.5,r;Hadar,14.064,-60.373,0.61,b;Altair,19.846,8.868,0.76,w;"
            + "Acrux,12.443,-63.099,0.76,b;Aldebaran,4.599,16.509,0.86,o;Antares,16.490,-26.432,0.96,r;"
            + "Spica,13.420,-11.161,0.97,b;Pollux,7.755,28.026,1.14,o;Fomalhaut,22.961,-29.622,1.16,w;"
            + "Deneb,20.690,45.280,1.25,w;Mimosa,12.795,-59.689,1.25,b;Regulus,10.140,11.967,1.35,b;"
            + "Adhara,6.977,-28.972,1.50,b;Castor,7.577,31.888,1.58,w;Gacrux,12.519,-57.113,1.64,r;"
            + "Shaula,17.560,-37.104,1.62,b;Bellatrix,5.419,6.350,1.64,b;Elnath,5.438,28.608,1.65,b;"
            + "Miaplacidus,9.220,-69.717,1.68,w;Alnilam,5.604,-1.202,1.69,b;Alnitak,5.679,-1.943,1.74,b;"
            + "Alioth,12.900,55.960,1.76,w;Mirfak,3.405,49.861,1.79,y;Dubhe,11.062,61.751,1.79,o;"
            + "Alkaid,13.792,49.313,1.86,b;Mintaka,5.533,-0.299,2.23,b;Saiph,5.796,-9.670,2.06,b;"
            + "Polaris,2.530,89.264,1.98,y;Mizar,13.399,54.925,2.04,w;Merak,11.031,56.382,2.37,w;"
            + "Phecda,11.897,53.695,2.44,w;Megrez,12.257,57.033,3.31,w;Hamal,2.119,23.462,2.00,o;"
            + "Algol,3.136,40.956,2.1,b;Diphda,0.726,-17.987,2.04,o;Schedar,0.675,56.537,2.24,o;"
            + "Caph,0.153,59.150,2.27,y;Navi,0.945,60.717,2.47,b;Ruchbah,1.430,60.235,2.68,w;"
            + "Segin,1.907,63.670,3.37,b;Alpheratz,0.140,29.091,2.06,b;Mirach,1.162,35.621,2.05,r;"
            + "Almach,2.065,42.330,2.1,o;Enif,21.736,9.875,2.39,o;Markab,23.079,15.205,2.49,w;"
            + "Scheat,23.063,28.083,2.42,r;Algenib,0.220,15.184,2.83,b;Sadr,20.370,40.257,2.23,y;"
            + "Albireo,19.512,27.960,3.18,o;Gienah Cyg,20.770,33.970,2.48,o;Delta Cyg,19.750,45.131,2.87,b;"
            + "Kochab,14.845,74.156,2.08,o;Pherkad,15.345,71.834,3.0,w;Yildun,17.537,86.586,4.35,w;"
            + "Eps UMi,16.766,82.037,4.2,y;Zeta UMi,15.734,77.795,4.3,w;Eta UMi,16.292,75.755,4.9,w;"
            + "Eltanin,17.943,51.489,2.23,o;Rastaban,17.507,52.301,2.79,y;Rasalhague,17.582,12.560,2.08,w;"
            + "Kaus Australis,18.403,-34.385,1.85,b;Kaus Media,18.350,-29.828,2.70,o;"
            + "Kaus Borealis,18.466,-25.422,2.81,o;Nunki,18.921,-26.297,2.05,b;Ascella,19.043,-29.880,2.6,w;"
            + "Tau Sgr,19.116,-27.670,3.3,o;Alnasl,18.097,-30.424,2.98,o;Sargas,17.622,-42.998,1.87,y;"
            + "Eps Sco,16.836,-34.293,2.3,o;Mu Sco,16.864,-38.047,3.0,b;Eta Sco,17.203,-43.239,3.3,w;"
            + "Kappa Sco,17.708,-39.030,2.4,b;Dschubba,16.006,-22.622,2.3,b;Graffias,16.090,-19.805,2.62,b;"
            + "Atria,16.811,-69.028,1.92,o;Alphard,9.460,-8.659,1.98,o;Denebola,11.818,14.572,2.14,w;"
            + "Algieba,10.333,19.842,2.28,o;Zosma,11.235,20.524,2.56,w;Chertan,11.237,15.430,3.3,w;"
            + "Wezen,7.140,-26.393,1.84,y;Aludra,7.402,-29.303,2.45,b;Mirzam,6.378,-17.956,1.98,b;"
            + "Alhena,6.629,16.399,1.93,w;Wasat,7.335,21.982,3.5,w;Mebsuta,6.732,25.131,3.0,y;"
            + "Tejat,6.383,22.514,2.9,r;Menkalinan,5.992,44.947,1.9,w;Theta Aur,5.995,37.213,2.6,w;"
            + "Iota Aur,4.950,33.166,2.7,o;Alphecca,15.578,26.715,2.23,w;Zubenelgenubi,14.848,-16.042,2.75,w;"
            + "Zubeneschamali,15.283,-9.383,2.61,b;Vindemiatrix,13.036,10.959,2.83,y;Porrima,12.694,-1.449,2.7,w;"
            + "Izar,14.750,27.074,2.7,o;Seginus,14.535,38.308,3.0,w;Nekkar,15.032,40.391,3.5,y;"
            + "Menkent,14.111,-36.370,2.06,o;Naos,8.060,-40.003,2.25,b;Avior,8.375,-59.509,1.86,o;"
            + "Suhail,9.133,-43.433,2.21,r;Aspidiske,9.285,-59.275,2.21,w;Alsephina,8.745,-54.709,1.96,w;"
            + "Regor,8.159,-47.337,1.78,b;Markeb,9.368,-55.011,2.5,b;Peacock,20.427,-56.735,1.94,b;"
            + "Alnair,22.137,-46.961,1.74,b;Ankaa,0.438,-42.306,2.39,o;Zeta Tau,5.627,21.143,3.0,b;"
            + "Delta Cru,12.252,-58.749,2.8,b;Meissa,5.585,9.934,3.5,b;Sheliak,18.835,33.363,3.52,w;"
            + "Sulafat,18.982,32.690,3.25,b;Tarazed,19.771,10.613,2.72,o;Alshain,19.922,6.407,3.71,y;"
            + "Sheratan,1.911,20.808,2.64,w;Mesarthim,1.892,19.294,3.9,w;Atik,3.902,31.884,2.9,b;"
            + "Menkar,3.038,4.090,2.5,r;Gomeisa,7.452,8.289,2.9,b;Gienah Crv,12.263,-17.542,2.6,b;"
            + "Algorab,12.498,-16.516,2.95,w;Kraz,12.573,-23.397,2.65,o;Minkar,12.169,-22.620,3.0,r;"
            + "Alderamin,21.310,62.586,2.45,w;Alfirk,21.478,70.561,3.2,b;Errai,23.655,77.633,3.2,o;"
            + "Deneb Algedi,21.784,-16.127,2.9,w;Dabih,20.350,-14.781,3.1,y;Sadalsuud,21.526,-5.571,2.9,y;"
            + "Sadalmelik,22.096,-0.320,3.0,y;Kornephoros,16.503,21.490,2.8,y;Ras Algethi,17.244,14.390,3.1,r";

    private static final String DEEP_DATA =
            "Pleiades,3.790,24.10,1.6,Open cluster;Andromeda Galaxy,0.712,41.27,3.4,Galaxy;"
            + "Orion Nebula,5.588,-5.39,4.0,Nebula;Beehive Cluster,8.668,19.98,3.7,Open cluster;"
            + "Double Cluster,2.34,57.13,4.3,Open clusters;Hercules Cluster,16.695,36.46,5.8,Globular cluster;"
            + "Omega Centauri,13.447,-47.48,3.9,Globular cluster;Large Magellanic Cloud,5.39,-69.75,0.9,Galaxy;"
            + "Small Magellanic Cloud,0.877,-72.80,2.7,Galaxy;Carina Nebula,10.75,-59.87,1.0,Nebula;"
            + "Galactic Centre,17.761,-29.01,4.5,Milky Way core";

    private static final String CONST_DATA =
            "Ursa Major=Dubhe>Merak>Phecda>Megrez>Dubhe/Megrez>Alioth>Mizar>Alkaid;"
            + "Ursa Minor=Polaris>Yildun>Eps UMi>Zeta UMi>Eta UMi>Pherkad>Kochab>Zeta UMi;"
            + "Cassiopeia=Caph>Schedar>Navi>Ruchbah>Segin;"
            + "Orion=Meissa>Betelgeuse>Alnitak>Alnilam>Mintaka>Bellatrix>Meissa/Alnitak>Saiph/Mintaka>Rigel;"
            + "Taurus=Zeta Tau>Aldebaran>Elnath;"
            + "Gemini=Castor>Pollux/Castor>Mebsuta>Tejat/Pollux>Wasat>Alhena;"
            + "Canis Major=Mirzam>Sirius>Wezen>Adhara/Wezen>Aludra;"
            + "Canis Minor=Gomeisa>Procyon;"
            + "Auriga=Capella>Menkalinan>Theta Aur>Elnath>Iota Aur>Capella;"
            + "Leo=Regulus>Algieba>Zosma>Denebola>Chertan>Regulus/Chertan>Zosma;"
            + "Virgo=Spica>Porrima>Vindemiatrix;"
            + "Bootes=Arcturus>Izar>Seginus>Nekkar;"
            + "Scorpius=Graffias>Dschubba>Antares>Eps Sco>Mu Sco>Eta Sco>Sargas>Kappa Sco>Shaula;"
            + "Sagittarius=Alnasl>Kaus Australis>Ascella>Tau Sgr>Nunki>Kaus Borealis>Kaus Media>Alnasl;"
            + "Lyra=Vega>Sheliak>Sulafat>Vega;"
            + "Cygnus=Deneb>Sadr>Albireo/Gienah Cyg>Sadr>Delta Cyg;"
            + "Aquila=Tarazed>Altair>Alshain;"
            + "Pegasus=Alpheratz>Scheat>Markab>Algenib>Alpheratz;"
            + "Andromeda=Alpheratz>Mirach>Almach;"
            + "Perseus=Mirfak>Algol/Mirfak>Atik;"
            + "Aries=Hamal>Sheratan>Mesarthim;"
            + "Crux=Acrux>Gacrux/Mimosa>Delta Cru;"
            + "Centaurus=Rigil Kent>Hadar>Menkent;"
            + "Carina=Canopus>Miaplacidus/Avior>Aspidiske;"
            + "Vela=Regor>Suhail>Markeb>Alsephina>Regor;"
            + "Draco=Eltanin>Rastaban;"
            + "Corvus=Gienah Crv>Algorab>Kraz>Minkar>Gienah Crv;"
            + "Libra=Zubenelgenubi>Zubeneschamali;"
            + "Capricornus=Dabih>Deneb Algedi;"
            + "Aquarius=Sadalsuud>Sadalmelik;"
            + "Cepheus=Alderamin>Alfirk>Errai";

    static {
        for (int i = 0; i < 9; i++) {
            String type = i == SUN ? "Star" : (i == MOON ? "Moon" : "Planet");
            BODIES[i] = new Obj(BODY_NAMES[i], KIND_BODY, i, 0, 0, 0, 'w', type);
        }
        HashMap<String, Integer> byName = new HashMap<String, Integer>();
        for (String rec : STAR_DATA.split(";")) {
            String[] f = rec.split(",");
            double ra = Double.parseDouble(f[1]) * 15.0;
            STARS.add(new Obj(f[0], KIND_STAR, STARS.size(), ra, Double.parseDouble(f[2]),
                    Double.parseDouble(f[3]), f[4].charAt(0), "Star"));
            byName.put(f[0], STARS.size() - 1);
        }
        for (String rec : DEEP_DATA.split(";")) {
            String[] f = rec.split(",");
            DEEP.add(new Obj(f[0], KIND_DEEP, DEEP.size(), Double.parseDouble(f[1]) * 15.0,
                    Double.parseDouble(f[2]), Double.parseDouble(f[3]), 'w', f[4]));
        }
        for (String rec : CONST_DATA.split(";")) {
            String[] nm = rec.split("=");
            Constellation c = new Constellation();
            c.name = nm[0];
            String[] chains = nm[1].split("/");
            List<int[]> list = new ArrayList<int[]>();
            for (String ch : chains) {
                String[] stars = ch.split(">");
                int[] idx = new int[stars.length];
                boolean ok = true;
                for (int k = 0; k < stars.length; k++) {
                    Integer v = byName.get(stars[k]);
                    if (v == null) {
                        ok = false;
                        break;
                    }
                    idx[k] = v.intValue();
                }
                if (ok) list.add(idx);
            }
            c.chains = list.toArray(new int[list.size()][]);
            CONSTELLATIONS.add(c);
        }
    }

    static int starColor(char cls) {
        switch (cls) {
            case 'r': return 0xFFFF9A7A;
            case 'o': return 0xFFFFC38A;
            case 'y': return 0xFFFFE9B0;
            case 'b': return 0xFFB3CCFF;
            default: return 0xFFFFFFFF;
        }
    }

    // ---------------------------------------------------------------- basics

    static double norm360(double x) {
        x %= 360.0;
        if (x < 0) x += 360.0;
        return x;
    }

    static double norm180(double x) {
        x = norm360(x);
        return x > 180 ? x - 360 : x;
    }

    private static double sd(double deg) { return Math.sin(deg * RAD); }
    private static double cd(double deg) { return Math.cos(deg * RAD); }
    private static double clamp1(double v) { return Math.max(-1.0, Math.min(1.0, v)); }

    static double jd(long ms) { return ms / 86400000.0 + 2440587.5; }
    static double dayNum(long ms) { return jd(ms) - 2451543.5; }

    private static double solveKepler(double mDeg, double e) {
        double m = mDeg * RAD;
        double ea = m + e * Math.sin(m) * (1.0 + e * Math.cos(m));
        for (int i = 0; i < 15; i++) {
            double de = (ea - e * Math.sin(ea) - m) / (1.0 - e * Math.cos(ea));
            ea -= de;
            if (Math.abs(de) < 1e-10) break;
        }
        return ea;
    }

    /** {lonRad, r, xs, ys, Mdeg, wdeg} - the Sun seen from Earth. */
    private static double[] sunData(double d) {
        double w = 282.9404 + 4.70935E-5 * d;
        double e = 0.016709 - 1.151E-9 * d;
        double m = norm360(356.0470 + 0.9856002585 * d);
        double ea = solveKepler(m, e);
        double xv = Math.cos(ea) - e;
        double yv = Math.sqrt(1 - e * e) * Math.sin(ea);
        double v = Math.atan2(yv, xv);
        double r = Math.hypot(xv, yv);
        double lon = v + w * RAD;
        return new double[]{lon, r, r * Math.cos(lon), r * Math.sin(lon), m, w};
    }

    private static void eqFrom(double x, double y, double z, double ecl, Eq q) {
        double ye = y * Math.cos(ecl) - z * Math.sin(ecl);
        double ze = y * Math.sin(ecl) + z * Math.cos(ecl);
        q.ra = norm360(Math.toDegrees(Math.atan2(ye, x)));
        q.dec = Math.toDegrees(Math.atan2(ze, Math.hypot(x, ye)));
    }

    private static double[] elements(int id, double d) {
        switch (id) {
            case MERCURY:
                return new double[]{48.3313 + 3.24587E-5 * d, 7.0047 + 5.00E-8 * d, 29.1241 + 1.01444E-5 * d,
                        0.387098, 0.205635 + 5.59E-10 * d, 168.6562 + 4.0923344368 * d};
            case VENUS:
                return new double[]{76.6799 + 2.46590E-5 * d, 3.3946 + 2.75E-8 * d, 54.8910 + 1.38374E-5 * d,
                        0.723330, 0.006773 - 1.302E-9 * d, 48.0052 + 1.6021302244 * d};
            case MARS:
                return new double[]{49.5574 + 2.11081E-5 * d, 1.8497 - 1.78E-8 * d, 286.5016 + 2.92961E-5 * d,
                        1.523688, 0.093405 + 2.516E-9 * d, 18.6021 + 0.5240207766 * d};
            case JUPITER:
                return new double[]{100.4542 + 2.76854E-5 * d, 1.3030 - 1.557E-7 * d, 273.8777 + 1.64505E-5 * d,
                        5.20256, 0.048498 + 4.469E-9 * d, 19.8950 + 0.0830853001 * d};
            case SATURN:
                return new double[]{113.6634 + 2.38980E-5 * d, 2.4886 - 1.081E-7 * d, 339.3939 + 2.97661E-5 * d,
                        9.55475, 0.055546 - 9.499E-9 * d, 316.9670 + 0.0334442282 * d};
            case URANUS:
                return new double[]{74.0005 + 1.3978E-5 * d, 0.7733 + 1.9E-8 * d, 96.6612 + 3.0565E-5 * d,
                        19.18171 - 1.55E-8 * d, 0.047318 + 7.45E-9 * d, 142.5905 + 0.011725806 * d};
            default:
                return new double[]{131.7806 + 3.0173E-5 * d, 1.7700 - 2.55E-7 * d, 272.8461 - 6.027E-6 * d,
                        30.05826 + 3.313E-8 * d, 0.008606 + 2.15E-9 * d, 260.2471 + 0.005995147 * d};
        }
    }

    /** Geocentric position of a Sun/Moon/planet. d = days since 2000 Jan 0.0 UT. */
    static Eq body(int id, double d) {
        double[] s = sunData(d);
        double ecl = (23.4393 - 3.563E-7 * d) * RAD;
        Eq q = new Eq();
        q.sunLon = norm360(Math.toDegrees(s[0]));
        if (id == SUN) {
            eqFrom(s[2], s[3], 0, ecl, q);
            q.mag = -26.7;
            q.dist = s[1];
            q.illum = 1;
            q.lon = q.sunLon;
            q.waxing = true;
            return q;
        }
        if (id == MOON) {
            double n = 125.1228 - 0.0529538083 * d;
            double w = 318.0634 + 0.1643573223 * d;
            double m = norm360(115.3654 + 13.0649929509 * d);
            double e = 0.0549, a = 60.2666, inc = 5.1454 * RAD;
            double ea = solveKepler(m, e);
            double xv = a * (Math.cos(ea) - e);
            double yv = a * Math.sqrt(1 - e * e) * Math.sin(ea);
            double v = Math.atan2(yv, xv);
            double r = Math.hypot(xv, yv);
            double nr = n * RAD, vw = v + w * RAD;
            double xh = r * (Math.cos(nr) * Math.cos(vw) - Math.sin(nr) * Math.sin(vw) * Math.cos(inc));
            double yh = r * (Math.sin(nr) * Math.cos(vw) + Math.cos(nr) * Math.sin(vw) * Math.cos(inc));
            double zh = r * Math.sin(vw) * Math.sin(inc);
            double lon = Math.toDegrees(Math.atan2(yh, xh));
            double lat = Math.toDegrees(Math.atan2(zh, Math.hypot(xh, yh)));
            double ms = s[4];
            double ls = s[5] + ms;
            double lm = n + w + m;
            double dd = lm - ls;
            double f = lm - n;
            lon += -1.274 * sd(m - 2 * dd) + 0.658 * sd(2 * dd) - 0.186 * sd(ms) - 0.059 * sd(2 * m - 2 * dd)
                    - 0.057 * sd(m - 2 * dd + ms) + 0.053 * sd(m + 2 * dd) + 0.046 * sd(2 * dd - ms)
                    + 0.041 * sd(m - ms) - 0.035 * sd(dd) - 0.031 * sd(m + ms) - 0.015 * sd(2 * f - 2 * dd)
                    + 0.011 * sd(m - 4 * dd);
            lat += -0.173 * sd(f - 2 * dd) - 0.055 * sd(m - f - 2 * dd) - 0.046 * sd(m + f - 2 * dd)
                    + 0.033 * sd(f + 2 * dd) + 0.017 * sd(2 * m + f);
            r += -0.58 * cd(m - 2 * dd) - 0.46 * cd(2 * dd);
            double cl = cd(lat);
            eqFrom(r * cl * cd(lon), r * cl * sd(lon), r * sd(lat), ecl, q);
            q.dist = r;
            q.lon = norm360(lon);
            double cosEl = clamp1(cd(lat) * cd(lon - q.sunLon));
            q.illum = (1 - cosEl) / 2.0;
            q.waxing = norm360(lon - q.sunLon) < 180.0;
            double inci = 180.0 - Math.toDegrees(Math.acos(cosEl));
            q.mag = -12.74 + 0.026 * inci + 4.0E-9 * Math.pow(inci, 4);
            return q;
        }
        double[] el = elements(id, d);
        double n = el[0], inc = el[1] * RAD, w = el[2], a = el[3], e = el[4], m = norm360(el[5]);
        double ea = solveKepler(m, e);
        double xv = a * (Math.cos(ea) - e);
        double yv = a * Math.sqrt(1 - e * e) * Math.sin(ea);
        double v = Math.atan2(yv, xv);
        double r = Math.hypot(xv, yv);
        double nr = n * RAD, vw = v + w * RAD;
        double xh = r * (Math.cos(nr) * Math.cos(vw) - Math.sin(nr) * Math.sin(vw) * Math.cos(inc));
        double yh = r * (Math.sin(nr) * Math.cos(vw) + Math.cos(nr) * Math.sin(vw) * Math.cos(inc));
        double zh = r * Math.sin(vw) * Math.sin(inc);
        double lonh = Math.toDegrees(Math.atan2(yh, xh));
        double lath = Math.toDegrees(Math.atan2(zh, Math.hypot(xh, yh)));
        if (id == JUPITER || id == SATURN || id == URANUS) {
            double mj = 19.8950 + 0.0830853001 * d;
            double msa = 316.9670 + 0.0334442282 * d;
            double mu = 142.5905 + 0.011725806 * d;
            if (id == JUPITER) {
                lonh += -0.332 * sd(2 * mj - 5 * msa - 67.6) - 0.056 * sd(2 * mj - 2 * msa + 21)
                        + 0.042 * sd(3 * mj - 5 * msa + 21) - 0.036 * sd(mj - 2 * msa) + 0.022 * cd(mj - msa)
                        + 0.023 * sd(2 * mj - 3 * msa + 52) - 0.016 * sd(mj - 5 * msa - 69);
            } else if (id == SATURN) {
                lonh += 0.812 * sd(2 * mj - 5 * msa - 67.6) - 0.229 * cd(2 * mj - 4 * msa - 2)
                        + 0.119 * sd(mj - 2 * msa - 3) + 0.046 * sd(2 * mj - 6 * msa - 69)
                        + 0.014 * sd(mj - 3 * msa + 32);
                lath += -0.020 * cd(2 * mj - 4 * msa - 2) + 0.018 * sd(2 * mj - 6 * msa - 49);
            } else {
                lonh += 0.040 * sd(msa - 2 * mu + 6) + 0.035 * sd(msa - 3 * mu + 33) - 0.015 * sd(mj - mu + 20);
            }
        }
        double cl = cd(lath);
        xh = r * cl * cd(lonh);
        yh = r * cl * sd(lonh);
        zh = r * sd(lath);
        double xg = xh + s[2], yg = yh + s[3], zg = zh;
        double rg = Math.sqrt(xg * xg + yg * yg + zg * zg);
        eqFrom(xg, yg, zg, ecl, q);
        q.dist = rg;
        q.lon = norm360(Math.toDegrees(Math.atan2(yg, xg)));
        double sdist = s[1];
        double fv = Math.toDegrees(Math.acos(clamp1((r * r + rg * rg - sdist * sdist) / (2 * r * rg))));
        q.illum = (1 + cd(fv)) / 2.0;
        double lg = 5 * Math.log10(r * rg);
        switch (id) {
            case MERCURY: q.mag = -0.36 + lg + 0.027 * fv + 2.2E-13 * Math.pow(fv, 6); break;
            case VENUS: q.mag = -4.34 + lg + 0.013 * fv + 4.2E-7 * Math.pow(fv, 3); break;
            case MARS: q.mag = -1.51 + lg + 0.016 * fv; break;
            case JUPITER: q.mag = -9.25 + lg + 0.014 * fv; break;
            case SATURN: q.mag = -9.0 + lg + 0.044 * fv; break;
            case URANUS: q.mag = -7.15 + lg + 0.001 * fv; break;
            default: q.mag = -6.90 + lg + 0.001 * fv; break;
        }
        return q;
    }

    /** {alt, az} in degrees for equatorial coordinates (az from north through east). */
    static double[] altAz(double raDeg, double decDeg, double jdv, double lat, double lon) {
        double gmst = 280.46061837 + 360.98564736629 * (jdv - 2451545.0);
        double ha = (gmst + lon - raDeg) * RAD;
        double dec = decDeg * RAD, la = lat * RAD;
        double sinAlt = Math.sin(dec) * Math.sin(la) + Math.cos(dec) * Math.cos(la) * Math.cos(ha);
        double alt = Math.asin(clamp1(sinAlt));
        double az = Math.atan2(-Math.cos(dec) * Math.sin(ha),
                Math.sin(dec) * Math.cos(la) - Math.cos(dec) * Math.cos(ha) * Math.sin(la));
        return new double[]{Math.toDegrees(alt), norm360(Math.toDegrees(az))};
    }

    /** {ra, dec, mag} of any object at day number d. */
    static double[] eqOf(Obj o, double d) {
        if (o.kind == KIND_BODY) {
            Eq q = body(o.id, d);
            return new double[]{q.ra, q.dec, q.mag};
        }
        double yrs = (d - 1.5) / 365.25;
        double ra = o.ra * RAD;
        double dRa = (3.075 + 1.3362 * Math.sin(ra) * Math.tan(o.dec * RAD)) * 15.0 / 3600.0 * yrs;
        double dDec = 20.04 / 3600.0 * Math.cos(ra) * yrs;
        return new double[]{norm360(o.ra + dRa), o.dec + dDec, o.mag};
    }

    /** {alt, az, mag} from the observer's place. Moon altitude includes parallax. */
    static double[] posOf(Obj o, long ms, double lat, double lon) {
        double jdv = jd(ms);
        double d = jdv - 2451543.5;
        if (o.kind == KIND_BODY) {
            Eq q = body(o.id, d);
            double[] aa = altAz(q.ra, q.dec, jdv, lat, lon);
            if (o.id == MOON) aa[0] -= parallax(q.dist) * Math.cos(aa[0] * RAD);
            return new double[]{aa[0], aa[1], q.mag};
        }
        double[] e = eqOf(o, d);
        double[] aa = altAz(e[0], e[1], jdv, lat, lon);
        return new double[]{aa[0], aa[1], e[2]};
    }

    static double parallax(double distEarthRadii) {
        return Math.toDegrees(Math.asin(clamp1(1.0 / distEarthRadii)));
    }

    static String compass(double az) {
        String[] n = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return n[((int) Math.floor((norm360(az) + 22.5) / 45.0)) % 8];
    }

    static String phaseName(double ph) {
        String[] n = {"New Moon", "Waxing crescent", "First quarter", "Waxing gibbous", "Full Moon",
                "Waning gibbous", "Last quarter", "Waning crescent"};
        return n[((int) Math.floor((norm360(ph) + 22.5) / 45.0)) % 8];
    }

    static double sepDeg(double ra1, double de1, double ra2, double de2) {
        double c = Math.sin(de1 * RAD) * Math.sin(de2 * RAD)
                + Math.cos(de1 * RAD) * Math.cos(de2 * RAD) * Math.cos((ra1 - ra2) * RAD);
        return Math.toDegrees(Math.acos(clamp1(c)));
    }

    // ---------------------------------------------------------------- rise and set

    static final class RS {
        long rise = -1, set = -1, transit = -1;
        double transitAlt = -90;
        boolean always, never;
    }

    static double crossIdx(double[] a, int from, double thr, boolean down) {
        for (int i = Math.max(1, from); i < a.length; i++) {
            if (down) {
                if (a[i - 1] >= thr && a[i] < thr) return i - 1 + (a[i - 1] - thr) / (a[i - 1] - a[i]);
            } else {
                if (a[i - 1] < thr && a[i] >= thr) return i - 1 + (thr - a[i - 1]) / (a[i] - a[i - 1]);
            }
        }
        return -1;
    }

    static long idxToMs(long start, double idx) {
        return start + (long) (idx * 600000.0);
    }

    static RS riseSet(Obj o, long dayStart, double lat, double lon) {
        int n = 145;
        double[] alt = new double[n];
        double thr = (o.kind == KIND_BODY && o.id == SUN) ? -0.833 : -0.57;
        double mx = -90, mn = 90;
        int mi = 0;
        for (int i = 0; i < n; i++) {
            alt[i] = posOf(o, dayStart + i * 600000L, lat, lon)[0];
            if (alt[i] > mx) {
                mx = alt[i];
                mi = i;
            }
            if (alt[i] < mn) mn = alt[i];
        }
        RS r = new RS();
        r.transitAlt = mx;
        if (mi > 0 && mi < n - 1 && mx > thr) r.transit = dayStart + mi * 600000L;
        double ri = crossIdx(alt, 1, thr, false);
        double si = crossIdx(alt, 1, thr, true);
        if (ri >= 0) r.rise = idxToMs(dayStart, ri);
        if (si >= 0) r.set = idxToMs(dayStart, si);
        r.always = mn > thr;
        r.never = mx <= thr;
        return r;
    }

    // ---------------------------------------------------------------- tonight

    static final class BodyNight {
        boolean visible;
        long bestMs, rise = -1, set = -1;
        double bestAlt, bestAz, mag, illum;
        String note = "";
    }

    static final class Night {
        long start;
        long sunset = -1, sunrise = -1, civDusk = -1, civDawn = -1, nauDusk = -1, nauDawn = -1, astDusk = -1, astDawn = -1;
        long moonFreeStart = -1, moonFreeEnd = -1;
        boolean sunAlwaysUp, sunAlwaysDown;
        double moonIllum;
        boolean moonWaxing;
        String moonPhase = "";
        BodyNight[] bodies = new BodyNight[9];
    }

    static Night tonight(long start, double lat, double lon) {
        int n = 145;
        long step = 600000L;
        double[][] alt = new double[9][n];
        for (int i = 0; i < n; i++) {
            long ms = start + i * step;
            double jdv = jd(ms);
            double d = jdv - 2451543.5;
            for (int id = 0; id < 9; id++) {
                Eq q = body(id, d);
                double[] aa = altAz(q.ra, q.dec, jdv, lat, lon);
                double a = aa[0];
                if (id == MOON) a -= parallax(q.dist) * Math.cos(a * RAD);
                alt[id][i] = a;
            }
        }
        double[] sun = alt[0];
        Night nt = new Night();
        nt.start = start;
        double mxs = -90, mns = 90;
        for (int i = 0; i < n; i++) {
            mxs = Math.max(mxs, sun[i]);
            mns = Math.min(mns, sun[i]);
        }
        nt.sunAlwaysUp = mns > -0.833;
        nt.sunAlwaysDown = mxs < -0.833;
        double i1 = crossIdx(sun, 1, -0.833, true);
        if (i1 >= 0) nt.sunset = idxToMs(start, i1);
        double i2 = crossIdx(sun, i1 >= 0 ? (int) Math.floor(i1) + 1 : 1, -0.833, false);
        if (i2 >= 0) nt.sunrise = idxToMs(start, i2);
        double[] thr = {-6, -12, -18};
        long[] dusk = new long[3];
        long[] dawn = new long[3];
        for (int k = 0; k < 3; k++) {
            double a = crossIdx(sun, 1, thr[k], true);
            dusk[k] = a >= 0 ? idxToMs(start, a) : -1;
            double b = crossIdx(sun, a >= 0 ? (int) Math.floor(a) + 1 : 1, thr[k], false);
            dawn[k] = b >= 0 ? idxToMs(start, b) : -1;
        }
        nt.civDusk = dusk[0];
        nt.civDawn = dawn[0];
        nt.nauDusk = dusk[1];
        nt.nauDawn = dawn[1];
        nt.astDusk = dusk[2];
        nt.astDawn = dawn[2];
        // longest stretch that is both astronomically dark and Moon-free
        int bestLen = 0, bestStart = -1, run = 0, runStart = 0;
        for (int i = 0; i < n; i++) {
            boolean ok = sun[i] < -18 && alt[MOON][i] < -0.57;
            if (ok) {
                if (run == 0) runStart = i;
                run++;
                if (run > bestLen) {
                    bestLen = run;
                    bestStart = runStart;
                }
            } else {
                run = 0;
            }
        }
        if (bestLen > 0) {
            nt.moonFreeStart = start + bestStart * step;
            nt.moonFreeEnd = start + (bestStart + bestLen) * step;
        }
        Eq mq = body(MOON, dayNum(start + 12 * 3600000L));
        nt.moonIllum = mq.illum;
        nt.moonWaxing = mq.waxing;
        nt.moonPhase = phaseName(mq.lon - mq.sunLon);
        for (int id = 1; id < 9; id++) {
            BodyNight b = new BodyNight();
            double[] a = alt[id];
            double mx = -90;
            int bi = -1;
            double bestVal = -90;
            for (int i = 0; i < n; i++) {
                mx = Math.max(mx, a[i]);
                if (sun[i] < -5 && a[i] > 2 && a[i] > bestVal) {
                    bestVal = a[i];
                    bi = i;
                }
            }
            double ri = crossIdx(a, 1, -0.57, false);
            double si = crossIdx(a, 1, -0.57, true);
            if (ri >= 0) b.rise = idxToMs(start, ri);
            if (si >= 0) b.set = idxToMs(start, si);
            if (bi >= 0) {
                b.visible = true;
                b.bestMs = start + bi * step;
                double[] p = posOf(BODIES[id], b.bestMs, lat, lon);
                b.bestAlt = p[0];
                b.bestAz = p[1];
                b.mag = p[2];
                b.illum = body(id, dayNum(b.bestMs)).illum;
            } else {
                long mid = start + 12 * 3600000L;
                Eq q = body(id, dayNum(mid));
                b.mag = q.mag;
                b.illum = q.illum;
                if (mx <= 0) b.note = "Below the horizon all night.";
                else b.note = "Only above the horizon in daylight or bright twilight (too close to the Sun).";
            }
            nt.bodies[id] = b;
        }
        return nt;
    }

    // ---------------------------------------------------------------- events

    /** Next principal Moon phases after fromMs: {time, quarterIndex 0 new, 1 first, 2 full, 3 last}. */
    static List<long[]> moonPhases(long fromMs, int count) {
        List<long[]> out = new ArrayList<long[]>();
        long step = 6L * 3600000L;
        long t = fromMs;
        double prev = moonAngle(t);
        while (out.size() < count && t < fromMs + 200L * 86400000L) {
            long t2 = t + step;
            double cur = moonAngle(t2);
            int q0 = (int) (prev / 90.0);
            int q1 = (int) (cur / 90.0);
            if (q1 != q0 && (q0 + 1) % 4 == q1) {
                double target = q1 * 90.0;
                long lo = t, hi = t2;
                for (int k = 0; k < 24; k++) {
                    long mid = (lo + hi) / 2;
                    double diff = norm180(moonAngle(mid) - target);
                    if (diff < 0) lo = mid;
                    else hi = mid;
                }
                out.add(new long[]{hi, q1});
            }
            prev = cur;
            t = t2;
        }
        return out;
    }

    static double moonAngle(long ms) {
        Eq m = body(MOON, dayNum(ms));
        return norm360(m.lon - m.sunLon);
    }

    static double moonIllum(long ms) {
        return body(MOON, dayNum(ms)).illum;
    }

    static final class Approach {
        long ms;
        int a, b;
        double sep;
        boolean evening;
        double sunAlt;
    }

    static List<Approach> approaches(long from, int days, double lat, double lon) {
        int[] ids = {MOON, MERCURY, VENUS, MARS, JUPITER, SATURN};
        int nb = ids.length;
        long step = 2L * 3600000L;
        int n = days * 12 + 1;
        double[][] ra = new double[n][nb];
        double[][] de = new double[n][nb];
        for (int i = 0; i < n; i++) {
            double d = dayNum(from + i * step);
            for (int k = 0; k < nb; k++) {
                Eq q = body(ids[k], d);
                ra[i][k] = q.ra;
                de[i][k] = q.dec;
            }
        }
        List<Approach> out = new ArrayList<Approach>();
        for (int a = 0; a < nb; a++) {
            for (int b = a + 1; b < nb; b++) {
                double thr = a == 0 ? 5.0 : 3.0;
                double[] sep = new double[n];
                for (int i = 0; i < n; i++) sep[i] = sepDeg(ra[i][a], de[i][a], ra[i][b], de[i][b]);
                for (int i = 1; i < n - 1; i++) {
                    if (sep[i] <= sep[i - 1] && sep[i] < sep[i + 1] && sep[i] < thr + 1.5) {
                        long tc = from + i * step;
                        double best = 1e9;
                        long bestT = tc;
                        for (long dt = -step; dt <= step; dt += 180000L) {
                            long t = tc + dt;
                            double d = dayNum(t);
                            Eq qa = body(ids[a], d);
                            Eq qb = body(ids[b], d);
                            double s = sepDeg(qa.ra, qa.dec, qb.ra, qb.dec);
                            if (s < best) {
                                best = s;
                                bestT = t;
                            }
                        }
                        if (best >= thr) continue;
                        double d = dayNum(bestT);
                        Eq qa = body(ids[a], d);
                        Eq qb = body(ids[b], d);
                        double ea = norm180(qa.lon - qa.sunLon);
                        double eb = norm180(qb.lon - qb.sunLon);
                        if (Math.min(Math.abs(ea), Math.abs(eb)) < 15.0) continue;
                        Approach ap = new Approach();
                        ap.ms = bestT;
                        ap.a = ids[a];
                        ap.b = ids[b];
                        ap.sep = best;
                        ap.evening = eb > 0;
                        Eq sq = body(SUN, d);
                        ap.sunAlt = altAz(sq.ra, sq.dec, jd(bestT), lat, lon)[0];
                        out.add(ap);
                    }
                }
            }
        }
        Collections.sort(out, new Comparator<Approach>() {
            @Override
            public int compare(Approach x, Approach y) {
                return x.ms < y.ms ? -1 : (x.ms > y.ms ? 1 : 0);
            }
        });
        return out;
    }

    // ---------------------------------------------------------------- places and showers

    static final String[] PLACE_NAMES = {"London", "Paris", "Berlin", "Madrid", "Rome", "Dublin", "Edinburgh",
            "Reykjavik", "Oslo", "Athens", "Istanbul", "Cairo", "Nairobi", "Johannesburg", "Cape Town", "Dubai",
            "Mumbai", "Delhi", "Bangkok", "Singapore", "Beijing", "Tokyo", "Seoul", "Perth", "Sydney", "Auckland",
            "Honolulu", "Anchorage", "Vancouver", "Seattle", "San Francisco", "Los Angeles", "Denver", "Chicago",
            "Toronto", "New York", "Mexico City", "Bogota", "Lima", "Santiago", "Buenos Aires", "Sao Paulo"};
    static final double[][] PLACE_POS = {{51.51, -0.13}, {48.86, 2.35}, {52.52, 13.40}, {40.42, -3.70},
            {41.90, 12.50}, {53.35, -6.26}, {55.95, -3.19}, {64.15, -21.94}, {59.91, 10.75}, {37.98, 23.73},
            {41.01, 28.98}, {30.04, 31.24}, {-1.29, 36.82}, {-26.20, 28.05}, {-33.92, 18.42}, {25.20, 55.27},
            {19.08, 72.88}, {28.61, 77.21}, {13.76, 100.50}, {1.35, 103.82}, {39.90, 116.41}, {35.68, 139.69},
            {37.57, 126.98}, {-31.95, 115.86}, {-33.87, 151.21}, {-36.85, 174.76}, {21.31, -157.86},
            {61.22, -149.90}, {49.28, -123.12}, {47.61, -122.33}, {37.77, -122.42}, {34.05, -118.24},
            {39.74, -104.99}, {41.88, -87.63}, {43.65, -79.38}, {40.71, -74.01}, {19.43, -99.13}, {4.71, -74.07},
            {-12.05, -77.04}, {-33.45, -70.67}, {-34.60, -58.38}, {-23.55, -46.63}};

    /** name, month (1-12), day, ZHR, radiant constellation */
    static final String[][] SHOWERS = {
            {"Quadrantids", "1", "3", "80", "Bootes"},
            {"Lyrids", "4", "22", "18", "Lyra"},
            {"Eta Aquariids", "5", "6", "50", "Aquarius"},
            {"Delta Aquariids", "7", "30", "25", "Aquarius"},
            {"Perseids", "8", "12", "100", "Perseus"},
            {"Orionids", "10", "21", "20", "Orion"},
            {"Leonids", "11", "17", "15", "Leo"},
            {"Geminids", "12", "14", "120", "Gemini"},
            {"Ursids", "12", "22", "10", "Ursa Minor"}};
}
