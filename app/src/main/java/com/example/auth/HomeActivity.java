package com.example.auth;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

public class HomeActivity extends AppCompatActivity {

    private final String[] beaches = {
            "Haifa - Carmel",
            "Sdot Yam",
            "Beit Yanai",
            "Herzliya",
            "Tel Aviv",
            "Ashdod"
    };

    private TextView favoriteText;
    private Button setFavoriteButton;
    private Button openFavoriteButton;

    private DatabaseReference favoriteRef;
    private ValueEventListener favoriteListener;

    private String favoriteBeach;
    private boolean saving = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (v, insets) -> {

                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    int padding = (int) (
                            24 * getResources().getDisplayMetrics().density
                    );

                    v.setPadding(
                            bars.left + padding,
                            bars.top + padding,
                            bars.right + padding,
                            bars.bottom + padding
                    );

                    return insets;
                }
        );

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            openLogin();
            return;
        }

        // Connect Java variables to XML views
        favoriteText = findViewById(R.id.favoriteText);
        setFavoriteButton = findViewById(R.id.setFavoriteButton);
        openFavoriteButton = findViewById(R.id.openFavoriteButton);

        Button surfSpotsButton = findViewById(R.id.surfSpotsButton);
        Button logoutButton = findViewById(R.id.logoutButton);

        // Each account has its own favourite beach
        favoriteRef = FBref.refUsers
                .child(user.getUid())
                .child("favoriteBeach");

        // Choose favourite beach
        setFavoriteButton.setOnClickListener(v -> chooseBeach());

        // Open favourite beach forecast
        openFavoriteButton.setOnClickListener(v -> {

            if (favoriteBeach == null || favoriteBeach.isEmpty()) {
                return;
            }

            Intent intent =
                    new Intent(HomeActivity.this, BeachActivity.class);

            intent.putExtra("beachName", favoriteBeach);

            startActivity(intent);
        });

        // Open Surf Spots list
        surfSpotsButton.setOnClickListener(v -> {

            Intent intent =
                    new Intent(HomeActivity.this, SurfSpotsActivity.class);

            startActivity(intent);
        });

        // Log out
        logoutButton.setOnClickListener(v -> {

            stopListening();

            FirebaseAuth.getInstance().signOut();

            openLogin();
        });

        HomeScreenStyle.apply(this);
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (favoriteRef == null) {
            return;
        }

        favoriteText.setText("Loading favourite beach...");
        openFavoriteButton.setEnabled(false);

        favoriteListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                favoriteBeach =
                        snapshot.getValue(String.class);

                updateFavoriteDisplay();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                favoriteBeach = null;

                favoriteText.setText(
                        "Could not load favourite beach."
                );

                openFavoriteButton.setEnabled(false);

                Toast.makeText(
                        HomeActivity.this,
                        error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        favoriteRef.addValueEventListener(favoriteListener);
    }

    private void chooseBeach() {

        new AlertDialog.Builder(this)
                .setTitle("Choose your favourite beach")

                .setItems(
                        beaches,
                        (dialog, position) ->
                                saveFavorite(beaches[position])
                )

                .setNegativeButton("Cancel", null)

                .show();
    }

    private void saveFavorite(String beach) {

        saving = true;

        setFavoriteButton.setEnabled(false);
        openFavoriteButton.setEnabled(false);

        favoriteRef.setValue(beach)
                .addOnCompleteListener(this, task -> {

                    saving = false;

                    setFavoriteButton.setEnabled(true);

                    updateFavoriteDisplay();

                    if (task.isSuccessful()) {

                        Toast.makeText(
                                HomeActivity.this,
                                "Favourite beach saved!",
                                Toast.LENGTH_SHORT
                        ).show();

                    } else {

                        Toast.makeText(
                                HomeActivity.this,
                                "Could not save. Check your internet " +
                                        "connection and database rules.",
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    private void updateFavoriteDisplay() {

        boolean hasFavorite =
                favoriteBeach != null
                        && !favoriteBeach.trim().isEmpty();

        favoriteText.setText(
                hasFavorite
                        ? "Favourite beach: " + favoriteBeach
                        : "Choose your favourite beach"
        );

        openFavoriteButton.setEnabled(
                hasFavorite && !saving
        );
    }

    private void stopListening() {

        if (favoriteRef != null && favoriteListener != null) {

            favoriteRef.removeEventListener(favoriteListener);

            favoriteListener = null;
        }
    }

    @Override
    protected void onStop() {

        stopListening();

        super.onStop();
    }

    private void openLogin() {

        Intent intent =
                new Intent(this, MainActivity.class);

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }
}