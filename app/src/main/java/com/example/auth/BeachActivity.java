package com.example.auth;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BeachActivity extends AppCompatActivity {

    private static final String TAG = "SurfCast";
    private static final int FORECAST_DAYS = 5;

    // Open-Meteo's identifiers for the four wave models.
    private static final String[] WAVE_MODELS = {
            "ecmwf_wam025",
            "ncep_gfswave025",
            "dwd_gwam",
            "meteofrance_wave"
    };

    // The API returns hourly data. Each day card displays these six hours.
    private static final List<String> DISPLAY_HOURS = Arrays.asList(
            "06:00", "09:00", "12:00", "15:00", "18:00", "21:00"
    );

    private TextView subtitle;

    // A null date means that all the forecast cards are closed.
    private String expandedDate;

    // If data arrives while the screen is in the background, keep it here
    // until Android allows the activity to add its fragments.
    private Map<String, JSONArray> pendingDays;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_beach);

        TextView beachTitle = findViewById(R.id.beachTitle);
        subtitle = findViewById(R.id.forecastSubtitle);

        findViewById(R.id.backButton).setOnClickListener(view -> finish());

        if (savedInstanceState != null) {
            expandedDate = savedInstanceState.getString("expandedDate");
        }

        // Both SurfSpotsActivity and the favorite-beach button send this name.
        String beachName = getIntent().getStringExtra("beachName");
        beachTitle.setText(beachName == null ? "Beach Forecast" : beachName);

        String coordinates = getBeachCoordinates(beachName);

        if (coordinates == null) {
            subtitle.setText("Choose a beach from Surf Spots.");
            return;
        }

        // Android restores the existing day fragments after screen rotation.
        // Reuse them so that each date appears only once.
        if (getSupportFragmentManager()
                .findFragmentById(R.id.daysContainer) != null) {
            subtitle.setText("Tap a day to see its hourly forecast");
            return;
        }

        subtitle.setText("Loading 5-day forecast…");

        // Run the network requests on a background thread.
        new Thread(() -> loadForecast(coordinates)).start();
    }

    // ForecastDayFragment calls this when its day button is tapped.
    public void toggleForecastDay(String date) {
        // Tapping the open day closes it. Tapping another day opens that one.
        expandedDate = date.equals(expandedDate) ? null : date;

        for (Fragment fragment : getSupportFragmentManager().getFragments()) {
            if (fragment instanceof ForecastDayFragment) {
                ForecastDayFragment day = (ForecastDayFragment) fragment;
                day.setExpanded(isDayExpanded(day.getForecastDate()));
            }
        }
    }

    public boolean isDayExpanded(String date) {
        return date.equals(expandedDate);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("expandedDate", expandedDate);
    }

    @Override
    protected void onResumeFragments() {
        super.onResumeFragments();
        displayPendingDays();
    }

    // Match the selected beach to its approximate coastal coordinates.
    private String getBeachCoordinates(String beachName) {
        if (beachName == null) {
            return null;
        }

        switch (beachName) {
            case "Haifa - Carmel":
                return "latitude=32.800&longitude=34.940";
            case "Sdot Yam":
                return "latitude=32.489&longitude=34.889";
            case "Beit Yanai":
                return "latitude=32.386&longitude=34.864";
            case "Netanya":
                return "latitude=32.328&longitude=34.846";
            case "Herzliya":
                return "latitude=32.171&longitude=34.799";
            case "Tel Aviv":
                return "latitude=32.081&longitude=34.766";
            case "Bat Yam":
                return "latitude=32.016&longitude=34.737";
            case "Palmachim":
                return "latitude=31.926&longitude=34.701";
            case "Ashdod":
                return "latitude=31.806&longitude=34.630";
            case "Ashkelon":
                return "latitude=31.680&longitude=34.555";
            default:
                return null;
        }
    }

    private void loadForecast(String coordinates) {
        // Use the same beach, dates and Israel time zone for waves and wind.
        String query = "?" + coordinates
                + "&timezone=Asia%2FJerusalem"
                + "&forecast_days=" + FORECAST_DAYS;

        try {
            // One marine request downloads all four wave models.
            String marineUrl = "https://marine-api.open-meteo.com/v1/marine"
                    + query
                    + "&cell_selection=sea"
                    + "&models=" + String.join(",", WAVE_MODELS)
                    + "&hourly=wave_height,wave_period,swell_wave_direction";

            JSONObject sea = fetchHourlyForecast(marineUrl);
            JSONArray times = sea.getJSONArray("time");

            // Each model has its own wave-height array. The same index in
            // every array represents the same forecast date and hour.
            JSONArray[] heightsByModel = new JSONArray[WAVE_MODELS.length];

            for (int model = 0; model < WAVE_MODELS.length; model++) {
                String fieldName = "wave_height_" + WAVE_MODELS[model];
                heightsByModel[model] = sea.optJSONArray(fieldName);
            }

            // GFS supplies the period and direction displayed in the table.
            JSONArray periods = sea.optJSONArray("wave_period_ncep_gfswave025");
            JSONArray swellDirections =
                    sea.optJSONArray("swell_wave_direction_ncep_gfswave025");

            Map<String, double[]> windByTime = loadWind(query);

            // Group hourly rows by date and preserve the API's chronological order.
            Map<String, JSONArray> days = new LinkedHashMap<>();

            for (int i = 0; i < times.length(); i++) {
                String timestamp = times.getString(i);
                int separator = timestamp.indexOf('T');

                if (separator < 0) {
                    continue;
                }

                // Example: "2026-11-29T09:00" becomes "2026-11-29" and "09:00".
                String date = timestamp.substring(0, separator);
                String hour = timestamp.substring(separator + 1);

                if (!DISPLAY_HOURS.contains(hour)) {
                    continue;
                }

                JSONObject row = new JSONObject();
                row.put("hour", hour);

                // Keep the key "height": your fragment already uses it for
                // both the hourly Waves column and the day card's range.
                double averageHeight = averageWaveHeight(heightsByModel, i);
                putNumber(row, "height", averageHeight);

                if (periods != null) {
                    putNumber(row, "period", periods.optDouble(i, Double.NaN));
                }

                if (swellDirections != null) {
                    putNumber(row, "swellDirection",
                            swellDirections.optDouble(i, Double.NaN));
                }

                // The full timestamp matches the wind to the correct day and hour.
                double[] wind = windByTime.get(timestamp);

                if (wind != null) {
                    putNumber(row, "windSpeed", wind[0]);
                    putNumber(row, "windDirection", wind[1]);
                }

                days.computeIfAbsent(date, key -> new JSONArray()).put(row);
            }

            if (days.isEmpty()) {
                throw new IOException("No forecast hours returned");
            }

            // Fragments must be added on the main Android thread.
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }

                pendingDays = days;
                displayPendingDays();
            });

        } catch (IOException | JSONException error) {
            Log.e(TAG, "Could not load beach forecast", error);

            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    subtitle.setText(
                            "Forecast unavailable. Go back and reopen this beach to retry."
                    );
                }
            });
        }
    }

    // Calculate one wave height for one forecast hour.
    // Example: (0.6 + 0.8 + 0.9 + 0.9) / 4 = 0.8 metres.
    private double averageWaveHeight(JSONArray[] heightsByModel, int hourIndex) {
        double totalHeight = 0;
        int availableModels = 0;

        for (JSONArray heights : heightsByModel) {
            if (heights == null) {
                continue;
            }

            double height = heights.optDouble(hourIndex, Double.NaN);

            // Zero metres is a valid reading. Ignore missing or invalid values.
            if (Double.isFinite(height) && height >= 0) {
                totalHeight += height;
                availableModels++;
            }
        }

        // If three models returned a value, divide by three.
        // If none returned a value, the fragment displays a dash.
        if (availableModels == 0) {
            return Double.NaN;
        }

        return totalHeight / availableModels;
    }

    // Only save valid numbers in JSON. The fragment handles missing keys.
    private void putNumber(JSONObject row, String key, double value)
            throws JSONException {
        if (Double.isFinite(value)) {
            row.put(key, value);
        }
    }

    private void displayPendingDays() {
        if (pendingDays == null || getSupportFragmentManager().isStateSaved()) {
            return;
        }

        FragmentTransaction transaction =
                getSupportFragmentManager().beginTransaction();

        // Add one ForecastDayFragment for each date.
        for (Map.Entry<String, JSONArray> entry : pendingDays.entrySet()) {
            String date = entry.getKey();

            ForecastDayFragment dayFragment =
                    ForecastDayFragment.newInstance(date, entry.getValue());

            transaction.add(
                    R.id.daysContainer,
                    dayFragment,
                    "forecast-" + date
            );
        }

        transaction.commit();
        pendingDays = null;
        subtitle.setText("Tap a day to see its hourly forecast");
    }

    private Map<String, double[]> loadWind(String query) {
        Map<String, double[]> windByTime = new HashMap<>();

        String windUrl = "https://api.open-meteo.com/v1/forecast"
                + query
                + "&wind_speed_unit=kmh"
                + "&hourly=wind_speed_10m,wind_direction_10m";

        try {
            JSONObject wind = fetchHourlyForecast(windUrl);

            JSONArray times = wind.getJSONArray("time");
            JSONArray speeds = wind.getJSONArray("wind_speed_10m");
            JSONArray directions = wind.getJSONArray("wind_direction_10m");

            for (int i = 0; i < times.length(); i++) {
                // Index 0 holds speed in km/h. Index 1 holds direction in degrees.
                windByTime.put(times.getString(i), new double[]{
                        speeds.optDouble(i, Double.NaN),
                        directions.optDouble(i, Double.NaN)
                });
            }
        } catch (IOException | JSONException error) {
            // The wave forecast can still display if the wind request fails.
            Log.w(TAG, "Could not load wind forecast", error);
        }

        return windByTime;
    }

    // Download a response from Open-Meteo and return its "hourly" object.
    private JSONObject fetchHourlyForecast(String endpoint)
            throws IOException, JSONException {

        HttpURLConnection connection =
                (HttpURLConnection) new URL(endpoint).openConnection();

        try {
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);

            int responseCode = connection.getResponseCode();

            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("Forecast request returned HTTP " + responseCode);
            }

            StringBuilder response = new StringBuilder();

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                            connection.getInputStream(),
                            StandardCharsets.UTF_8
                    ))) {

                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }

            return new JSONObject(response.toString()).getJSONObject("hourly");

        } finally {
            connection.disconnect();
        }
    }
}