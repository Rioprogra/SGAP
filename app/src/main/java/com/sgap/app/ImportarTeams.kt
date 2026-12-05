package com.sgap.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ImportarTeams : AppCompatActivity() {

    lateinit var imgFoto: ImageView
    lateinit var txtEstado: TextView
    lateinit var txtPegado: EditText
    lateinit var contResultado: LinearLayout
    lateinit var btnAgregar: Button

    var leidas = listOf<TareaLeida>()
    var lectura: Job? = null

    val elegirCaptura = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val imagen = cargarImagen(uri)
            if (imagen == null) {
                Toast.makeText(this, "No se pudo abrir la imagen", Toast.LENGTH_SHORT).show()
            } else {
                imgFoto.setImageBitmap(imagen)
                imgFoto.visibility = View.VISIBLE
                analizar(imagen, "")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT))
        setContentView(R.layout.activity_importar_teams)

        imgFoto = findViewById(R.id.imgFoto)
        txtEstado = findViewById(R.id.txtEstado)
        txtPegado = findViewById(R.id.txtPegado)
        contResultado = findViewById(R.id.contResultado)
        btnAgregar = findViewById(R.id.btnAgregar)

        findViewById<TextView>(R.id.btnRegresar).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnElegirCaptura).setOnClickListener { elegirCaptura.launch("image/*") }
        findViewById<Button>(R.id.btnLeerTexto).setOnClickListener {
            val texto = txtPegado.text.toString().trim()
            if (texto.length < 5) {
                txtPegado.error = "Pega aquí el texto de tus tareas de Teams"
            } else {
                imgFoto.visibility = View.GONE
                analizar(null, texto)
            }
        }
        findViewById<TextView>(R.id.btnCancelar).setOnClickListener {
            lectura?.cancel()
            mostrarCargando(false)
        }
        btnAgregar.setOnClickListener { agregar() }

        val txtEnlace = findViewById<EditText>(R.id.txtEnlace)
        txtEnlace.setText(CalendarioOutlook.enlace(this))
        findViewById<Button>(R.id.btnSincronizar).setOnClickListener {
            val enlace = txtEnlace.text.toString().trim()
            if (!enlace.contains(".ics", true) || !(enlace.startsWith("http", true) || enlace.startsWith("webcal", true))) {
                txtEnlace.error = "Pega el enlace ICS de tu calendario de Outlook"
            } else {
                CalendarioOutlook.guardarEnlace(this, enlace)
                imgFoto.visibility = View.GONE
                sincronizar(enlace)
            }
        }
        findViewById<TextView>(R.id.btnComoEnlace).setOnClickListener {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Enlace de tu calendario")
                .setMessage(
                    "1. En la computadora entra a outlook.office.com con tu correo de la UTCJ.\n" +
                            "2. Toca el engrane (Configuración) > Calendario > Calendarios compartidos.\n" +
                            "3. En Publicar un calendario elige Calendario y Puede ver todos los detalles, y toca Publicar.\n" +
                            "4. Copia el enlace ICS y pégalo aquí.\n\n" +
                            "Las tareas de Teams llegan al calendario cuando el profesor lo activa al crearlas."
                )
                .setPositiveButton("Entendido", null)
                .show()
        }

        BaseDatos.cargarMaterias { }
    }

    fun analizar(imagen: Bitmap?, texto: String) {
        contResultado.removeAllViews()
        btnAgregar.visibility = View.GONE
        txtEstado.visibility = View.GONE
        txtPegado.clearFocus()
        (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
            .hideSoftInputFromWindow(txtPegado.windowToken, 0)
        mostrarCargando(true)
        lectura = lifecycleScope.launch {
            try {
                leidas = AsistenteIA.leerTareasTeams(imagen, texto)
                mostrarCargando(false)
                mostrarResultado()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mostrarCargando(false)
                txtEstado.visibility = View.VISIBLE
                txtEstado.text = "⚠️ " + AsistenteIA.mensajeError(e)
            }
        }
    }

    fun sincronizar(enlace: String) {
        contResultado.removeAllViews()
        btnAgregar.visibility = View.GONE
        txtEstado.visibility = View.GONE
        mostrarCargando(true)
        lectura = lifecycleScope.launch {
            try {
                val eventos = CalendarioOutlook.descargar(enlace)
                if (eventos.isEmpty()) {
                    leidas = listOf()
                } else {
                    leidas = try {
                        AsistenteIA.leerTareasTeams(null, "Eventos del calendario de Outlook del alumno, cada uno con su fecha exacta:\n" +CalendarioOutlook.comoTexto(eventos))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        eventos.map { TareaLeida(it.titulo, "Tarea", it.fecha, "", it.descripcion) }
                    }
                }
                mostrarCargando(false)
                mostrarResultado()
                if (eventos.isEmpty()) txtEstado.text = "Tu calendario no tiene entregas en los próximos 60 días."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mostrarCargando(false)
                txtEstado.visibility = View.VISIBLE
                txtEstado.text = "⚠️ No pude leer el calendario. Revisa que el enlace ICS esté publicado y que tengas internet."
            }
        }
    }

    fun mostrarResultado() {
        contResultado.removeAllViews()
        txtEstado.visibility = View.VISIBLE
        if (leidas.isEmpty()) {
            txtEstado.text = "No encontré tareas pendientes. Usa una captura de la sección Tareas de Teams."
            return
        }
        for (leida in leidas) {
            if (leida.yaExiste()) leida.elegida = false
        }
        txtEstado.text = "Encontré ${leidas.size} tareas. Elige cuáles agregar:"
        for (leida in leidas) {
            val casilla = CheckBox(this)
            val materia = if (leida.idMateria() != null) ListaMaterias.nombre(leida.idMateria()) else leida.materia
            val tarea = Tarea(leida.titulo, leida.tipo, leida.fechaEntrega, leida.descripcion)
            var detalle = "${leida.tipo} · ${tarea.fecha()}"
            if (materia.isNotBlank()) detalle += " · $materia"
            if (leida.yaExiste()) detalle += " · ya la tienes"
            casilla.text = "${leida.titulo}\n$detalle"
            casilla.isChecked = leida.elegida
            casilla.setPadding(8, 16, 8, 16)
            casilla.setOnCheckedChangeListener { _, marcada ->
                leida.elegida = marcada
                pintarBoton()
            }
            contResultado.addView(casilla)
        }
        btnAgregar.visibility = View.VISIBLE
        pintarBoton()
    }

    fun pintarBoton() {
        val cuantas = leidas.count { it.elegida }
        btnAgregar.isEnabled = cuantas > 0
        btnAgregar.text = if (cuantas == 1) "Agregar 1 tarea" else "Agregar $cuantas tareas"
    }

    fun agregar() {
        btnAgregar.isEnabled = false
        var agregadas = 0
        for (leida in leidas) {
            if (!leida.elegida) continue
            var descripcion = leida.descripcion
            if (descripcion.isBlank()) descripcion = "Importada de Teams"
            if (leida.idMateria() == null && leida.materia.isNotBlank()) descripcion += " (${leida.materia})"
            val tarea = Tarea(leida.titulo, leida.tipo, leida.fechaEntrega, descripcion)
            tarea.idMateria = leida.idMateria()
            BaseDatos.guardarTarea(tarea, null)
            Recordatorios.programar(this, tarea)
            agregadas++
        }
        Toast.makeText(this, if (agregadas == 1) "Se agregó 1 tarea de Teams" else "Se agregaron $agregadas tareas de Teams", Toast.LENGTH_LONG).show()
        finish()
    }

    fun mostrarCargando(visible: Boolean) {
        findViewById<View>(R.id.pantallaCargando).visibility = if (visible) View.VISIBLE else View.GONE
    }

    fun cargarImagen(uri: Uri): Bitmap? {
        return try {
            val entrada = contentResolver.openInputStream(uri) ?: return null
            val original = BitmapFactory.decodeStream(entrada)
            entrada.close()
            val lado = maxOf(original.width, original.height)
            if (lado <= 1600) {
                original
            } else {
                val escala = 1600f / lado
                Bitmap.createScaledBitmap(original, (original.width * escala).toInt(), (original.height * escala).toInt(), true)
            }
        } catch (e: Exception) {
            null
        }
    }
}
