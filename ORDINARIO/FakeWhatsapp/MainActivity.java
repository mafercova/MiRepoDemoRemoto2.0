package com.example.fakewhatsapp;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    private EditText emailInput;
    private EditText passwordInput;
    private EditText newPasswordConfirmationInput;
    private Button submitButton;
    private Button toggleButton;
    private Button recoveryButton;
    private Button signOutButton;
    private Button changePasswordButton;
    private TextView message;
    private TextView demoNotice;
    private SupabaseAuth auth;
    private boolean registerMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        auth = new SupabaseAuth(this);
        emailInput = findViewById(R.id.email_input);
        passwordInput = findViewById(R.id.password_input);
        newPasswordConfirmationInput = findViewById(R.id.new_password_confirmation_input);
        submitButton = findViewById(R.id.submit_button);
        toggleButton = findViewById(R.id.toggle_button);
        recoveryButton = findViewById(R.id.recovery_button);
        signOutButton = findViewById(R.id.sign_out_button);
        changePasswordButton = findViewById(R.id.change_password_button);
        message = findViewById(R.id.auth_message);
        demoNotice = findViewById(R.id.demo_notice);

        submitButton.setOnClickListener(v -> submit());
        toggleButton.setOnClickListener(v -> {
            registerMode = !registerMode;
            updateMode();
        });
        recoveryButton.setOnClickListener(v -> recover());
        signOutButton.setOnClickListener(v -> signOut());
        changePasswordButton.setOnClickListener(v -> changePassword());
        updateMode();
        if (auth.isSessionExpired()) {
            setBusy(true);
            auth.refreshSession(callback());
        }
    }

    private void submit() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        if (email.isEmpty() || password.length() < 6) {
            showMessage("Escribe un correo y una contraseña de al menos 6 caracteres.");
            return;
        }
        setBusy(true);
        SupabaseAuth.Callback callback = callback();
        if (registerMode) {
            auth.signUp(email, password, callback);
        } else {
            auth.signIn(email, password, callback);
        }
    }

    private void recover() {
        String email = emailInput.getText().toString().trim();
        String newPassword = passwordInput.getText().toString();
        if (email.isEmpty()) {
            showMessage("Escribe tu correo electrónico.");
            return;
        }
        if (newPassword.length() < 6) {
            showMessage("Escribe una nueva contraseña de al menos 6 caracteres.");
            return;
        }
        setBusy(true);
        auth.simulatePasswordRecovery(email, newPassword, callback());
    }

    private void signOut() {
        setBusy(true);
        auth.signOut(callback());
    }

    private void changePassword() {
        String newPassword = passwordInput.getText().toString();
        String confirmation = newPasswordConfirmationInput.getText().toString();
        if (newPassword.length() < 6) {
            showMessage("La nueva contraseña debe tener al menos 6 caracteres.");
            return;
        }
        if (!newPassword.equals(confirmation)) {
            showMessage("Las contraseñas no coinciden.");
            return;
        }
        setBusy(true);
        auth.changePassword(newPassword, callback());
    }

    private SupabaseAuth.Callback callback() {
        return new SupabaseAuth.Callback() {
            @Override
            public void onSuccess(String text) {
                setBusy(false);
                showMessage(text);
                updateMode();
                if (!auth.hasSession()) {
                    passwordInput.setText("");
                }
            }

            @Override
            public void onError(String text) {
                setBusy(false);
                showMessage(text);
                updateMode();
            }
        };
    }

    private void updateMode() {
        boolean loggedIn = auth.hasValidSession();
        emailInput.setVisibility(loggedIn ? View.GONE : View.VISIBLE);
        passwordInput.setVisibility(View.VISIBLE);
        newPasswordConfirmationInput.setVisibility(loggedIn ? View.VISIBLE : View.GONE);
        submitButton.setVisibility(loggedIn ? View.GONE : View.VISIBLE);
        toggleButton.setVisibility(loggedIn ? View.GONE : View.VISIBLE);
        recoveryButton.setVisibility(loggedIn || registerMode ? View.GONE : View.VISIBLE);
        demoNotice.setVisibility(loggedIn || registerMode ? View.GONE : View.VISIBLE);
        signOutButton.setVisibility(loggedIn ? View.VISIBLE : View.GONE);
        changePasswordButton.setVisibility(loggedIn ? View.VISIBLE : View.GONE);
        passwordInput.setHint(loggedIn ? R.string.new_password : R.string.demo_new_password);
        if (registerMode) {
            submitButton.setText(R.string.sign_up);
            toggleButton.setText(R.string.already_account);
        } else {
            submitButton.setText(R.string.sign_in);
            toggleButton.setText(R.string.create_account);
        }
    }

    private void setBusy(boolean busy) {
        submitButton.setEnabled(!busy);
        toggleButton.setEnabled(!busy);
        recoveryButton.setEnabled(!busy);
        signOutButton.setEnabled(!busy);
        changePasswordButton.setEnabled(!busy);
    }

    private void showMessage(String text) {
        message.setText(text);
        message.setVisibility(View.VISIBLE);
        if (text.startsWith("Inicio") || text.startsWith("Registro") || text.startsWith("Sesión")) {
            Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
        }
    }
}