package com.example.auth;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.text.DateFormat;
import java.util.Calendar;

public class SurfReportActivity extends AppCompatActivity {

    // Both activities use the same key when passing the beach name.
    public static final String EXTRA_BEACH_NAME = "beachName";

    private static final String STATE_SESSION_TIME = "sessionTime";

    // Start with the current time. The surfer can choose an earlier session.
    private final Calendar sessionTime = Calendar.getInstance();
    private Button sessionTimeButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_surf_report);

        // Read the beach name sent by BeachActivity.
        String beachName = getIntent().getStringExtra(EXTRA_BEACH_NAME);
        if (beachName == null || beachName.trim().isEmpty()) {
            Toast.makeText(this, "Open a beach before reporting conditions.",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        TextView beachNameView = findViewById(R.id.reportBeachName);
        beachNameView.setText(beachName);

        // Restore the selected session time if the phone rotates.
        if (savedInstanceState != null
                && savedInstanceState.containsKey(STATE_SESSION_TIME)) {
            sessionTime.setTimeInMillis(
                    savedInstanceState.getLong(STATE_SESSION_TIME)
            );
        }

        sessionTimeButton = findViewById(R.id.sessionTimeButton);
        updateTimeLabel();
        sessionTimeButton.setOnClickListener(view -> chooseSessionTime());

        findViewById(R.id.reportBackButton)
                .setOnClickListener(view -> finish());
    }

    private void chooseSessionTime() {
        // First choose the day, then choose the time on that day.
        DatePickerDialog datePicker = new DatePickerDialog(
                this,
                (dateView, year, month, day) -> {
                    TimePickerDialog timePicker = new TimePickerDialog(
                            this,
                            (timeView, hour, minute) -> {
                                Calendar selected = Calendar.getInstance();
                                selected.set(year, month, day, hour, minute, 0);
                                selected.set(Calendar.MILLISECOND, 0);

                                if (selected.getTimeInMillis() > System.currentTimeMillis()) {
                                    Toast.makeText(this,
                                            "Choose a time when you already surfed.",
                                            Toast.LENGTH_SHORT).show();
                                    return;
                                }

                                sessionTime.setTimeInMillis(selected.getTimeInMillis());
                                updateTimeLabel();
                            },
                            sessionTime.get(Calendar.HOUR_OF_DAY),
                            sessionTime.get(Calendar.MINUTE),
                            android.text.format.DateFormat.is24HourFormat(this)
                    );
                    timePicker.show();
                },
                sessionTime.get(Calendar.YEAR),
                sessionTime.get(Calendar.MONTH),
                sessionTime.get(Calendar.DAY_OF_MONTH)
        );

        datePicker.getDatePicker().setMaxDate(System.currentTimeMillis());
        datePicker.show();
    }

    private void updateTimeLabel() {
        DateFormat format = DateFormat.getDateTimeInstance(
                DateFormat.MEDIUM, DateFormat.SHORT
        );
        sessionTimeButton.setText(format.format(sessionTime.getTime()));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_SESSION_TIME, sessionTime.getTimeInMillis());
    }
}