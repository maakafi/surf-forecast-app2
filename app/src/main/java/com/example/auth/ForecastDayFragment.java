package com.example.auth;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// One instance of this fragment displays one forecast day.
public class ForecastDayFragment extends Fragment {

    private static final String MISSING = "—";
    private static final int DARK_BLUE = Color.rgb(18, 57, 82);
    private static final int LIGHT_BLUE = Color.rgb(225, 241, 250);

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);

    // Each heading and the values below it use the same width.
    private static final int[] WIDTHS = {64, 80, 76, 90, 105, 95};

    private static final String[] WIND_LABELS =
            {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    private static final String[] WIND_ARROWS =
            {"↓", "↙", "←", "↖", "↑", "↗", "→", "↘"};

    private Button dayButton;
    private LinearLayout details;
    private JSONArray rows;
    private String summary;

    // BeachActivity calls this to give a new fragment its date and hourly rows.
    // Arguments also allow Android to restore the data after screen rotation.
    public static ForecastDayFragment newInstance(String date, JSONArray dayRows) {
        ForecastDayFragment fragment = new ForecastDayFragment();

        Bundle arguments = new Bundle();
        arguments.putString("date", date);
        arguments.putString("rows", dayRows.toString());
        fragment.setArguments(arguments);

        return fragment;
    }

    public String getForecastDate() {
        return requireArguments().getString("date");
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        try {
            rows = new JSONArray(requireArguments().getString("rows", "[]"));
        } catch (JSONException error) {
            rows = new JSONArray();
        }

        // Build a white card containing a day button and an expandable table.
        LinearLayout card = new LinearLayout(requireContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(2), dp(2), dp(2), dp(2));

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cardParams.bottomMargin = dp(8);
        card.setLayoutParams(cardParams);

        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.WHITE);
        background.setCornerRadius(dp(10));
        background.setStroke(dp(1), Color.rgb(198, 218, 230));
        card.setBackground(background);

        // The summary button stays visible when the hourly table is closed.
        dayButton = new Button(requireContext());
        dayButton.setAllCaps(false);
        dayButton.setTextColor(DARK_BLUE);
        dayButton.setTextSize(16);
        dayButton.setMinHeight(dp(52));
        dayButton.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        dayButton.setPadding(dp(12), dp(6), dp(12), dp(6));
        dayButton.setBackgroundColor(Color.TRANSPARENT);
        card.addView(dayButton);

        String dateLabel = LocalDate.parse(getForecastDate()).format(DATE_FORMAT);
        summary = dateLabel + "   ·   " + getWaveSummary();

        details = new LinearLayout(requireContext());
        details.setOrientation(LinearLayout.VERTICAL);
        card.addView(details);

        // The activity tracks which day is open, so tapping this card can
        // also close the previously opened card.
        BeachActivity activity = (BeachActivity) requireActivity();
        dayButton.setOnClickListener(view ->
                activity.toggleForecastDay(getForecastDate()));

        setExpanded(activity.isDayExpanded(getForecastDate()));
        return card;
    }

    // Find the lowest and highest wave heights among this day's displayed hours.
    private String getWaveSummary() {
        double minimum = Double.POSITIVE_INFINITY;
        double maximum = Double.NEGATIVE_INFINITY;

        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;

            double height = row.optDouble("height", Double.NaN);
            if (Double.isFinite(height)) {
                minimum = Math.min(minimum, height);
                maximum = Math.max(maximum, height);
            }
        }

        if (!Double.isFinite(minimum)) return "Waves " + MISSING;

        String low = String.format(Locale.US, "%.1f", minimum);
        String high = String.format(Locale.US, "%.1f", maximum);

        if (low.equals(high)) return "Waves " + low + " m";
        return "Waves " + low + "–" + high + " m";
    }

    public void setExpanded(boolean expanded) {
        if (dayButton == null || details == null) return;

        dayButton.setText(summary + (expanded ? "   ▴" : "   ▾"));
        dayButton.setContentDescription(
                summary + (expanded ? ", collapse hourly forecast"
                        : ", expand hourly forecast")
        );

        // Create the table on the first tap. Later taps reuse the same table.
        if (expanded && details.getChildCount() == 0) {
            buildHourlyTable();
        }

        details.setVisibility(expanded ? View.VISIBLE : View.GONE);
    }

    private void buildHourlyTable() {
        // Swipe sideways inside the open card to see its remaining columns.
        HorizontalScrollView scroll = new HorizontalScrollView(requireContext());
        details.addView(scroll);

        LinearLayout table = new LinearLayout(requireContext());
        table.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(table);

        addTableRow(table, new String[]{
                "Time", "Waves", "Period", "Swell dir.", "Wind", "Swell energy"
        }, true, -1);

        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;

            double speed = row.optDouble("windSpeed", Double.NaN);
            double direction = row.optDouble("windDirection", Double.NaN);

            int roundedSpeed = Double.isFinite(speed) ? (int) Math.round(speed) : -1;
            String windText = roundedSpeed < 0 ? MISSING : roundedSpeed + " km/h";

            if (Double.isFinite(direction)) {
                // Wind direction is measured in degrees. Round to the nearest
                // of eight compass directions, each covering 45 degrees.
                int sector = Math.floorMod((int) Math.round(direction / 45.0), 8);
                windText += "\n" + WIND_LABELS[sector] + " " + WIND_ARROWS[sector];
            }

            addTableRow(table, new String[]{
                    row.optString("hour", MISSING),
                    formatValue(row, "height", "%.1f m"),
                    formatValue(row, "period", "%.1f s"),
                    formatValue(row, "swellDirection", "%.0f°"),
                    windText,
                    MISSING  // Swell energy is not calculated in this version.
            }, false, roundedSpeed);
        }
    }

    private void addTableRow(
            LinearLayout table, String[] values, boolean heading, int windSpeed
    ) {
        LinearLayout line = new LinearLayout(requireContext());
        line.setOrientation(LinearLayout.HORIZONTAL);
        table.addView(line);

        for (int column = 0; column < values.length; column++) {
            TextView cell = new TextView(requireContext());
            cell.setLayoutParams(new LinearLayout.LayoutParams(
                    dp(WIDTHS[column]), dp(heading ? 42 : 52)
            ));
            cell.setGravity(Gravity.CENTER);
            cell.setTextSize(14);
            cell.setTextColor(DARK_BLUE);
            cell.setText(values[column]);

            if (heading) {
                cell.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                cell.setBackgroundColor(LIGHT_BLUE);
            } else if (column == 4 && windSpeed >= 0) {
                // The wind column changes color as wind speed increases.
                if (windSpeed <= 10) {
                    cell.setBackgroundColor(Color.rgb(204, 241, 210));
                } else if (windSpeed <= 18) {
                    cell.setBackgroundColor(Color.rgb(255, 224, 180));
                } else {
                    cell.setBackgroundColor(Color.rgb(255, 201, 198));
                }
            }

            line.addView(cell);
        }
    }

    private String formatValue(JSONObject row, String key, String pattern) {
        double value = row.optDouble(key, Double.NaN);
        return Double.isFinite(value)
                ? String.format(Locale.US, pattern, value)
                : MISSING;
    }

    // Convert layout sizes from dp to pixels for this phone.
    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        dayButton = null;
        details = null;
    }
}