package com.dailyapps.vegplot;

/** Reference data. All week numbers are relative to the average last spring frost. */
final class Crop {
    static final int NONE = 999;

    final String id, name, family, tip;
    final int inRow, rowGap;          // spacing in cm
    final int indoors;                // week to sow under cover, or NONE
    final int out;                    // week to plant out / sow direct
    final int pick, end;              // first and last harvest week
    final int maxLate;                // how many weeks later it can still be started
    final float kgPerM2;
    final int colour;

    private Crop(String id, String name, String family, int inRow, int rowGap, int indoors, int out,
                 int pick, int end, int maxLate, float kg, int colour, String tip) {
        this.id = id;
        this.name = name;
        this.family = family;
        this.inRow = inRow;
        this.rowGap = rowGap;
        this.indoors = indoors;
        this.out = out;
        this.pick = pick;
        this.end = end;
        this.maxLate = maxLate;
        this.kgPerM2 = kg;
        this.colour = colour;
        this.tip = tip;
    }

    static final String BRASSICA = "Brassica", LEGUME = "Legume", ALLIUM = "Onion family",
            NIGHTSHADE = "Potato family", UMBEL = "Carrot family", BEET = "Beet family",
            CUCURBIT = "Squash family", SALAD = "Salad", OTHER = "Other";

    static final Crop[] ALL = {
        new Crop("tomato", "Tomato", NIGHTSHADE, 45, 60, -7, 2, 14, 24, 4, 4.0f, 0xFFD9483B, "Cordon types need a stake and side shoots pinched out. Water evenly to avoid split fruit."),
        new Crop("potato", "Potato", NIGHTSHADE, 30, 65, Crop.NONE, -3, 12, 17, 6, 3.0f, 0xFFB98A4E, "Chit seed potatoes for a few weeks first. Earth up as the shoots grow and cover if frost threatens."),
        new Crop("pepper", "Pepper", NIGHTSHADE, 45, 45, -9, 2, 14, 24, 2, 2.0f, 0xFFE8702A, "Wants the warmest spot you have. Under glass in cool summers."),
        new Crop("courgette", "Courgette", CUCURBIT, 90, 90, -3, 2, 10, 22, 6, 4.5f, 0xFF4E8B3A, "Pick small and often or the plant slows down. Water at the base."),
        new Crop("squash", "Winter squash", CUCURBIT, 120, 120, -3, 2, 20, 24, 3, 2.5f, 0xFFE59B1F, "Leave fruit to ripen until the skin resists a thumbnail, then cure in sun."),
        new Crop("cucumber", "Cucumber", CUCURBIT, 45, 75, -3, 2, 11, 20, 5, 3.5f, 0xFF3F7D4E, "Train up a support to save space. Never let the soil dry out."),
        new Crop("pea", "Pea", LEGUME, 8, 45, Crop.NONE, -4, 9, 14, 12, 0.9f, 0xFF7BB661, "Give twiggy sticks or netting. Protect seed from mice and pigeons."),
        new Crop("broad", "Broad bean", LEGUME, 20, 45, -10, -6, 12, 17, 8, 1.2f, 0xFF9CC069, "Pinch out the tops once pods set to deter blackfly."),
        new Crop("french", "French bean", LEGUME, 15, 45, -1, 2, 11, 18, 10, 1.5f, 0xFF5E9E45, "Hates cold wet soil. Keep picking for more pods."),
        new Crop("runner", "Runner bean", LEGUME, 20, 60, -2, 2, 13, 23, 5, 2.5f, 0xFFC0443C, "Needs a 2 m frame and plenty of water once flowering."),
        new Crop("onion", "Onion (sets)", ALLIUM, 10, 30, Crop.NONE, -3, 18, 21, 4, 3.0f, 0xFFC9A15A, "Stop watering once the tops flop, then dry well before storing."),
        new Crop("springonion", "Spring onion", ALLIUM, 3, 15, Crop.NONE, -2, 7, 16, 18, 1.2f, 0xFFA8CF7B, "Sow a short row every three weeks."),
        new Crop("garlic", "Garlic", ALLIUM, 15, 30, Crop.NONE, -24, 13, 16, 14, 1.2f, 0xFFD8CFE6, "Plant cloves in autumn for the biggest bulbs; spring planting also works."),
        new Crop("leek", "Leek", ALLIUM, 15, 30, -4, 9, 26, 44, 3, 3.0f, 0xFF6FA88B, "Drop seedlings into deep dibbed holes and just water in."),
        new Crop("cabbage", "Cabbage", BRASSICA, 45, 45, -6, 0, 14, 20, 12, 4.0f, 0xFF86B89A, "Net against butterflies and pigeons. Firm soil gives firm heads."),
        new Crop("broccoli", "Calabrese", BRASSICA, 40, 50, -5, 1, 13, 19, 10, 1.5f, 0xFF3E7A5C, "Cut the main head while tight; side shoots follow."),
        new Crop("kale", "Kale", BRASSICA, 45, 45, -2, 6, 16, 46, 8, 2.0f, 0xFF2F5E4E, "Pick lower leaves first. Sweeter after frost."),
        new Crop("sprouts", "Brussels sprout", BRASSICA, 60, 60, -3, 6, 30, 42, 3, 1.5f, 0xFF6B9A55, "Plant firmly and stake on windy sites."),
        new Crop("radish", "Radish", BRASSICA, 4, 15, Crop.NONE, -3, 2, 6, 22, 1.5f, 0xFFE0567A, "Ready in about a month. Good between slower crops."),
        new Crop("turnip", "Turnip", BRASSICA, 12, 25, Crop.NONE, -2, 6, 11, 18, 2.0f, 0xFFB58BC2, "Harvest at golf-ball size for sweetness."),
        new Crop("carrot", "Carrot", UMBEL, 6, 20, Crop.NONE, -2, 11, 26, 14, 3.0f, 0xFFEF8A2B, "Sow thinly in stone-free soil. A mesh cover keeps carrot fly off."),
        new Crop("parsnip", "Parsnip", UMBEL, 12, 30, Crop.NONE, 0, 28, 46, 6, 3.0f, 0xFFE8DDB0, "Use fresh seed every year; germination is slow."),
        new Crop("celery", "Celery", UMBEL, 30, 30, -7, 2, 16, 24, 4, 3.0f, 0xFFA9D18E, "Needs rich, constantly moist soil."),
        new Crop("parsley", "Parsley", UMBEL, 20, 25, -6, 0, 10, 36, 14, 0.8f, 0xFF3C8D40, "Slow to sprout. Keep the seed bed damp."),
        new Crop("beetroot", "Beetroot", BEET, 10, 30, -5, -1, 11, 24, 14, 3.0f, 0xFF9B2D5A, "Each seed cluster gives several seedlings; thin or grow in bunches."),
        new Crop("chard", "Chard", BEET, 30, 40, -3, 0, 9, 44, 14, 2.5f, 0xFFD6455E, "Cut outer leaves and it keeps coming for months."),
        new Crop("spinach", "Spinach", BEET, 8, 30, Crop.NONE, -4, 6, 11, 22, 1.2f, 0xFF2E7D45, "Bolts in heat; best in spring and late summer."),
        new Crop("lettuce", "Lettuce", SALAD, 25, 30, -5, -1, 7, 13, 18, 2.0f, 0xFF9ED36A, "Sow a few every fortnight for a steady supply."),
        new Crop("rocket", "Rocket", SALAD, 10, 20, Crop.NONE, -1, 5, 10, 22, 1.0f, 0xFF6C9C3B, "Flea beetle is less trouble on late sowings."),
        new Crop("sweetcorn", "Sweetcorn", OTHER, 35, 45, -3, 2, 15, 19, 3, 1.2f, 0xFFF2C230, "Plant in a square block, not one long row, so it pollinates."),
        new Crop("basil", "Basil", OTHER, 20, 25, -4, 3, 9, 18, 8, 0.8f, 0xFF52A35A, "Pinch the tips and keep warm."),
        new Crop("marigold", "Marigold", OTHER, 25, 25, -5, 1, 8, 24, 10, 0f, 0xFFF4B400, "Flowers that draw in hoverflies and other helpers."),
        new Crop("strawberry", "Strawberry", OTHER, 35, 60, Crop.NONE, -4, 10, 16, 8, 1.5f, 0xFFE23D52, "Tuck straw under the fruit and net from birds."),
    };

