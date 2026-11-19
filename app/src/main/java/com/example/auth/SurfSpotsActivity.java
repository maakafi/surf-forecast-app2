package com.example.auth;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;

import androidx.appcompat.app.AppCompatActivity;

public class SurfSpotsActivity extends AppCompatActivity {

    private final String[] beaches = {

            "Haifa - Carmel",
            "Sdot Yam",
            "Beit Yanai",
            "Netanya",
            "Herzliya",
            "Tel Aviv",
            "Bat Yam",
            "Palmachim",
            "Ashdod",
            "Ashkelon"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_surf_spots);


        ListView beachList = findViewById(R.id.beachList);
        Button backButton = findViewById(R.id.backButton);


        // Creates the visible beach list
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                beaches
        );

        beachList.setAdapter(adapter);


        // When a beach is pressed
        beachList.setOnItemClickListener(
                (parent, view, position, id) -> {

                    String selectedBeach = beaches[position];

                    Intent intent = new Intent(
                            SurfSpotsActivity.this,
                            BeachActivity.class
                    );

                    intent.putExtra(
                            "beachName",
                            selectedBeach
                    );

                    startActivity(intent);
                });


        // Back to Home
        backButton.setOnClickListener(v -> finish());
    }
}