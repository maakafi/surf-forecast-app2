package com.example.auth;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class BeachActivity extends AppCompatActivity {

    private LinearLayout forecastRows;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_beach);

        // Connect Java to XML
        TextView beachTitle = findViewById(R.id.beachTitle);
        forecastRows = findViewById(R.id.forecastRows);
        Button backButton = findViewById(R.id.backButton);

        // Get selected beach from SurfSpotsActivity or favourite beach
        String beachName = getIntent().getStringExtra("beachName");

        if (beachName != null) {
            beachTitle.setText(beachName);
        } else {
            beachTitle.setText("Beach Forecast");
        }

        /*
         * TEMPORARY FORECAST DATA
         *
         * These numbers are only here so we can build and test
         * the design.
         *
         * Later we will replace them with real forecast data.
         */

        addForecastRow(
                "06:00",
                "0.8 m",
                "7.0 s",
                "WNW 290°",
                6,
                "E",
                "95"
        );

        addForecastRow(
                "09:00",
                "0.9 m",
                "7.5 s",
                "WNW 285°",
                7,
                "E",
                "110"
        );

        addForecastRow(
                "12:00",
                "1.0 m",
                "8.0 s",
                "W 275°",
                11,
                "NW",
                "140"
        );

        addForecastRow(
                "15:00",
                "1.1 m",
                "8.5 s",
                "W 270°",
                15,
                "NW",
                "170"
        );

        addForecastRow(
                "18:00",
                "1.2 m",
                "9.0 s",
                "WNW 280°",
                15,
                "N",
                "210"
        );

        addForecastRow(
                "21:00",
                "1.1 m",
                "8.5 s",
                "WNW 285°",
                10,
                "NE",
                "175"
        );

        backButton.setOnClickListener(v -> finish());
    }


    private void addForecastRow(
            String time,
            String waveHeight,
            String period,
            String swellDirection,
            int windStrength,
            String windDirection,
            String swellEnergy) {

        // Entire horizontal row
        LinearLayout row = new LinearLayout(this);

        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout.LayoutParams rowParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        dp(70)
                );

        row.setLayoutParams(rowParams);
        row.setBackgroundColor(Color.WHITE);


        // TIME
        row.addView(
                createCell(
                        time,
                        70,
                        Color.WHITE,
                        Color.rgb(18, 57, 82)
                )
        );


        // WAVE HEIGHT - BLUE
        row.addView(
                createCell(
                        waveHeight,
                        120,
                        Color.rgb(81, 184, 232),
                        Color.WHITE
                )
        );


        // PERIOD
        row.addView(
                createCell(
                        period,
                        90,
                        Color.WHITE,
                        Color.rgb(18, 57, 82)
                )
        );


        // SWELL DIRECTION
        row.addView(
                createCell(
                        swellDirection,
                        120,
                        Color.WHITE,
                        Color.rgb(18, 57, 82)
                )
        );


        // WIND
        String windText =
                windStrength + " km/h\n" + windDirection;

        int windColor =
                getWindColor(windStrength);

        row.addView(
                createCell(
                        windText,
                        180,
                        windColor,
                        Color.WHITE
                )
        );


        // SWELL ENERGY
        row.addView(
                createCell(
                        swellEnergy,
                        130,
                        Color.WHITE,
                        Color.rgb(18, 57, 82)
                )
        );


        forecastRows.addView(row);


        // Small divider between hours
        TextView divider = new TextView(this);

        divider.setLayoutParams(
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(1)
                )
        );

        divider.setBackgroundColor(
                Color.rgb(225, 225, 225)
        );

        forecastRows.addView(divider);
    }


    private TextView createCell(
            String text,
            int widthDp,
            int backgroundColor,
            int textColor) {

        TextView cell = new TextView(this);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        dp(widthDp),
                        dp(70)
                );

        cell.setLayoutParams(params);

        cell.setGravity(Gravity.CENTER);

        cell.setText(text);
        cell.setTextSize(16);

        cell.setTextColor(textColor);
        cell.setBackgroundColor(backgroundColor);

        cell.setPadding(
                dp(4),
                dp(4),
                dp(4),
                dp(4)
        );

        return cell;
    }


    /*
     * Wind colors similar to the forecast example:
     *
     * Green = light wind
     * Orange = moderate wind
     * Red = strong wind
     */
    private int getWindColor(int windSpeed) {

        if (windSpeed <= 10) {

            return Color.rgb(
                    25,
                    195,
                    40
            );

        } else if (windSpeed <= 18) {

            return Color.rgb(
                    255,
                    145,
                    0
            );

        } else {

            return Color.rgb(
                    220,
                    60,
                    60
            );
        }
    }


    // Converts dp to pixels
    private int dp(int value) {

        return (int) (
                value *
                        getResources()
                                .getDisplayMetrics()
                                .density
        );
    }
}