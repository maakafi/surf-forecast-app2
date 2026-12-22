package com.example.auth;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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

    // Colors used throughout the forecast.
    private static final int INK = 0xFF10394B;
    private static final int MUTED = 0xFF536775;
    private static final int SEA = 0xFFEDF6FF;
    private static final int LINE = 0xFFDFE7ED;
    private static final int GREY = 0xFFF1F3F5;

    // Displayed when information is unavailable.
    private static final String NONE = "—";

    // Compass directions.
    private static final String[] COMPASS = {
            "N", "NNE", "NE", "ENE",
            "E", "ESE", "SE", "SSE",
            "S", "SSW", "SW", "WSW",
            "W", "WNW", "NW", "NNW"
    };

    private JSONArray rows;

    private LinearLayout card, header, details;

    private TextView chevron;

    private String summary;

    // Creates a new fragment for a specific forecast day.
    public static ForecastDayFragment newInstance(
            String date, JSONArray dayRows) {

        ForecastDayFragment f = new ForecastDayFragment();

        Bundle args = new Bundle();

        args.putString("date", date);
        args.putString("rows", dayRows.toString());

        f.setArguments(args);

        return f;
    }

    // Returns the date belonging to this fragment.
    public String getForecastDate() {
        return requireArguments().getString("date");
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        // Get the hourly forecast data.
        try {
            rows = new JSONArray(
                    requireArguments().getString("rows", "[]")
            );
        } catch (JSONException error) {
            rows = new JSONArray();
        }

        // Create the main forecast card.
        card = vertical();
        card.setClipToOutline(true);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);

        params.bottomMargin = dp(9);

        card.setLayoutParams(params);

        // Create the clickable header.
        header = new LinearLayout(requireContext());

        header.setGravity(Gravity.CENTER_VERTICAL);

        header.setPadding(
                dp(11), dp(8), dp(9), dp(8)
        );

        header.setMinimumHeight(dp(70));
        header.setFocusable(true);

        card.addView(header);

        // Get the current date in Israel.
        LocalDate date = LocalDate.parse(getForecastDate());

        LocalDate today = LocalDate.now(
                ZoneId.of("Asia/Jerusalem")
        );

        // Display Today, Tomorrow or the weekday.
        String day = date.equals(today) ? "Today" :
                date.equals(today.plusDays(1)) ? "Tomorrow" :
                        date.format(
                                DateTimeFormatter.ofPattern(
                                        "EEEE", Locale.ENGLISH
                                )
                        );

        String stamp = date.format(
                DateTimeFormatter.ofPattern(
                        "d MMM", Locale.ENGLISH
                )
        );

        // Find the 09:00 forecast for the closed card.
        JSONObject morning = null;

        for (int i = 0; i < rows.length(); i++) {

            JSONObject r = rows.optJSONObject(i);

            if (r != null &&
                    "09:00".equals(r.optString("hour"))) {

                morning = r;
                break;
            }
        }

        // Display surf height in 30 cm intervals.
        String surf = waveRange(morning);

        // Keep swell height in centimetres.
        String swell = cm(
                value(morning, "swellHeight")
        );

        // Create the date section.
        LinearLayout dateBox = vertical();

        dateBox.addView(
                text(day, 17, INK, true)
        );

        dateBox.addView(
                text(stamp + " · 09:00", 12, MUTED, false)
        );

        header.addView(
                dateBox,
                new LinearLayout.LayoutParams(0, -2, 1f)
        );

        // Add the forecast preview.
        preview("Surf (m)", surf, true);
        preview("Swell", swell, false);

        // Arrow indicating whether the fragment is open.
        chevron = text("▾", 18, INK, true);

        header.addView(chevron);

        // Container for the hourly forecast table.
        details = vertical();

        card.addView(details);

        summary = day + ", " + stamp
                + ", 09:00, surf in metres "
                + surf + ", swell " + swell;

        // Communicate with BeachActivity.
        BeachActivity activity =
                (BeachActivity) requireActivity();

        // Open or close the forecast when pressed.
        header.setOnClickListener(v ->
                activity.toggleForecastDay(getForecastDate())
        );

        setExpanded(
                activity.isDayExpanded(getForecastDate())
        );

        return card;
    }

    // Creates a small preview box in the day header.
    private void preview(
            String name,
            String number,
            boolean surf) {

        LinearLayout box = vertical();

        box.setGravity(Gravity.CENTER);

        box.setPadding(
                dp(7), dp(5), dp(7), dp(5)
        );

        if (surf) {
            box.setBackground(
                    round(0xFFE1F5FF, 0xFFE1F5FF, 9)
            );
        }

        box.addView(
                text(name, 12, MUTED, surf)
        );

        box.addView(
                text(number, surf ? 17 : 14, INK, surf)
        );

        header.addView(box);
    }

    // Opens or closes the hourly forecast.
    public void setExpanded(boolean expanded) {

        if (header == null) return;

        card.setBackground(
                round(
                        Color.WHITE,
                        expanded ? 0xFF087FAF : LINE,
                        14
                )
        );

        chevron.setText(expanded ? "▴" : "▾");

        header.setContentDescription(
                summary + (expanded ? ", collapse" : ", expand")
        );

        // Build the table only when needed.
        if (expanded && details.getChildCount() == 0) {
            buildHourlyTable();
        }

        details.setVisibility(
                expanded ? View.VISIBLE : View.GONE
        );
    }

    // Creates the complete hourly forecast table.
    private void buildHourlyTable() {

        LinearLayout table =
                new LinearLayout(requireContext());

        table.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        details.addView(
                table,
                new LinearLayout.LayoutParams(-1, -2)
        );

        // Fixed columns for time and wave height.
        LinearLayout fixed = vertical();

        table.addView(
                fixed,
                new LinearLayout.LayoutParams(-2, -2)
        );

        // Scrollable columns for wind and swell.
        HorizontalScrollView scroll =
                new HorizontalScrollView(requireContext());

        scroll.setFillViewport(true);
        scroll.setHorizontalScrollBarEnabled(true);

        table.addView(
                scroll,
                new LinearLayout.LayoutParams(0, -2, 1f)
        );

        LinearLayout other = vertical();

        scroll.addView(other);

        // Create the table headers.
        LinearLayout left = line(fixed, 42);
        LinearLayout right = line(other, 42);

        title(left, "Time", 46);
        title(left, "Wave height\n(m)", 100);

        title(right, "Wind", 74);
        title(right, "Wind from", 78);
        title(right, "Swell", 68);
        title(right, "Period", 64);
        title(right, "Swell from", 84);

        // Go through every forecast hour.
        for (int i = 0; i < rows.length(); i++) {

            JSONObject r = rows.optJSONObject(i);

            if (r == null) continue;

            left = line(fixed, 66);
            right = line(other, 66);

            // Read forecast values.
            double surf = value(r, "surfEstimate");
            double speed = value(r, "windSpeed");
            double wind = value(r, "windDirection");

            double swell = value(r, "swellHeight");
            double period = value(r, "swellPeriod");
            double from = value(r, "swellDirection");

            // Display the hour.
            String hour = r.optString("hour", NONE);

            if (hour.endsWith(":00")) {
                hour = hour.substring(0, hour.length() - 3);
            }

            cell(left, 46, 0xFFF9FAFB).addView(
                    text(hour, 14, MUTED, true)
            );



            String range = waveRange(r);

            LinearLayout waves =
                    cell(left, 100, waveColor(surf));

            TextView number =
                    text(range, 19, Color.WHITE, true);

            // Automatically resize text to fit the cell.
            number.setAutoSizeTextTypeUniformWithConfiguration(
                    12,
                    19,
                    1,
                    android.util.TypedValue.COMPLEX_UNIT_SP
            );

            number.setMaxLines(1);

            waves.addView(
                    number,
                    new LinearLayout.LayoutParams(-1, dp(40))
            );

            waves.setContentDescription(
                    NONE.equals(range)
                            ? "Wave height unavailable"
                            : "Wave height in metres " + range
            );

            // ----------------------------------------
            // WIND SPEED AND DIRECTION
            // ----------------------------------------

            LinearLayout windBox =
                    cell(right, 74, windColor(speed));

            arrow(windBox, wind, Color.WHITE);

            windBox.addView(
                    text(
                            Double.isFinite(speed)
                                    ? Math.round(speed) + " km/h"
                                    : NONE,
                            13,
                            Color.WHITE,
                            true
                    )
            );

            cell(right, 78, Color.WHITE).addView(
                    text(compass(wind), 15, INK, false)
            );

            // ----------------------------------------
            // SWELL HEIGHT
            // ----------------------------------------

            LinearLayout height = cell(right, 68, SEA);

            height.addView(
                    text(
                            Double.isFinite(swell)
                                    ? Long.toString(
                                    Math.round(swell * 100)
                            )
                                    : NONE,
                            17,
                            INK,
                            true
                    )
            );

            height.addView(
                    text("cm", 11, MUTED, false)
            );

            // ----------------------------------------
            // SWELL PERIOD
            // ----------------------------------------

            LinearLayout seconds = cell(right, 64, SEA);

            seconds.addView(
                    text(
                            Double.isFinite(period) && period > 0
                                    ? String.format(
                                    Locale.US,
                                    "%.1f",
                                    period
                            )
                                    : NONE,
                            17,
                            INK,
                            true
                    )
            );

            seconds.addView(
                    text("sec", 11, MUTED, false)
            );

            // ----------------------------------------
            // SWELL DIRECTION
            // ----------------------------------------

            LinearLayout direction = cell(right, 84, SEA);

            arrow(direction, from, INK);

            direction.addView(
                    text(compass(from), 13, INK, true)
            );
        }
    }

    // Creates a row in the forecast table.
    private LinearLayout line(
            LinearLayout parent,
            int height) {

        LinearLayout row =
                new LinearLayout(requireContext());

        row.setGravity(Gravity.CENTER_VERTICAL);

        row.setBackgroundColor(LINE);

        row.setPadding(0, 0, 0, dp(1));

        parent.addView(
                row,
                new LinearLayout.LayoutParams(
                        -1, scaled(height)
                )
        );

        return row;
    }

    // Creates an individual table cell.
    private LinearLayout cell(
            LinearLayout row,
            int width,
            int color) {

        LinearLayout box = vertical();

        box.setGravity(Gravity.CENTER);

        box.setBackgroundColor(color);

        box.setPadding(dp(2), 0, dp(2), 0);

        row.addView(
                box,
                new LinearLayout.LayoutParams(
                        scaled(width), -1, 1f
                )
        );

        return box;
    }

    // Creates a column title.
    private void title(
            LinearLayout row,
            String label,
            int width) {

        cell(row, width, GREY).addView(
                text(label, 12, INK, true)
        );
    }

    // Safely reads a number from the JSON data.
    private static double value(JSONObject r, String key) {

        double n = r == null
                ? Double.NaN
                : r.optDouble(key, Double.NaN);

        return Double.isFinite(n) && n >= 0
                ? n
                : Double.NaN;
    }

    // Converts metres to centimetres.
    private static String cm(double metres) {

        return Double.isFinite(metres)
                ? Math.round(metres * 100) + " cm"
                : NONE;
    }

    // ============================================
    // WAVE HEIGHT RANGE CALCULATION
    // ============================================

    private static String waveRange(JSONObject row) {

        // Get the estimated wave height.
        double surf = value(row, "surfEstimate");

        if (!Double.isFinite(surf)) {
            return NONE;
        }

        // Get the smallest and biggest model estimates.
        double low = value(row, "surfLow");
        double high = value(row, "surfHigh");

        // If only one estimate is available.
        if (!(low <= surf && surf <= high)) {
            return String.format(Locale.US, "%.1f", surf);
        }

        // Round to the nearest 10 cm.
        long min = Math.round(low * 10);
        long max = Math.round(high * 10);

        // Maximum difference of 50 cm.
        if (max - min > 5) {

            min = Math.max(min,
                    Math.min(Math.round(surf * 10 - 2.5), max - 5));

            max = min + 5;
        }

        // If both estimates are identical.
        if (min == max) {
            return String.format(Locale.US, "%.1f", min / 10.0);
        }

        // Display the final range.
        return String.format(
                Locale.US,
                "%.1f–%.1f",
                min / 10.0,
                max / 10.0
        );
    }

    // Converts degrees into compass directions.
    private static String compass(double degrees) {

        if (!Double.isFinite(degrees)
                || degrees < 0
                || degrees > 360) {

            return NONE;
        }

        return COMPASS[
                (int) Math.round(degrees / 22.5) % 16
                ];
    }

    // Draws an arrow showing the direction of travel.
    private void arrow(
            LinearLayout parent,
            double from,
            int color) {

        if (NONE.equals(compass(from))) return;

        View icon = new View(requireContext()) {

            final Paint paint =
                    new Paint(Paint.ANTI_ALIAS_FLAG);

            final Path path = new Path();

            @Override
            protected void onDraw(Canvas canvas) {

                float w = getWidth();
                float h = getHeight();

                paint.setColor(color);

                path.reset();

                path.moveTo(w * .5f, h * .93f);
                path.lineTo(w * .12f, h * .16f);
                path.lineTo(w * .5f, h * .32f);
                path.lineTo(w * .88f, h * .16f);

                path.close();

                canvas.drawPath(path, paint);
            }
        };

        icon.setRotation((float) from);

        parent.addView(
                icon,
                new LinearLayout.LayoutParams(
                        dp(24), dp(24)
                )
        );
    }

    // Changes the background color according to wave height.
    private static int waveColor(double metres) {

        if (!Double.isFinite(metres)) return 0xFF657886;

        if (metres < 0.60) return 0xFF008BC9;

        if (metres < 0.80) return 0xFF007BB6;

        if (metres < 1.00) return 0xFF006B9D;

        if (metres < 1.20) return 0xFF00577F;

        return 0xFF00384F;
    }

    // Changes the background color according to wind speed.
    private static int windColor(double speed) {

        if (!Double.isFinite(speed)) return 0xFF657886;

        // Weak wind.
        if (speed <= 10) return 0xFF087965;

        // Moderate wind.
        if (speed < 25) return 0xFFD16A00;

        // Strong wind.
        return 0xFFB82025;
    }

    // Creates a reusable TextView.
    private TextView text(
            String value,
            int size,
            int color,
            boolean bold) {

        TextView t = new TextView(requireContext());

        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);

        if (bold) {
            t.setTypeface(
                    Typeface.DEFAULT,
                    Typeface.BOLD
            );
        }

        return t;
    }

    // Creates a vertical LinearLayout.
    private LinearLayout vertical() {

        LinearLayout box =
                new LinearLayout(requireContext());

        box.setOrientation(LinearLayout.VERTICAL);

        return box;
    }

    // Creates a rounded background.
    private GradientDrawable round(
            int fill,
            int border,
            int radius) {

        GradientDrawable bg = new GradientDrawable();

        bg.setColor(fill);
        bg.setCornerRadius(dp(radius));
        bg.setStroke(dp(1), border);

        return bg;
    }

    // Adjusts sizes according to the user's font settings.
    private int scaled(int value) {

        float scale =
                getResources().getConfiguration().fontScale;

        return dp(
                Math.round(
                        value * Math.max(
                                1f,
                                Math.min(1.25f, scale)
                        )
                )
        );
    }

    // Converts dp into screen pixels.
    private int dp(int value) {

        return Math.round(
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    // Clear view references when the fragment view is destroyed.
    @Override
    public void onDestroyView() {

        super.onDestroyView();

        card = null;
        header = null;
        details = null;
        chevron = null;
    }
}