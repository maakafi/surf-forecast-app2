package com.example.auth;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;

public class MainActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private EditText emailInput, passwordInput;
    private Button registerButton, loginButton;
    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (v, insets) -> {

                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    int padding = (int) (
                            24 * getResources().getDisplayMetrics().density
                    );

                    v.setPadding(
                            systemBars.left + padding,
                            systemBars.top + padding,
                            systemBars.right + padding,
                            systemBars.bottom + padding
                    );

                    return insets;
                }
        );

        auth = FirebaseAuth.getInstance();

        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        registerButton = findViewById(R.id.registerButton);
        loginButton = findViewById(R.id.loginButton);
        statusText = findViewById(R.id.statusText);

        registerButton.setOnClickListener(v -> authenticate(true));
        loginButton.setOnClickListener(v -> authenticate(false));
    }

    private void authenticate(boolean createAccount) {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email address");
            emailInput.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            passwordInput.setError("Enter your password");
            passwordInput.requestFocus();
            return;
        }

        registerButton.setEnabled(false);
        loginButton.setEnabled(false);
        statusText.setText("Please wait...");

        Task<AuthResult> task;

        if (createAccount) {
            task = auth.createUserWithEmailAndPassword(email, password);
        } else {
            task = auth.signInWithEmailAndPassword(email, password);
        }

        task.addOnCompleteListener(this, result -> {
            registerButton.setEnabled(true);
            loginButton.setEnabled(true);

            if (result.isSuccessful()) {
                passwordInput.setText("");

                String message = createAccount
                        ? "Account created! You are signed in."
                        : "Logged in successfully!";

                Toast.makeText(
                        MainActivity.this,
                        message,
                        Toast.LENGTH_LONG
                ).show();

                Intent intent = new Intent(
                        MainActivity.this,
                        HomeActivity.class
                );

                startActivity(intent);
                finish();

            } else {
                statusText.setText(createAccount
                        ? "Could not create account. Check your connection, "
                          + "email and password requirements. "
                          + "If already registered, tap Log in."
                        : "Login failed. Check your email, password "
                          + "and internet connection.");
            }
        });
    }
}