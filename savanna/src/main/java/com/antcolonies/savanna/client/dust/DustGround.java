package com.antcolonies.savanna.client.dust;

/** The ground as the blowing dust asks for it, a block column at a time ({@link LevelDustGround} in the game, plain numbers in the tests). */
public interface DustGround {
    /** What stands on a column's ground, or is its ground, that the wind has to go over. */
    enum Stands {
        NOTHING, ROCK, WOOD
    }

    /** One block column. Good till the next tick. */
    class Column {
        /** The top of it, its still dust counted; not a number if the land is not there. */
        public double top = Double.NaN;
        /** Whether that is the flats' bare ground open to the sky, or the red thornveld's dustiest: dust gets up here and blows on. */
        public boolean dusty;
        /** Whether dust that got up elsewhere blows on over it: the thornveld's other bare earths. */
        public boolean open;
        /** Whether its dust is the thornveld's red. */
        public boolean red;
        public Stands stands = Stands.NOTHING;
        /** How deep still dust lies on it, in layers. */
        public int pile;
        /** The light over it, packed as Minecraft's drawing wants it. */
        public int light;

        public boolean known() {
            return top == top;
        }
    }

    /** Never null: an unknown column if the land is not there. */
    Column at(int x, int z);
}
