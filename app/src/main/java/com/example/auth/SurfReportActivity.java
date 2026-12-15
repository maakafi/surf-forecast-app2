package com.example.auth;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.json.JSONException;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

public class SurfReportActivity extends AppCompatActivity {

    // BeachActivity uses this key when it opens the report screen.
    public static final String EXTRA_BEACH_NAME = "beachName";

    private static final String TAG = "SurfCast";
    private static final String STATE_SESSION_TIME = "sessionTime";
    private static final TimeZone ISRAEL = TimeZone.getTimeZone("Asia/Jerusalem");

    private final Calendar sessionTime = Calendar.getInstance(ISRAEL);

    private String beachName;
    private Button sessionTimeButton;
    private Button saveButton;
    private EditText heightInput;
    private RadioGroup surfaceGroup;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_surf_report);

        beachName = getIntent().getStringExtra(EXTRA_BEACH_NAME);

        if (beachName == null || beachName.trim().isEmpty()) {
            Toast.makeText(this, "Open a beach before reporting conditions.",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Connect the Java code to the controls in activity_surf_report.xml.
        TextView beachNameView = findViewById(R.id.reportBeachName);
        sessionTimeButton = findViewById(R.id.sessionTimeButton);
        saveButton = findViewById(R.id.saveReportButton);
        Button resetButton = findViewById(R.id.resetForecastButton);
        heightInput = findViewById(R.id.observedWaveHeight);
        surfaceGroup = findViewById(R.id.surfaceConditions);

        beachNameView.setText(beachName);

        // Restore the selected session time after screen rotation.
        if (savedInstanceState != null
                && savedInstanceState.containsKey(STATE_SESSION_TIME)) {
            sessionTime.setTimeInMillis(
                    savedInstanceState.getLong(STATE_SESSION_TIME)
            );
        }

        updateTimeLabel();

        sessionTimeButton.setOnClickListener(view -> chooseSessionTime());
        saveButton.setOnClickListener(view -> saveSurfReport());
        resetButton.setOnClickListener(view -> confirmReset());

        findViewById(R.id.reportBackButton)
                .setOnClickListener(view -> finish());
    }

    // Get the profile for the account that is signed in and the beach on screen.
    private PersonalWaveForecast getProfile() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            Toast.makeText(this, "Sign in to manage your surf reports.",
                    Toast.LENGTH_SHORT).show();
            return null;
        }

        return new PersonalWaveForecast(this, user.getUid(), beachName);
    }

    private void saveSurfReport() {
        PersonalWaveForecast profile = getProfile();
        if (profile == null) return;

        // Accept wave heights written as either 0.8 or 0,8 metres.
        String input = heightInput.getText().toString().trim().replace(',', '.');
        double observedHeight;

        try {
            observedHeight = Double.parseDouble(input);
        } catch (NumberFormatException error) {
            heightInput.setError("Enter a wave height in metres, for example 0.8");
            heightInput.requestFocus();
            return;
        }

        if (!Double.isFinite(observedHeight) || observedHeight < 0) {
            heightInput.setError("Enter zero or a positive wave height");
            heightInput.requestFocus();
            return;
        }

        int selectedId = surfaceGroup.getCheckedRadioButtonId();

        if (selectedId == -1) {
            Toast.makeText(this, "Choose the water surface condition.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        long sessionMillis = sessionTime.getTimeInMillis();

        if (sessionMillis > System.currentTimeMillis()) {
            Toast.makeText(this, "Choose a time when you already surfed.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        RadioButton selectedSurface = findViewById(selectedId);
        String surface = selectedSurface.getText().toString();

        // Group reports by calendar day at the beach.
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        dateFormat.setTimeZone(ISRAEL);
        String localDate = dateFormat.format(sessionTime.getTime());

        saveButton.setEnabled(false);

        try {
            boolean matched = profile.saveReport(
                    sessionMillis, localDate, observedHeight, surface
            );

            String message = matched
                    ? "Report saved and matched to your earlier forecast."
                    : "Report saved. No earlier forecast was recorded for this hour.";

            Toast.makeText(this, message, Toast.LENGTH_LONG).show();

            // BeachActivity refreshes the personal adjustment when it resumes.
            finish();

        } catch (JSONException | IllegalStateException error) {
            Log.e(TAG, "Could not save surf report", error);
            saveButton.setEnabled(true);
            Toast.makeText(this, "Could not save the report. Please try again.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmReset() {
        PersonalWaveForecast profile = getProfile();
        if (profile == null) return;

        // Name the beach and explain the deletion before asking for confirmation.
        new AlertDialog.Builder(this)
                .setTitle("Reset your forecast for " + beachName + "?")
                .setMessage(
                        "This deletes your saved surf reports for this beach "
                                + "on this device and resets your wave adjustment to zero."
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset", (dialog, which) -> {
                    profile.resetReports();

                    Toast.makeText(this, "Forecast reset for " + beachName,
                            Toast.LENGTH_SHORT).show();

                    // Return to the forecast, which will use the original wave heights.
                    finish();
                })
                .show();
    }

    private void chooseSessionTime() {
        // Pick the session date first, then the time on that date.
        DatePickerDialog datePicker = new DatePickerDialog(
                this,
                (dateView, year, month, day) -> {
                    TimePickerDialog timePicker = new TimePickerDialog(
                            this,
                            (timeView, hour, minute) -> {
                                Calendar selected = Calendar.getInstance(ISRAEL);
                                selected.clear();
                                selected.set(year, month, day, hour, minute);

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

        // The picker uses the phone's calendar. Give it today's Israel date
        // as the final selectable day, including when the phone is abroad.
        Calendar israelToday = Calendar.getInstance(ISRAEL);
        Calendar pickerLimit = Calendar.getInstance();

        pickerLimit.set(
                israelToday.get(Calendar.YEAR),
                israelToday.get(Calendar.MONTH),
                israelToday.get(Calendar.DAY_OF_MONTH),
                23, 59, 59
        );

        datePicker.getDatePicker().setMaxDate(pickerLimit.getTimeInMillis());
        datePicker.show();
    }

    private void updateTimeLabel() {
        DateFormat format = DateFormat.getDateTimeInstance(
                DateFormat.MEDIUM, DateFormat.SHORT
        );
        format.setTimeZone(ISRAEL);

        sessionTimeButton.setText(
                format.format(sessionTime.getTime()) + " · Israel time"
        );
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_SESSION_TIME, sessionTime.getTimeInMillis());
    }
}