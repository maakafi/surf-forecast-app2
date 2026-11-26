package com.example.auth;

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

    private static final int FORECAST_DAYS = 5;

    // Show six readings per day, using Israel local time.
    private static final List<String> DISPLAY_HOURS = Arrays.asList(
            "06:00", "09:00", "12:00", "15:00", "18:00", "21:00"
    );

    private TextView subtitle;

    // When this is null, all five day cards are closed.
    private String expandedDate;

    // Holds downloaded data if it arrives while the activity is in the background.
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

        // SurfSpotsActivity and the favorite-beach button both send "beachName".
        String beachName = getIntent().getStringExtra("beachName");
        beachTitle.setText(beachName == null ? "Beach Forecast" : beachName);

        String coordinates = getBeachCoordinates(beachName);
        if (coordinates == null) {
            subtitle.setText("Choose a beach from Surf Spots.");
            return;
        }

        // Android restores the fragments after rotation. Reuse them so we
        // don't display the same five cards twice.
        if (getSupportFragmentManager().findFragmentById(R.id.daysContainer) != null) {
            subtitle.setText("Tap a day to see its hourly forecast");
            return;
        }

        subtitle.setText("Loading 5-day forecast…");

        // Fetch data on a background thread so the screen stays responsive.
        new Thread(() -> loadForecast(coordinates)).start();
    }

    // The fragment calls this when its day button is tapped.
    public void toggleForecastDay(String date) {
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

    // Approximate coastal coordinates for the ten names in the surf spots list.
    private String getBeachCoordinates(String beachName) {
        if (beachName == null) return null;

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
        // Both requests use the same coordinates, time zone and number of days.
        String query = "?" + coordinates
                + "&timezone=Asia%2FJerusalem"
                + "&forecast_days=" + FORECAST_DAYS;

        try {
            String marineUrl = "https://marine-api.open-meteo.com/v1/marine"
                    + query
                    + "&cell_selection=sea"
                    + "&hourly=wave_height,wave_period,swell_wave_direction";

            JSONObject sea = fetchHourlyForecast(marineUrl);
            JSONArray times = sea.getJSONArray("time");
            JSONArray heights = sea.getJSONArray("wave_height");
            JSONArray periods = sea.getJSONArray("wave_period");
            JSONArray swellDirections = sea.getJSONArray("swell_wave_direction");

            Map<String, double[]> windByTime = loadWind(query);

            // Group rows by date. LinkedHashMap keeps the days in forecast order.
            Map<String, JSONArray> days = new LinkedHashMap<>();

            for (int i = 0; i < times.length(); i++) {
                String timestamp = times.getString(i);
                int separator = timestamp.indexOf('T');
                if (separator < 0) continue;

                // Example timestamp: "2026-11-26T09:00".
                String date = timestamp.substring(0, separator);
                String hour = timestamp.substring(separator + 1);
                if (!DISPLAY_HOURS.contains(hour)) continue;

                JSONObject row = new JSONObject();
                row.put("hour", hour);
                putNumber(row, "height", heights.optDouble(i));
                putNumber(row, "period", periods.optDouble(i));
                putNumber(row, "swellDirection", swellDirections.optDouble(i));

                // Match the wind to the same date AND hour as the wave reading.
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

            // Views and fragments must be updated on Android's main thread.
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                pendingDays = days;
                displayPendingDays();
            });

        } catch (IOException | JSONException error) {
            Log.e("SurfCast", "Could not load beach forecast", error);

            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    subtitle.setText(
                            "Forecast unavailable. Go back and reopen this beach to retry."
                    );
                }
            });
        }
    }

    // JSON cannot store NaN. Leave missing numbers out so the card shows a dash.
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

        // Every date gets its own fragment in the vertical daysContainer.
        for (Map.Entry<String, JSONArray> entry : pendingDays.entrySet()) {
            String date = entry.getKey();
            ForecastDayFragment day =
                    ForecastDayFragment.newInstance(date, entry.getValue());

            transaction.add(R.id.daysContainer, day, "forecast-" + date);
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
                windByTime.put(times.getString(i), new double[]{
                        speeds.optDouble(i),
                        directions.optDouble(i)
                });
            }
        } catch (IOException | JSONException error) {
            // Waves can still display if the separate wind request fails.
            Log.w("SurfCast", "Could not load wind", error);
        }

        return windByTime;
    }

    // Download one API response and return its "hourly" JSON object.
    private JSONObject fetchHourlyForecast(String endpoint)
            throws IOException, JSONException {
        HttpURLConnection connection =
                (HttpURLConnection) new URL(endpoint).openConnection();

        try {
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);

            int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IOException("Forecast request returned HTTP " + code);
            }

            StringBuilder response = new StringBuilder();

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                            connection.getInputStream(), StandardCharsets.UTF_8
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