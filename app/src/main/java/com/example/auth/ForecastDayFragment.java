package com.example.auth;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class ForecastDayFragment extends Fragment {

    // These colors are used throughout the forecast cards.
    private static final int INK = Color.rgb(16, 57, 75);
    private static final int MUTED = Color.rgb(75, 99, 111);
    private static final int BLUE = Color.rgb(0, 102, 141);
    private static final int PALE_BLUE = Color.rgb(230, 246, 250);
    private static final int LINE = Color.rgb(208, 223, 228);
    private static final String MISSING = "—";

    private static final ZoneId ISRAEL_TIME = ZoneId.of("Asia/Jerusalem");

    private static final DateTimeFormatter WEEKDAY =
            DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH);

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

    private static final String[] WIND_LABELS =
            {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    private static final String[] WIND_ARROWS =
            {"↓", "↙", "←", "↖", "↑", "↗", "→", "↘"};

    // Put wind beside wave height so the most useful columns appear first.
    private static final String[] HEADINGS =
            {"Time", "Waves", "Wind", "Period", "Swell dir.", "Swell energy"};

    private static final int[] WIDTHS = {58, 70, 100, 66, 82, 92};

    private LinearLayout card;
    private LinearLayout dayHeader;
    private LinearLayout details;
    private TextView expandArrow;
    private JSONArray rows;
    private String accessibleSummary;

    // BeachActivity uses this method to create one card per date.
    public static ForecastDayFragment newInstance(String date, JSONArray dayRows) {
        ForecastDayFragment fragment = new ForecastDayFragment();

        Bundle args = new Bundle();
        args.putString("date", date);
        args.putString("rows", dayRows.toString());
        fragment.setArguments(args);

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

        card = new LinearLayout(requireContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClipToOutline(true);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cardParams.bottomMargin = dp(9);
        card.setLayoutParams(cardParams);

        // The entire header is tappable, including the date and wave height.
        dayHeader = new LinearLayout(requireContext());
        dayHeader.setOrientation(LinearLayout.HORIZONTAL);
        dayHeader.setGravity(Gravity.CENTER_VERTICAL);
        dayHeader.setMinimumHeight(dp(70));
        dayHeader.setPadding(dp(14), dp(9), dp(12), dp(9));
        dayHeader.setFocusable(true);
        dayHeader.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.rgb(218, 237, 242)), null, null
        ));
        card.addView(dayHeader);

        LocalDate forecastDate = LocalDate.parse(getForecastDate());
        String dayName = getDayName(forecastDate);
        String dateLabel = forecastDate.format(DATE);

        // The date takes the available space on the left.
        LinearLayout dateGroup = new LinearLayout(requireContext());
        dateGroup.setOrientation(LinearLayout.VERTICAL);
        dayHeader.addView(dateGroup, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ));

        dateGroup.addView(label(dayName, 17, INK, true));
        dateGroup.addView(label(dateLabel, 13, MUTED, false));

        // On the right, show the range from this day's combined wave forecasts.
        String waveRange = getWaveRange();

        LinearLayout waveGroup = new LinearLayout(requireContext());
        waveGroup.setOrientation(LinearLayout.VERTICAL);
        waveGroup.setGravity(Gravity.END);
        dayHeader.addView(waveGroup);

        waveGroup.addView(label(waveRange, 19, BLUE, true));
        waveGroup.addView(label("Wave height", 12, MUTED, false));

        expandArrow = label("▾", 18, BLUE, true);
        expandArrow.setPadding(dp(10), 0, 0, 0);
        dayHeader.addView(expandArrow);

        details = new LinearLayout(requireContext());
        details.setOrientation(LinearLayout.VERTICAL);
        card.addView(details);

        accessibleSummary = dayName + ", " + dateLabel + ", waves " + waveRange;

        BeachActivity activity = (BeachActivity) requireActivity();
        dayHeader.setOnClickListener(view ->
                activity.toggleForecastDay(getForecastDate()));

        setExpanded(activity.isDayExpanded(getForecastDate()));
        return card;
    }

    // Use the beach's time zone so "Today" matches the forecast dates.
    private String getDayName(LocalDate date) {
        LocalDate today = LocalDate.now(ISRAEL_TIME);

        if (date.equals(today)) return "Today";
        if (date.equals(today.plusDays(1))) return "Tomorrow";

        return date.format(WEEKDAY);
    }

    private String getWaveRange() {
        double low = Double.POSITIVE_INFINITY;
        double high = Double.NEGATIVE_INFINITY;

        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;

            double height = row.optDouble("height", Double.NaN);
            if (Double.isFinite(height)) {
                low = Math.min(low, height);
                high = Math.max(high, height);
            }
        }

        if (!Double.isFinite(low)) return MISSING;

        String minimum = String.format(Locale.US, "%.1f", low);
        String maximum = String.format(Locale.US, "%.1f", high);

        if (minimum.equals(maximum)) return minimum + " m";
        return minimum + "–" + maximum + " m";
    }

    // BeachActivity calls this for every card when the selected day changes.
    public void setExpanded(boolean expanded) {
        if (dayHeader == null) return;

        card.setBackground(rounded(Color.WHITE, expanded ? BLUE : LINE, 14));
        expandArrow.setText(expanded ? "▴" : "▾");
        dayHeader.setContentDescription(accessibleSummary
                + (expanded ? ", collapse hourly forecast" : ", expand hourly forecast"));

        // Build each table once. Further taps just show or hide it.
        if (expanded && details.getChildCount() == 0) {
            buildHourlyTable();
        }

        details.setVisibility(expanded ? View.VISIBLE : View.GONE);
    }

    private void buildHourlyTable() {
        // The table can scroll sideways independently of the vertical day list.
        HorizontalScrollView scroll = new HorizontalScrollView(requireContext());
        scroll.setFillViewport(true);
        scroll.setHorizontalScrollBarEnabled(true);
        details.addView(scroll);

        LinearLayout table = new LinearLayout(requireContext());
        table.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(table);

        LinearLayout heading = new LinearLayout(requireContext());
        heading.setBackgroundColor(PALE_BLUE);
        table.addView(heading);

        for (int column = 0; column < HEADINGS.length; column++) {
            addCell(heading, HEADINGS[column], column, true);
        }

        for (int i = 0; i < rows.length(); i++) {
            JSONObject data = rows.optJSONObject(i);
            if (data == null) continue;

            LinearLayout row = new LinearLayout(requireContext());
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundColor(i % 2 == 0
                    ? Color.WHITE : Color.rgb(246, 250, 251));
            table.addView(row);

            addCell(row, data.optString("hour", MISSING), 0, false);
            addCell(row, formatValue(data, "height", "%.1f m"), 1, false);
            addWindCell(row, data);
            addCell(row, formatValue(data, "period", "%.1f s"), 3, false);
            addCell(row, formatValue(data, "swellDirection", "%.0f°"), 4, false);
            addCell(row, MISSING, 5, false);
        }
    }

    private void addCell(
            LinearLayout row, String value, int column, boolean heading
    ) {
        boolean emphasize = !heading && column == 1;
        int color = heading ? MUTED : (emphasize ? BLUE : INK);

        TextView cell = label(value, heading ? 12 : 14, color, heading || emphasize);
        cell.setGravity(Gravity.CENTER);
        cell.setMinimumHeight(dp(heading ? 40 : 52));
        row.addView(cell, new LinearLayout.LayoutParams(
                dp(WIDTHS[column]), ViewGroup.LayoutParams.WRAP_CONTENT
        ));
    }

    private void addWindCell(LinearLayout row, JSONObject data) {
        double speed = data.optDouble("windSpeed", Double.NaN);
        double direction = data.optDouble("windDirection", Double.NaN);

        String text = MISSING;
        int background = Color.rgb(234, 239, 241);

        if (Double.isFinite(speed)) {
            int roundedSpeed = (int) Math.round(speed);
            text = roundedSpeed + " km/h";

            if (roundedSpeed <= 10) {
                background = Color.rgb(215, 240, 226);
            } else if (roundedSpeed <= 18) {
                background = Color.rgb(255, 235, 200);
            } else {
                background = Color.rgb(251, 216, 212);
            }
        }

        if (Double.isFinite(direction)) {
            int sector = Math.floorMod((int) Math.round(direction / 45.0), 8);
            text += "\n" + WIND_LABELS[sector] + " " + WIND_ARROWS[sector];
        }

        // The colored label sits inside a fixed-width column for alignment.
        LinearLayout holder = new LinearLayout(requireContext());
        holder.setGravity(Gravity.CENTER);
        holder.setMinimumHeight(dp(52));
        row.addView(holder, new LinearLayout.LayoutParams(
                dp(WIDTHS[2]), ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        TextView wind = label(text, 12, INK, true);
        wind.setGravity(Gravity.CENTER);
        wind.setPadding(dp(7), dp(3), dp(7), dp(3));
        wind.setBackground(rounded(background, background, 7));
        holder.addView(wind);
    }

    private String formatValue(JSONObject row, String key, String pattern) {
        double value = row.optDouble(key, Double.NaN);
        return Double.isFinite(value)
                ? String.format(Locale.US, pattern, value)
                : MISSING;
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(requireContext());
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);

        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);

        return view;
    }

    // Draw rounded backgrounds in Java without additional drawable files.
    private GradientDrawable rounded(int fill, int border, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radiusDp));
        drawable.setStroke(dp(1), border);
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        card = null;
        dayHeader = null;
        details = null;
        expandArrow = null;
    }
}