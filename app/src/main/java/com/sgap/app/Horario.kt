package com.sgap.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

class Horario : AppCompatActivity() {

    lateinit var lvClases: ListView
    lateinit var txtVacio: TextView

    lateinit var chips: List<TextView>
    val dias = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")

    var diaElegido = "Lun"

    var clasesDelDia = mutableListOf<Clase>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT))
        setContentView(R.layout.activity_horario)

        Navegacion.configurar(this, R.id.navHorario)

        lvClases = findViewById(R.id.lvClases)
        txtVacio = findViewById(R.id.txtVacio)
        chips = listOf(
            findViewById(R.id.chipLun),
            findViewById(R.id.chipMar),
            findViewById(R.id.chipMie),
            findViewById(R.id.chipJue),
            findViewById(R.id.chipVie),
            findViewById(R.id.chipSab)
        )

        for (i in chips.indices) {
            chips[i].setOnClickListener {
                diaElegido = dias[i]
                mostrarClases()
            }
        }

        val hoy = Fechas.dias[Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1]
        if (dias.contains(hoy)) {
            diaElegido = hoy
        }

        lvClases.setOnItemClickListener { _, _, position, _ ->
            val clase = clasesDelDia[position]
            if (clase.idMateria != "") {
                val intent = Intent(this, DetalleMateria::class.java)
                intent.putExtra("idMateria", clase.idMateria)
                startActivity(intent)
            }
        }

        lvClases.setOnItemLongClickListener { _, _, position, _ ->
            val clase = clasesDelDia[position]
            AvisoClases.probar(this, clase, 10)
            Toast.makeText(this, "Aviso de prueba de ${clase.materia} en 10 segundos", Toast.LENGTH_SHORT).show()
            true
        }

        pedirAlarmasExactas()

        findViewById<TextView>(R.id.btnMaterias).setOnClickListener {
            startActivity(Intent(this, Materias::class.java))
        }

        mostrarClases()
        BaseDatos.cargarGrupos { mostrarGrupo() }
        BaseDatos.cargarHorario {
            mostrarClases()
            AvisoClases.programarTodas(this)
        }
    }

    fun pedirAlarmasExactas() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (AvisoClases.puedeSerExacto(this)) return
        val preferencias = getSharedPreferences("avisos_clases_permiso", MODE_PRIVATE)
        if (preferencias.getBoolean("preguntado", false)) return
        preferencias.edit().putBoolean("preguntado", true).apply()

        AlertDialog.Builder(this)
            .setTitle("Avisos de tus clases")
            .setMessage("Para avisarte ${AvisoClases.MINUTOS_ANTES} minutos antes de cada clase a la hora exacta, permite las alarmas y recordatorios para StudyGest.")
            .setPositiveButton("Permitir") { _, _ ->
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    intent.data = Uri.parse("package:$packageName")
                    startActivity(intent)
                } catch (e: Exception) {
                    Toast.makeText(this, "Actívalo en Ajustes > Apps > StudyGest", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Ahora no", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        if (ListaHorario.clases.isNotEmpty()) AvisoClases.programarTodas(this)
    }

    fun mostrarGrupo() {
        val nombres = mutableListOf<String>()
        for (grupo in ListaGrupos.grupos) {
            if (grupo.esMio()) nombres.add(grupo.nombre)
        }
        findViewById<TextView>(R.id.txtGrupo).text = if (nombres.isEmpty()) "Sin grupo" else nombres.joinToString(" · ")
    }

    fun mostrarClases() {
        for (i in chips.indices) {
            Chips.pintar(this, chips[i], dias[i] == diaElegido)
        }

        clasesDelDia.clear()
        for (clase in ListaHorario.unicas()) {
            if (clase.dia == diaElegido) {
                clasesDelDia.add(clase)
            }
        }

        lvClases.adapter = ClaseAdapter(this, clasesDelDia)

        val hayClasesSabado = ListaHorario.clases.any { it.dia == "Sáb" }
        chips[5].visibility = if (hayClasesSabado || diaElegido == "Sáb") View.VISIBLE else View.GONE

        if (clasesDelDia.isEmpty()) {
            txtVacio.visibility = View.VISIBLE
        } else {
            txtVacio.visibility = View.GONE
        }
    }
}
