package com.example.auth;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class PersonalWaveForecast {

    private static final String REPORTS = "reports";
    private static final String FORECAST_HISTORY = "forecastHistory";

    private static final long HOUR_MS = 60L * 60L * 1000L;
    private static final long HISTORY_MS = 30L * 24L * HOUR_MS;

    private final SharedPreferences storage;

    public PersonalWaveForecast(Context context, String userId, String beachName) {
        // Keep the same storage name so existing reports are still available.
        // Each Firebase account and beach has its own preferences.
        String storageName = "personal_wave_v1_" + userId + "_" + beachName;

        storage = context.getSharedPreferences(
                storageName,
                Context.MODE_PRIVATE
        );
    }

    // BeachActivity calls this after downloading the original model predictions.
    public void rememberForecasts(JSONObject newPredictions, long now)
            throws JSONException {

        JSONObject history = readObject(FORECAST_HISTORY);

        // Remove old predictions. A matched report already has its own copy
        // of the prediction for that session.
        List<String> expiredKeys = new ArrayList<>();
        Iterator<String> oldKeys = history.keys();

        while (oldKeys.hasNext()) {
            String key = oldKeys.next();
            long forecastHour = Long.parseLong(key);

            if (forecastHour < now - HISTORY_MS) {
                expiredKeys.add(key);
            }
        }

        for (String key : expiredKeys) {
            history.remove(key);
        }

        // Only record a prediction if its forecast hour hasn't started yet.
        Iterator<String> newKeys = newPredictions.keys();

        while (newKeys.hasNext()) {
            String key = newKeys.next();
            long forecastHour = Long.parseLong(key);

            if (forecastHour > now) {
                history.put(key, newPredictions.getDouble(key));
            }
        }

        storage.edit()
                .putString(FORECAST_HISTORY, history.toString())
                .apply();
    }

    // Save one report per session hour for this user and beach.
    // Saving the same hour again edits the existing report.
    public boolean saveReport(
            long sessionMillis,
            String localDate,
            double observedHeight,
            String surface
    ) throws JSONException {

        // For example, a session at 09:15 uses the 09:00 prediction.
        long sessionHour = sessionMillis - Math.floorMod(sessionMillis, HOUR_MS);
        String hourKey = Long.toString(sessionHour);

        JSONObject reports = readObject(REPORTS);
        JSONObject previousReport = reports.optJSONObject(hourKey);

        // If the user edits a report, keep its original prediction.
        double predictedHeight = Double.NaN;

        if (previousReport != null) {
            predictedHeight = previousReport.optDouble(
                    "predictedHeight", Double.NaN
            );
        }

        if (!Double.isFinite(predictedHeight)) {
            JSONObject history = readObject(FORECAST_HISTORY);
            predictedHeight = history.optDouble(hourKey, Double.NaN);
        }

        JSONObject report = new JSONObject();
        report.put("sessionMillis", sessionMillis);
        report.put("date", localDate);
        report.put("observedHeight", observedHeight);
        report.put("surface", surface);

        boolean matched = Double.isFinite(predictedHeight);
        if (matched) {
            report.put("predictedHeight", predictedHeight);
        }

        reports.put(hourKey, report);

        storage.edit()
                .putString(REPORTS, reports.toString())
                .apply();

        return matched;
    }

    // Reuse earlier forecast/report pairs. Never train on another site's forecast.
    SurfCalibration.Result calibration() {
        SurfCalibration calibration = new SurfCalibration();
        JSONObject reports = readObject(REPORTS);
        Iterator<String> keys = reports.keys();
        while (keys.hasNext()) {
            JSONObject report = reports.optJSONObject(keys.next());
            if (report == null) continue;
            calibration.add(report.optString("date", ""),
                    report.optDouble("predictedHeight", Double.NaN),
                    report.optDouble("observedHeight", Double.NaN));
        }
        return calibration.evaluate();
    }

    // Called after the user confirms the reset.
    public void resetReports() {
        storage.edit().remove(REPORTS).apply();
    }

    private JSONObject readObject(String key) {
        String saved = storage.getString(key, "{}");

        try {
            return new JSONObject(saved);
        } catch (JSONException error) {
            throw new IllegalStateException("Could not read saved " + key, error);
        }
    }
}
