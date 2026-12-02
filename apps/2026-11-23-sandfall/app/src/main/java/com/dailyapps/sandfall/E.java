package com.dailyapps.sandfall;

/** Element table: ids, names, kinds, densities, colours, flammability and descriptions. */
final class E {
    private E() {}

    static final int EMPTY = 0, SAND = 1, WATER = 2, STONE = 3, WOOD = 4, FIRE = 5, STEAM = 6, OIL = 7,
            SALT = 8, SALTWATER = 9, LAVA = 10, ACID = 11, ICE = 12, SNOW = 13, GLASS = 14, PLANT = 15,
            SEED = 16, DIRT = 17, GUNPOWDER = 18, NITRO = 19, SMOKE = 20, GAS = 21, METAL = 22, ELEC = 23,
            BATTERY = 24, CLONE = 25, VOID = 26, WALL = 27, FLOWER = 28, ASH = 29, GRAVEL = 30, MUD = 31,
            COAL = 32;
    static final int COUNT = 33;

    // Tools (not elements)
    static final int T_ERASE = 100, T_HEAT = 101, T_COOL = 102, T_PUSH = 103, T_BOOM = 104, T_PICK = 105;

    static final int K_NONE = 0, K_POWDER = 1, K_LIQUID = 2, K_SOLID = 3, K_GAS = 4, K_FIRE = 5;

    static final int[] KIND = new int[COUNT];
    static final int[] DENS = new int[COUNT];
    static final int[] BASE = new int[COUNT];
    static final int[] BURN = new int[COUNT];      // 1-in-N chance to catch fire per step next to a flame, 0 = no
    static final int[] BURNLIFE = new int[COUNT];  // how long its flame lasts
    static final boolean[] HOT = new boolean[COUNT];
    static final String[] NAME = new String[COUNT];
    static final String[] DESC = new String[COUNT];

    static void def(int id, String name, int kind, int dens, int color, int burn, int burnLife, String desc) {
        NAME[id] = name;
        KIND[id] = kind;
        DENS[id] = dens;
        BASE[id] = color;
        BURN[id] = burn;
        BURNLIFE[id] = burnLife;
        DESC[id] = desc;
    }

    static {
        def(EMPTY, "Empty", K_NONE, 0, 0xFF101018, 0, 0, "");
        def(SAND, "Sand", K_POWDER, 60, 0xFFE0C068, 0, 0, "Piles up and sinks in water. Lava turns it into glass.");
        def(WATER, "Water", K_LIQUID, 30, 0xFF3A7BD5, 0, 0, "Flows and levels out. Puts out fire, boils to steam, freezes next to ice, feeds plants.");
        def(STONE, "Stone", K_SOLID, 100, 0xFF7A7A85, 0, 0, "Solid rock. Explosions crack it into gravel; enough heat melts it into lava.");
        def(WOOD, "Wood", K_SOLID, 100, 0xFF8B5A2B, 20, 55, "Burns slowly and leaves ash and charcoal.");
        def(FIRE, "Fire", K_FIRE, 1, 0xFFFF8A1A, 0, 0, "Flickers upwards, ignites anything flammable and gives off smoke.");
        def(STEAM, "Steam", K_GAS, 1, 0xFFB8C4D8, 0, 0, "Rises, then condenses back into rain. Ice turns it into water quickly.");
        def(OIL, "Oil", K_LIQUID, 20, 0xFF4A3A2A, 3, 18, "Floats on water and burns fiercely.");
        def(SALT, "Salt", K_POWDER, 58, 0xFFF0EEF2, 0, 0, "Dissolves in water into salt water and melts ice and snow.");
        def(SALTWATER, "Salt water", K_LIQUID, 33, 0xFF2F8FB0, 0, 0, "Denser than fresh water and will not freeze. Boils away leaving salt; kills plants.");
        def(LAVA, "Lava", K_LIQUID, 50, 0xFFFF5A00, 0, 0, "Slow molten rock. Sets things alight, turns water to steam and itself to stone.");
        def(ACID, "Acid", K_LIQUID, 32, 0xFF8CFF3A, 0, 0, "Eats through almost anything except glass and wall. Water dilutes it.");
        def(ICE, "Ice", K_SOLID, 100, 0xFFBFE6FF, 0, 0, "Slowly freezes neighbouring water. Melts near fire, lava, steam or salt.");
        def(SNOW, "Snow", K_POWDER, 25, 0xFFF4F8FF, 0, 0, "Drifts down gently and floats. Melts into water near heat or salt.");
        def(GLASS, "Glass", K_SOLID, 100, 0xFF9ED6D0, 0, 0, "Clear and acid-proof. Shatters in explosions.");
        def(PLANT, "Plant", K_SOLID, 100, 0xFF3FA34D, 8, 20, "Spreads into water like algae. Grows from seeds planted in soil. Burns.");
        def(SEED, "Seed", K_POWDER, 35, 0xFFC9A36B, 6, 10, "Drop on dirt (best with water nearby) to grow a stem topped with a flower.");
        def(DIRT, "Dirt", K_POWDER, 55, 0xFF6B4A2E, 0, 0, "Clumpy soil. Soaks up water to become mud; seeds grow in it.");
        def(GUNPOWDER, "Gunpowder", K_POWDER, 50, 0xFF4B4B52, 0, 0, "Explodes when touched by fire, lava or a spark, setting off chains.");
        def(NITRO, "Nitro", K_LIQUID, 25, 0xFFD94FD9, 0, 0, "Unstable liquid. A huge blast on contact with fire, lava or sparks.");
        def(SMOKE, "Smoke", K_GAS, 1, 0xFF5A5A62, 0, 0, "Rises and fades away.");
        def(GAS, "Gas", K_GAS, 1, 0xFF3F6A3A, 1, 8, "Flammable gas that drifts upwards. Flames race through it.");
        def(METAL, "Metal", K_SOLID, 100, 0xFF8A93A3, 0, 0, "Conducts sparks. Build wires from a battery to set things off.");
        def(ELEC, "Spark", K_FIRE, 1, 0xFFE8FBFF, 0, 0, "Electricity. Paint on metal to send a pulse along it; in the air it crackles and ignites.");
        def(BATTERY, "Battery", K_SOLID, 100, 0xFFE8C020, 0, 0, "Sends a steady stream of sparks into any metal touching it.");
        def(CLONE, "Clone", K_SOLID, 100, 0xFFB08A2E, 0, 0, "Copies the first element that touches it and keeps emitting it. A tap or a volcano.");
        def(VOID, "Void", K_SOLID, 100, 0xFF2A0A3A, 0, 0, "Swallows anything that touches it. A drain.");
        def(WALL, "Wall", K_SOLID, 100, 0xFF4A4A56, 0, 0, "Indestructible: acid, lava and explosions cannot touch it.");
        def(FLOWER, "Flower", K_SOLID, 100, 0xFFFF6FA8, 5, 8, "Blooms at the top of a grown stem.");
        def(ASH, "Ash", K_POWDER, 15, 0xFF9A9590, 0, 0, "Light grey leftovers from fire. Floats on water.");
        def(GRAVEL, "Gravel", K_POWDER, 80, 0xFF8E8A84, 0, 0, "Heavy broken stone.");
        def(MUD, "Mud", K_POWDER, 65, 0xFF4A3322, 0, 0, "Wet soil: oozes slowly. Dries back into dirt near fire; seeds love it.");
        def(COAL, "Coal", K_POWDER, 62, 0xFF26221F, 40, 110, "Charcoal. Hard to light but burns hot for a long time.");

        HOT[FIRE] = true;
        HOT[LAVA] = true;
        HOT[ELEC] = true;
    }

