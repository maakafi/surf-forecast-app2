package com.example.auth;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class BeachRepository {

    // This list contains all the beaches in SurfCast.
    // Each beach has an ID, name, latitude and longitude.
    // The beaches are ordered from north to south.
    private static final List<Beach> BEACHES =
            Collections.unmodifiableList(Arrays.asList(

                    new Beach("haifa_carmel",
                            "Haifa - Carmel", 32.800, 34.940),

                    new Beach("sdot_yam",
                            "Sdot Yam", 32.489, 34.889),

                    new Beach("beit_yanai",
                            "Beit Yanai", 32.386, 34.864),

                    new Beach("netanya",
                            "Netanya", 32.328, 34.846),

                    new Beach("herzliya",
                            "Herzliya", 32.171, 34.799),

                    new Beach("tel_aviv",
                            "Tel Aviv", 32.081, 34.766),

                    new Beach("bat_yam",
                            "Bat Yam", 32.016, 34.737),

                    new Beach("palmachim",
                            "Palmachim", 31.926, 34.701),

                    new Beach("ashdod",
                            "Ashdod", 31.806, 34.630),

                    new Beach("ashkelon",
                            "Ashkelon", 31.680, 34.555)

            ));

    // Prevents creating unnecessary repository objects.
    private BeachRepository() {
    }

    // Returns the complete list of beaches.
    public static List<Beach> getAll() {
        return BEACHES;
    }

    // Finds a beach using its ID or its name.
    // Supporting names keeps old Firebase favourites working.
    public static Beach find(String idOrName) {

        // Check that we received a value.
        if (idOrName == null) {
            return null;
        }

        // Remove unnecessary spaces.
        String value = idOrName.trim();

        // Go through every beach in the list.
        for (Beach beach : BEACHES) {

            // Check if the ID or name matches.
            if (beach.getId().equals(value)
                    || beach.getName().equals(value)) {

                return beach;
            }
        }

        // No matching beach was found.
        return null;
    }
}