package com.pinnacle.pop.city;

import static com.pinnacle.pop.city.CityColumn.hash;

/** One 48-block lot. Heights are absolute, including every finial, even in distant chunks. */
record TowerPlan(Form form, int top) {
    enum Form { ROTUNDA, TERRACES, VAULT, LANTERN, TWINS, FORK, NEEDLE, CITADEL, RESIDENCE, EXCHANGE, RELAY, GARDENS, HANGAR }

    // Look across the low axis of each landmark to a different silhouette on either side.
    private static final TowerPlan[] NORTH = {
            new TowerPlan(Form.NEEDLE, 267), new TowerPlan(Form.TERRACES, 111), new TowerPlan(Form.GARDENS, 176),
            new TowerPlan(Form.RESIDENCE, 176),
            new TowerPlan(Form.TWINS, 201), new TowerPlan(Form.ROTUNDA, 117), new TowerPlan(Form.RELAY, 253)
    };
    private static final TowerPlan[] SOUTH = {
            new TowerPlan(Form.EXCHANGE, 202), new TowerPlan(Form.ROTUNDA, 109), new TowerPlan(Form.FORK, 262),
            new TowerPlan(Form.RESIDENCE, 171),
            new TowerPlan(Form.NEEDLE, 217), new TowerPlan(Form.HANGAR, 129), new TowerPlan(Form.CITADEL, 178)
    };

    static TowerPlan at(int i, int j, int lot) {
        if (i >= -1 && i <= 5 && Math.abs(j) == 2) return (j < 0 ? NORTH : SOUTH)[i+1];
        if (i == -2 && Math.abs(j) <= 1) return switch (j) {
            case -1 -> new TowerPlan(Form.TWINS, 197);
            case 0 -> new TowerPlan(Form.TERRACES, 114);
            default -> new TowerPlan(Form.NEEDLE, 281);
        };
        if (i == 6 && Math.abs(j) <= 1) return switch (j) {
            case -1 -> new TowerPlan(Form.EXCHANGE, 222);
            case 0 -> new TowerPlan(Form.LANTERN, 151);
            default -> new TowerPlan(Form.ROTUNDA, 108);
        };

        // Only local high points become landmarks. Sample the neighbouring hashes, never their chunks.
        // The rest of the block steps down through offices to a carpet of low roofs.
        int district = CityColumn.district(i*48,j*48);
        int design = hash(j+317, i-807);
        // Preserve the previous profile on lots that do not get a new silhouette.
        int variant = design/5%7;
        int profile = variant>=5 ? variant : design%5;
        int rise = hash(i-211, j+479);
        int rank = 0;
        for (int di=-1; di<=1; di++) for (int dj=-1; dj<=1; dj++)
            if (hash(i+di,j+dj) > lot) rank++;

        // Lots cut by the circular docking basin should meet its outer terrace below the parapet.
        if (StreetMarks.portal(i,j)) return new TowerPlan(Form.TERRACES, 102 + rise%23);
        // Keep the widest, paired silhouettes on the lower tiers so the highest roofs
        // read as individual peaks above their neighbours.
        if (rank == 0) {
            Form form = switch (profile) {
                case 5 -> Form.RELAY;
                case 6 -> Form.EXCHANGE;
                case 0 -> Form.FORK;
                case 1,2 -> Form.CITADEL;
                default -> Form.NEEDLE;
            };
            return new TowerPlan(form, 248 + rise%58);
        }
        if (rank <= (district == 0 ? 2 : 1)) {
            Form form = switch (profile) {
                case 5 -> Form.RELAY;
                case 6 -> Form.EXCHANGE;
                case 0 -> Form.TWINS;
                case 1 -> Form.FORK;
                case 2 -> Form.NEEDLE;
                case 3 -> Form.CITADEL;
                default -> Form.VAULT;
            };
            return new TowerPlan(form, 184 + rise%58);
        }
        if (rank <= (district == 1 ? 3 : 5)) {
            Form form = switch (profile) {
                case 5,6 -> Form.GARDENS;
                case 0 -> Form.LANTERN;
                case 1 -> Form.TERRACES;
                case 2 -> Form.TWINS;
                default -> Form.VAULT;
            };
            return new TowerPlan(form, 135 + rise%47);
        }
        if (design%4==1) return new TowerPlan(Form.HANGAR,112+rise%19);
        return new TowerPlan(design%3 == 0 ? Form.ROTUNDA : Form.TERRACES, 101 + rise%30);
    }
}