    static final String[] CATS = {"Powders", "Liquids", "Solids", "Gases", "Special", "Tools"};
    static final int[][] CAT_ITEMS = {
            {SAND, DIRT, SALT, SNOW, GRAVEL, GUNPOWDER, SEED, COAL, ASH, MUD},
            {WATER, OIL, LAVA, ACID, NITRO, SALTWATER},
            {STONE, WALL, WOOD, METAL, ICE, GLASS, PLANT},
            {STEAM, SMOKE, GAS},
            {FIRE, ELEC, BATTERY, CLONE, VOID},
            {T_ERASE, T_HEAT, T_COOL, T_PUSH, T_BOOM, T_PICK},
    };

    static String toolName(int t) {
        if (t < COUNT) return NAME[t];
        switch (t) {
            case T_ERASE: return "Erase";
            case T_HEAT: return "Heat";
            case T_COOL: return "Cool";
            case T_PUSH: return "Wind";
            case T_BOOM: return "Boom";
            case T_PICK: return "Pick";
            default: return "?";
        }
    }

    static int toolColor(int t) {
        if (t < COUNT) return BASE[t];
        switch (t) {
            case T_ERASE: return 0xFF333344;
            case T_HEAT: return 0xFFC0392B;
            case T_COOL: return 0xFF2E86C1;
            case T_PUSH: return 0xFF5D6D7E;
            case T_BOOM: return 0xFF8E2E1E;
            case T_PICK: return 0xFF6C5B7B;
            default: return 0xFF444444;
        }
    }

    static String toolDesc(int t) {
        if (t < COUNT) return DESC[t];
        switch (t) {
            case T_ERASE: return "Rub out anything except nothing. Drag to erase.";
            case T_HEAT: return "Blowtorch: melts ice, boils water, lights fuel, melts sand into glass and stone into lava.";
            case T_COOL: return "Freezer: water to ice, steam to water, lava to stone, fire out. Makes snow from thin air.";
            case T_PUSH: return "Drag to blow loose particles along with your finger.";
            case T_BOOM: return "Tap for an explosion. Bigger brush, bigger bang.";
            case T_PICK: return "Tap any particle to select that element.";
            default: return "";
        }
    }

    static int categoryOf(int t) {
        for (int c = 0; c < CAT_ITEMS.length; c++) for (int v : CAT_ITEMS[c]) if (v == t) return c;
        return -1;
    }
}