    static int indexOf(String id) {
        for (int i = 0; i < ALL.length; i++) if (ALL[i].id.equals(id)) return i;
        return -1;
    }

    static Crop get(String id) {
        int i = indexOf(id);
        return i < 0 ? ALL[0] : ALL[i];
    }

    /** {a, b, "+" or "-", reason}. Traditional gardening guidance. */
    static final String[][] PAIRS = {
        {"carrot", "onion", "+", "onion scent can confuse carrot fly"},
        {"carrot", "leek", "+", "leeks and carrots mask each other from pests"},
        {"tomato", "basil", "+", "a classic pairing that likes the same conditions"},
        {"tomato", "marigold", "+", "marigolds draw in whitefly predators"},
        {"sweetcorn", "squash", "+", "squash shades the soil under the corn"},
        {"sweetcorn", "french", "+", "beans fix nitrogen for hungry corn"},
        {"lettuce", "radish", "+", "radishes are gone before lettuces need the room"},
        {"carrot", "radish", "+", "radishes mark the slow carrot row"},
        {"cabbage", "marigold", "+", "flowers bring in aphid eaters"},
        {"broad", "potato", "+", "often grown side by side with good results"},
        {"strawberry", "spinach", "+", "spinach covers bare soil early on"},
        {"onion", "pea", "-", "onions are said to stunt peas"},
        {"onion", "french", "-", "onions are said to stunt beans"},
        {"onion", "broad", "-", "onions are said to stunt beans"},
        {"onion", "runner", "-", "onions are said to stunt beans"},
        {"garlic", "pea", "-", "garlic is said to stunt peas"},
        {"garlic", "french", "-", "garlic is said to stunt beans"},
        {"tomato", "potato", "-", "they share blight"},
        {"tomato", "cabbage", "-", "both are greedy and crowd each other"},
        {"potato", "squash", "-", "they compete hard for water and food"},
        {"potato", "cucumber", "-", "cucumbers may encourage potato blight"},
        {"cabbage", "strawberry", "-", "brassicas tend to hold strawberries back"},
        {"parsnip", "celery", "-", "they attract the same leaf miner"},
    };

    static String[] pair(String a, String b) {
        for (String[] p : PAIRS) {
            if ((p[0].equals(a) && p[1].equals(b)) || (p[0].equals(b) && p[1].equals(a))) return p;
        }
        return null;
    }
}
