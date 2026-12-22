package com.example.auth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Estimate the significant breaking height from directly arriving swell.
// Create one object per beach and hour. All input heights are in metres.
final class SurfEstimator {

    private static final double RHO = 1025.0; // sea water density, kg/m³
    private static final double G = 9.81;     // gravitational acceleration, m/s²
    private static final double GAMMA = 0.60; // approximate significant height / breaking depth

    private final double facing;
    private final List<Double> breakers = new ArrayList<>();
    private double totalEnergy;
    private double totalShorePower;
    private int energyCount;

    SurfEstimator(String beachId) {
        facing = facingDegrees(beachId);
    }

    // Seaward normals measured clockwise from north. 270 degrees faces west.
    // Regional estimates from Perlin & Kit (1999), Table 4. Four intermediate
    // beaches are interpolated. These are not surveys of individual surf breaks.
    static double facingDegrees(String beachId) {
        if (beachId == null) return Double.NaN;
        switch (beachId) {
            case "haifa_carmel": return 277;
            case "sdot_yam":     return 282; // interpolated
            case "beit_yanai":   return 283; // interpolated
            case "netanya":      return 284;
            case "herzliya":     return 286;
            case "tel_aviv":     return 287;
            case "bat_yam":      return 289; // interpolated
            case "palmachim":    return 292; // interpolated
            case "ashdod":       return 295;
            case "ashkelon":     return 306;
            default:             return Double.NaN;
        }
    }

    // A missing direction or period still allows an energy calculation.
    void add(double swellMetres, double periodSeconds, double fromDegrees) {
        if (!Double.isFinite(swellMetres) || swellMetres < 0) return;

        // Energy density of a random sea described by significant swell height.
        double energy = RHO * G * swellMetres * swellMetres / 16.0;
        if (!Double.isFinite(energy)) return;
        totalEnergy += energy;
        energyCount++;

        if (!Double.isFinite(facing)) return;
        if (swellMetres == 0.0) {
            // Flat swell has zero power even if the model omits its direction.
            breakers.add(0.0);
            return;
        }
        if (!Double.isFinite(periodSeconds) || periodSeconds <= 0
                || !Double.isFinite(fromDegrees) || fromDegrees < 0 || fromDegrees > 360) {
            return;
        }

        // Open-Meteo reports the direction the swell comes FROM.
        // Only the component travelling toward this shore contributes directly.
        double alignment = Math.cos(Math.toRadians(fromDegrees - facing));
        if (alignment < 1e-12) alignment = 0.0;

        // Approximate the energy period with the reported swell period.
        double groupSpeed = G * periodSeconds / (4.0 * Math.PI);
        double shorePower = energy * groupSpeed * alignment; // watts per metre
        if (!Double.isFinite(shorePower)) return;

        // Match incoming power to shallow-water power at breaking.
        // Power = (rho * g * Hb² / 16) * sqrt(g * Hb / gamma).
        double height = Math.pow(
                16.0 * shorePower / (RHO * G) * Math.sqrt(GAMMA / G), 0.4
        );
        if (!Double.isFinite(height)) return;
        totalShorePower += shorePower;
        breakers.add(height);
    }

    // The models are alternative predictions. Average their energy, never sum it.
    double energyJPerM2() {
        return energyCount == 0 ? Double.NaN : totalEnergy / energyCount;
    }

    double shorePowerKwPerM() {
        return breakers.isEmpty() ? Double.NaN : totalShorePower / breakers.size() / 1000.0;
    }

    int modelCount() {
        return breakers.size();
    }

    // A median reduces the impact of one model disagreeing strongly with the rest.
    double surfMetres() {
        if (breakers.isEmpty()) return Double.NaN;
        Collections.sort(breakers);
        int n = breakers.size();
        return (breakers.get((n - 1) / 2) + breakers.get(n / 2)) / 2.0;
    }

    double minMetres() {
        return breakers.size() < 2 ? Double.NaN : Collections.min(breakers);
    }

    double maxMetres() {
        return breakers.size() < 2 ? Double.NaN : Collections.max(breakers);
    }
}
