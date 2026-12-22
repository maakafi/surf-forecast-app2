package com.example.auth;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class BeachActivity extends AppCompatActivity {

    private static final String TAG = "SurfCast";
    private static final String EXTRA_BEACH_ID = "beachId";
    private static final String EXTRA_BEACH_NAME = "beachName";
    private static final int FORECAST_DAYS = 5;

    private static final String[] WAVE_MODELS = {
            "ecmwf_wam025",
            "ncep_gfswave025",
            "dwd_gwam",
            "meteofrance_wave"
    };

    private static final List<String> DISPLAY_HOURS = Arrays.asList(
            "06:00", "09:00", "12:00", "15:00", "18:00", "21:00"
    );

    private TextView subtitle;
    private PersonalWaveForecast personalForecast;
    private String expandedDate;

    // Keep the model averages and automatic estimates available even without reports.
    // Personal surf estimates only go into copies made for display.
    private final Map<String, JSONArray> originalDays = new LinkedHashMap<>();

    // Reuse the cards on rotation, and refresh them after a new surf report.
    private String displayedCalibration;

    // Home and Surf Spots can use this method when they switch to beach IDs.
    public static Intent createIntent(Context context, Beach beach) {
        return new Intent(context, BeachActivity.class)
                .putExtra(EXTRA_BEACH_ID, beach.getId());
    }

    // The current Home and Surf Spots screens still send a beach name.
    // Both an ID and a saved name lead to the same Beach object.
    static Beach readBeach(Intent intent) {
        String key = intent.getStringExtra(EXTRA_BEACH_ID);
        if (key == null) {
            key = intent.getStringExtra(EXTRA_BEACH_NAME);
        }
        return BeachRepository.find(key);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_beach);

        TextView beachTitle = findViewById(R.id.beachTitle);
        Button reportButton = findViewById(R.id.reportConditionsButton);
        subtitle = findViewById(R.id.forecastSubtitle);

        findViewById(R.id.backButton).setOnClickListener(view -> finish());

        Beach beach = readBeach(getIntent());
        if (beach == null) {
            beachTitle.setText("Beach Forecast");
            reportButton.setEnabled(false);
            subtitle.setText("Choose a beach from Surf Spots.");
            return;
        }

        beachTitle.setText(beach.getName());

        // Keep using the original display name for existing on-device reports.
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            personalForecast = new PersonalWaveForecast(this, user.getUid(), beach.getName());
        }

        reportButton.setOnClickListener(view -> {
            Intent intent = new Intent(BeachActivity.this, SurfReportActivity.class);
            intent.putExtra(EXTRA_BEACH_ID, beach.getId());
            // Keep the report form working while it still reads the name.
            intent.putExtra(EXTRA_BEACH_NAME, beach.getName());
            startActivity(intent);
        });

        if (savedInstanceState != null) {
            expandedDate = savedInstanceState.getString("expandedDate");

            // Restore original rows after rotation so they can still be personalized.
            Bundle rows = savedInstanceState.getBundle("swellEnergyRowsV1");
            List<String> dates = savedInstanceState.getStringArrayList("forecastDates");

            if (rows != null && dates != null) {
                try {
                    for (String date : dates) {
                        originalDays.put(date, new JSONArray(rows.getString(date)));
                    }
                } catch (JSONException error) {
                    originalDays.clear();
                    Log.w(TAG, "Could not restore forecast rows", error);
                }
            }

            if (!originalDays.isEmpty()) {
                // Android also restores our existing ForecastDayFragments.
                if (getSupportFragmentManager()
                        .findFragmentByTag("forecast-" + dates.get(0)) != null) {
                    displayedCalibration = savedInstanceState.getString("displayedCalibration");
                }
                return;
            }
        }

        subtitle.setText("Loading 5-day forecast…");
        new Thread(() -> loadForecast(beach)).start();
    }

    @Override
    protected void onResumeFragments() {
        super.onResumeFragments();

        // Returning from SurfReportActivity can change the personal estimate.
        displayForecast();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("expandedDate", expandedDate);
        outState.putString("displayedCalibration", displayedCalibration);

        Bundle rows = new Bundle();
        for (Map.Entry<String, JSONArray> entry : originalDays.entrySet()) {
            rows.putString(entry.getKey(), entry.getValue().toString());
        }

        outState.putBundle("swellEnergyRowsV1", rows);
        outState.putStringArrayList(
                "forecastDates", new java.util.ArrayList<>(originalDays.keySet())
        );
    }

    // Your existing ForecastDayFragment calls these two methods.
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

    private void loadForecast(Beach beach) {
        // Waves and wind use the coordinates from the same Beach object.
        // Unix timestamps match the wind, waves, and surf report to the same hour.
        String query = "?latitude=" + beach.getLatitude()
                + "&longitude=" + beach.getLongitude()
                + "&timezone=Asia%2FJerusalem"
                + "&timeformat=unixtime"
                + "&forecast_days=" + FORECAST_DAYS;

        try {
            String marineUrl = "https://marine-api.open-meteo.com/v1/marine"
                    + query
                    + "&cell_selection=sea"
                    + "&models=" + String.join(",", WAVE_MODELS)
                    + "&hourly=wave_height,wave_period,swell_wave_direction,"
                    + "swell_wave_height,swell_wave_period";

            JSONObject sea = fetchHourlyForecast(marineUrl);
            JSONArray times = sea.getJSONArray("time");

            JSONArray[] heightsByModel = new JSONArray[WAVE_MODELS.length];
            JSONArray[] swellByModel = new JSONArray[WAVE_MODELS.length];
            JSONArray[] periodByModel = new JSONArray[WAVE_MODELS.length];
            JSONArray[] directionByModel = new JSONArray[WAVE_MODELS.length];
            for (int i = 0; i < WAVE_MODELS.length; i++) {
                heightsByModel[i] = sea.optJSONArray("wave_height_" + WAVE_MODELS[i]);
                swellByModel[i] = sea.optJSONArray("swell_wave_height_" + WAVE_MODELS[i]);
                periodByModel[i] = sea.optJSONArray("swell_wave_period_" + WAVE_MODELS[i]);
                directionByModel[i] = sea.optJSONArray("swell_wave_direction_" + WAVE_MODELS[i]);
            }

            JSONArray periods = sea.optJSONArray("wave_period_ncep_gfswave025");
            JSONArray swellPeriods = sea.optJSONArray("swell_wave_period_ncep_gfswave025");
            JSONArray swellDirections =
                    sea.optJSONArray("swell_wave_direction_ncep_gfswave025");

            Map<Long, double[]> windByTime = loadWind(query);
            Map<String, JSONArray> days = new LinkedHashMap<>();
            JSONObject originalPredictions = new JSONObject();

            // Display times in Israel, even if the phone uses another time zone.
            TimeZone israel = TimeZone.getTimeZone("Asia/Jerusalem");
            SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            SimpleDateFormat hourFormat = new SimpleDateFormat("HH:mm", Locale.US);
            dateFormat.setTimeZone(israel);
            hourFormat.setTimeZone(israel);

            for (int i = 0; i < times.length(); i++) {
                long seconds = times.getLong(i);
                long millis = seconds * 1000L;
                double height = averageWaveHeight(heightsByModel, i);

                // Save every forecast hour for report matching, including
                // hours between the six times shown on a day card.
                if (Double.isFinite(height)) {
                    originalPredictions.put(Long.toString(millis), height);
                }

                Date instant = new Date(millis);
                String hour = hourFormat.format(instant);
                if (!DISPLAY_HOURS.contains(hour)) continue;

                String date = dateFormat.format(instant);
                JSONObject row = new JSONObject();
                row.put("hour", hour);
                putNumber(row, "height", height);

                // Some models only supply total sea height. Missing swell is not zero.
                putNumber(row, "swellHeight", averageWaveHeight(swellByModel, i));

                // Each calculation uses ONE model's swell at ONE time. Do not
                // pair an average height with another model's period or direction.
                SurfEstimator surf = new SurfEstimator(beach.getId());
                for (int m = 0; m < WAVE_MODELS.length; m++) {
                    surf.add(sample(swellByModel[m], i), sample(periodByModel[m], i),
                            sample(directionByModel[m], i));
                }
                putNumber(row, "surfEstimate", surf.surfMetres());
                putNumber(row, "swellEnergy", surf.energyJPerM2());
                putNumber(row, "shorePower", surf.shorePowerKwPerM());
                putNumber(row, "surfLow", surf.minMetres());
                putNumber(row, "surfHigh", surf.maxMetres());
                putNumber(row, "surfModels", surf.modelCount());

                // These GFS fields are for the optional detail columns only.
                if (swellPeriods != null) {
                    putNumber(row, "swellPeriod", swellPeriods.optDouble(i, Double.NaN));
                }

                if (periods != null) {
                    putNumber(row, "period", periods.optDouble(i, Double.NaN));
                }

                if (swellDirections != null) {
                    putNumber(row, "swellDirection",
                            swellDirections.optDouble(i, Double.NaN));
                }

                double[] wind = windByTime.get(seconds);
                if (wind != null) {
                    putNumber(row, "windSpeed", wind[0]);
                    putNumber(row, "windDirection", wind[1]);
                }

                days.computeIfAbsent(date, key -> new JSONArray()).put(row);
            }

            if (days.isEmpty()) throw new IOException("No forecast hours returned");

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;

                if (personalForecast != null) {
                    try {
                        // The helper keeps predictions for hours still in the future.
                        personalForecast.rememberForecasts(
                                originalPredictions, System.currentTimeMillis()
                        );
                    } catch (JSONException error) {
                        Log.w(TAG, "Could not save original predictions", error);
                    }
                }

                originalDays.clear();
                originalDays.putAll(days);
                displayedCalibration = null;
                displayForecast();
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

    private double averageWaveHeight(JSONArray[] heightsByModel, int index) {
        double total = 0;
        int count = 0;

        for (JSONArray heights : heightsByModel) {
            if (heights == null) continue;

            double height = heights.optDouble(index, Double.NaN);
            if (Double.isFinite(height) && height >= 0) {
                total += height;
                count++;
            }
        }

        return count == 0 ? Double.NaN : total / count;
    }

    private static double sample(JSONArray values, int i) {
        return values == null ? Double.NaN : values.optDouble(i, Double.NaN);
    }

    private void putNumber(JSONObject row, String key, double value)
            throws JSONException {
        if (Double.isFinite(value)) {
            row.put(key, value);
        }
    }

    private void displayForecast() {
        FragmentManager manager = getSupportFragmentManager();
        if (originalDays.isEmpty() || manager.isStateSaved()) return;

        SurfCalibration.Result fit = personalForecast == null
                ? new SurfCalibration().evaluate() : personalForecast.calibration();

        String guide = "09:00 preview · Tap a day and swipe for details";
        guide += "\nSurf is estimated from incoming swell.";
        if (fit.ready()) {
            guide += "\nYour report-based estimate is shown separately.";
        }
        subtitle.setText(guide);

        String key = fit.factor + "/" + fit.smallestSea + "/" + fit.largestSea;
        if (key.equals(displayedCalibration)) return;

        FragmentTransaction transaction = manager.beginTransaction();

        for (Fragment fragment : manager.getFragments()) {
            if (fragment instanceof ForecastDayFragment) {
                transaction.remove(fragment);
            }
        }

        try {
            for (Map.Entry<String, JSONArray> entry : originalDays.entrySet()) {
                String date = entry.getKey();

                // The existing personal factor was fitted to total sea height.
                // Keep it separate so it cannot rescale the new surf estimate.
                JSONArray displayRows = new JSONArray(entry.getValue().toString());

                for (int i = 0; i < displayRows.length(); i++) {
                    JSONObject row = displayRows.getJSONObject(i);
                    double original = row.optDouble("height", Double.NaN);

                    putNumber(row, "personalEstimate", fit.estimate(original));
                }

                ForecastDayFragment fragment =
                        ForecastDayFragment.newInstance(date, displayRows);

                transaction.add(R.id.daysContainer, fragment, "forecast-" + date);
            }

            transaction.commit();
            displayedCalibration = key;

        } catch (JSONException error) {
            Log.e(TAG, "Could not display day cards", error);
            subtitle.setText("Could not display the forecast.");
        }
    }

    private Map<Long, double[]> loadWind(String query) {
        Map<Long, double[]> windByTime = new HashMap<>();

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
                windByTime.put(times.getLong(i), new double[]{
                        speeds.optDouble(i, Double.NaN),
                        directions.optDouble(i, Double.NaN)
                });
            }
        } catch (IOException | JSONException error) {
            Log.w(TAG, "Could not load wind forecast", error);
        }

        return windByTime;
    }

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
                    new InputStreamReader(connection.getInputStream(),
                            StandardCharsets.UTF_8))) {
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
