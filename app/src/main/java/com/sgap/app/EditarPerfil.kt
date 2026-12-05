package com.sgap.app

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

class EditarPerfil : AppCompatActivity() {

    val colores = listOf("", "#3F51B5", "#26A69A", "#F97362", "#F5A524", "#EC4899", "#3B82F6")
    var colorElegido = ""

    lateinit var txtAvatar: TextView
    lateinit var txtNombre: EditText
    lateinit var contColores: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT))
        setContentView(R.layout.activity_editar_perfil)

        txtAvatar = findViewById(R.id.txtAvatar)
        txtNombre = findViewById(R.id.txtNombre)
        contColores = findViewById(R.id.contColores)
        val txtCorreo = findViewById<EditText>(R.id.txtCorreo)
        val txtCarrera = findViewById<EditText>(R.id.txtCarrera)
        val spCuatrimestre = findViewById<Spinner>(R.id.spCuatrimestre)
        val btnGuardar = findViewById<Button>(R.id.btnGuardar)

        findViewById<TextView>(R.id.btnRegresar).setOnClickListener { finish() }

        txtNombre.setText(Usuario.nombre)
        txtCorreo.setText(Usuario.correo)
        txtCarrera.setText(Usuario.carrera)
        colorElegido = Usuario.colorAvatar

        val opciones = mutableListOf("Sin especificar")
        for (numero in 1..11) opciones.add("$numero.º cuatrimestre")
        val adaptador = ArrayAdapter(this, android.R.layout.simple_spinner_item, opciones)
        adaptador.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spCuatrimestre.adapter = adaptador
        spCuatrimestre.setSelection(Usuario.cuatrimestre.coerceIn(0, 11))

        pintarColores()
        pintarAvatar()
        txtNombre.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                pintarAvatar()
            }
        })

        btnGuardar.setOnClickListener {
            val nombre = txtNombre.text.toString().trim().replace(Regex("\\s+"), " ")
            if (nombre.length < 3) {
                txtNombre.error = "Escribe tu nombre completo"
                txtNombre.requestFocus()
                return@setOnClickListener
            }
            btnGuardar.isEnabled = false
            BaseDatos.guardarDatosPersonales(
                nombre,
                txtCarrera.text.toString().trim(),
                spCuatrimestre.selectedItemPosition,
                colorElegido
            ) { error ->
                if (error == null) {
                    Toast.makeText(this, "Tus datos se guardaron", Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    btnGuardar.isEnabled = true
                    Toast.makeText(this, "No se pudo guardar. Revisa tu conexión.", Toast.LENGTH_LONG).show()
                }
            }
        }

        findViewById<TextView>(R.id.btnContrasena).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Cambiar contraseña")
                .setMessage("Te enviaremos un correo a ${Usuario.correo} con un enlace para crear una contraseña nueva.")
                .setPositiveButton("Enviar correo") { _, _ ->
                    FirebaseAuth.getInstance().sendPasswordResetEmail(Usuario.correo)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Revisa tu correo para cambiar la contraseña", Toast.LENGTH_LONG).show()
                        }
                        .addOnFailureListener {
                            Toast.makeText(this, "No se pudo enviar el correo, intenta más tarde", Toast.LENGTH_LONG).show()
                        }
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    }

    fun pintarAvatar() {
        val palabras = txtNombre.text.toString().trim().split(" ").filter { it.isNotEmpty() }
        txtAvatar.text = when {
            palabras.size >= 2 -> "${palabras[0][0]}${palabras[1][0]}".uppercase()
            palabras.size == 1 -> palabras[0].take(2).uppercase()
            else -> Usuario.iniciales()
        }
        if (colorElegido.startsWith("#")) {
            txtAvatar.setBackgroundResource(R.drawable.bg_circulo)
            txtAvatar.backgroundTintList = ColorStateList.valueOf(Color.parseColor(colorElegido))
        } else {
            txtAvatar.setBackgroundResource(R.drawable.bg_gemini_circulo)
            txtAvatar.backgroundTintList = null
        }
    }

    fun pintarColores() {
        contColores.removeAllViews()
        val tamano = (34 * resources.displayMetrics.density).toInt()
        val margen = (6 * resources.displayMetrics.density).toInt()
        for (color in colores) {
            val punto = View(this)
            val parametros = LinearLayout.LayoutParams(tamano, tamano)
            parametros.setMargins(margen, 0, margen, 0)
            punto.layoutParams = parametros
            if (color == "") {
                punto.setBackgroundResource(R.drawable.bg_gemini_circulo)
            } else {
                punto.setBackgroundResource(R.drawable.bg_circulo)
                punto.backgroundTintList = ColorStateList.valueOf(Color.parseColor(color))
            }
            val elegido = color == colorElegido
            punto.scaleX = if (elegido) 1f else 0.78f
            punto.scaleY = if (elegido) 1f else 0.78f
            punto.alpha = if (elegido) 1f else 0.55f
            punto.contentDescription = if (color == "") "Color original" else "Color $color"
            punto.setOnClickListener {
                colorElegido = color
                pintarColores()
                pintarAvatar()
            }
            contColores.addView(punto)
        }
    }
}
