package com.example.calculadorasumas;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.math.BigDecimal;

public class MainActivity extends AppCompatActivity {

    private EditText numeroUno;
    private EditText numeroDos;
    private TextView resultado;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        numeroUno = findViewById(R.id.numeroUno);
        numeroDos = findViewById(R.id.numeroDos);
        resultado = findViewById(R.id.resultado);
        Button sumar = findViewById(R.id.botonSumar);
        Button limpiar = findViewById(R.id.botonLimpiar);

        sumar.setOnClickListener(v -> sumar());
        limpiar.setOnClickListener(v -> limpiar());
    }

    private void sumar() {
        try {
            BigDecimal a = new BigDecimal(numeroUno.getText().toString().trim());
            BigDecimal b = new BigDecimal(numeroDos.getText().toString().trim());
            String suma = a.add(b).stripTrailingZeros().toPlainString();
            resultado.setText(getString(R.string.resultado, suma));
        } catch (NumberFormatException e) {
            resultado.setText(R.string.error_numeros);
        }
    }

    private void limpiar() {
        numeroUno.setText("");
        numeroDos.setText("");
        resultado.setText(R.string.resultado_vacio);
        numeroUno.requestFocus();
    }
}
