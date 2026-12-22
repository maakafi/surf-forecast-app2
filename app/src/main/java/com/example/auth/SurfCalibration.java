package com.example.auth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

// Learn one relationship per beach and user from actual wave-face reports.
// All values are in metres. This class has no Android dependencies.
final class SurfCalibration {
    private static final int TRAIN_DAYS = 3;
    private static final int CHECK_DAYS = 3;
    private static final int MAX_DAYS = 10;
    static final int MIN_DAYS = TRAIN_DAYS + CHECK_DAYS;

    // A date such as 2026-12-17 sorts chronologically. Several sessions in
    // a single day still count as only one day of evidence.
    private final Map<String, List<double[]>> days = new TreeMap<>();

    void add(String date, double sea, double face) {
        if (date == null || date.isEmpty() || !Double.isFinite(sea) || sea <= 0
                || !Double.isFinite(face) || face < 0) return;
        days.computeIfAbsent(date, key -> new ArrayList<>()).add(new double[]{sea, face});
    }

    static final class Result {
        final int dayCount;
        final double factor;
        final double smallestSea;
        final double largestSea;
        final double rawError;
        final double adjustedError;

        private Result(int dayCount, double factor, double smallestSea, double largestSea,
                       double rawError, double adjustedError) {
            this.dayCount = dayCount;
            this.factor = factor;
            this.smallestSea = smallestSea;
            this.largestSea = largestSea;
            this.rawError = rawError;
            this.adjustedError = adjustedError;
        }

        boolean ready() {
            return Double.isFinite(factor);
        }

        double estimate(double sea) {
            // Avoid extrapolating a small-wave adjustment into a storm.
            if (!ready() || !Double.isFinite(sea) || sea < smallestSea || sea > largestSea) {
                return Double.NaN;
            }
            return sea * factor;
        }
    }

    private static double median(List<Double> values) {
        Collections.sort(values);
        int mid = values.size() / 2;
        return (values.get((values.size() - 1) / 2) + values.get(mid)) / 2.0;
    }

    Result evaluate() {
        List<List<double[]>> recent = new ArrayList<>(days.values());
        recent = recent.subList(Math.max(0, recent.size() - MAX_DAYS), recent.size());
        int count = recent.size();
        if (count < MIN_DAYS) {
            return new Result(count, Double.NaN, Double.NaN, Double.NaN,
                    Double.NaN, Double.NaN);
        }

        // Fit on earlier days only. Use medians to reduce the effect of a typo.
        int split = count - CHECK_DAYS;
        List<Double> ratios = new ArrayList<>();
        double low = Double.POSITIVE_INFINITY;
        double high = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < split; i++) {
            List<Double> day = new ArrayList<>();
            for (double[] pair : recent.get(i)) {
                day.add(pair[1] / pair[0]);
                low = Math.min(low, pair[0]);
                high = Math.max(high, pair[0]);
            }
            ratios.add(median(day));
        }
        double factor = median(ratios);

        // Compare with the unadjusted sea height on the three later days.
        // Average absolute errors within each day first so each day weighs the same.
        double raw = 0.0;
        double adjusted = 0.0;
        int wins = 0;
        for (int i = split; i < count; i++) {
            List<double[]> day = recent.get(i);
            double rawDay = 0.0;
            double adjustedDay = 0.0;
            for (double[] pair : day) {
                rawDay += Math.abs(pair[0] - pair[1]);
                adjustedDay += Math.abs(pair[0] * factor - pair[1]);
            }
            if (adjustedDay < rawDay) wins++;
            raw += rawDay / day.size();
            adjusted += adjustedDay / day.size();
        }
        // Require both a lower mean error and a win on a majority of days.
        if (!(factor > 0 && adjusted < raw && wins >= 2)) factor = Double.NaN;
        return new Result(count, factor, low, high, raw / CHECK_DAYS, adjusted / CHECK_DAYS);
    }
}
