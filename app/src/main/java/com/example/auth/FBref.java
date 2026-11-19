package com.example.auth;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

public class FBref {

    public static final FirebaseDatabase FBDB =
            FirebaseDatabase.getInstance(
                    "https://auth123-a5bc8-default-rtdb.firebaseio.com"
            );

    public static final DatabaseReference refUsers =
            FBDB.getReference("Users");
}