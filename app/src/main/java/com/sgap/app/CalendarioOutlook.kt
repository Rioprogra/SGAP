package com.sgap.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class EventoCalendario(val titulo: String, val fecha: Long, val descripcion: String)

object CalendarioOutlook {

    fun guardarEnlace(contexto: Context, enlace: String) {
        contexto.getSharedPreferences("outlook", Context.MODE_PRIVATE).edit().putString("enlace_ics", enlace).apply()
    }

    fun enlace(contexto: Context): String {
        return contexto.getSharedPreferences("outlook", Context.MODE_PRIVATE).getString("enlace_ics", "") ?: ""
    }

    fun normalizar(enlace: String): String {
        val limpio = enlace.trim()
        if (limpio.startsWith("webcal://", true)) return "https://" + limpio.substring(9)
        return limpio
    }

    suspend fun descargar(enlace: String): List<EventoCalendario> = withContext(Dispatchers.IO) {
        val conexion = URL(normalizar(enlace)).openConnection() as HttpURLConnection
        conexion.connectTimeout = 15000
        conexion.readTimeout = 20000
        conexion.instanceFollowRedirects = true
        try {
            if (conexion.responseCode !in 200..299) throw IllegalStateException("El calendario respondió ${conexion.responseCode}")
            val texto = conexion.inputStream.bufferedReader().use { it.readText() }
            if (!texto.contains("BEGIN:VCALENDAR")) throw IllegalStateException("El enlace no es un calendario ICS")
            leer(texto)
        } finally {
            conexion.disconnect()
        }
    }

    fun leer(texto: String): List<EventoCalendario> {
        val lineas = mutableListOf<String>()
        for (linea in texto.replace("\r\n", "\n").split("\n")) {
            if ((linea.startsWith(" ") || linea.startsWith("\t")) && lineas.isNotEmpty()) {
                lineas[lineas.size - 1] = lineas.last() + linea.substring(1)
            } else {
                lineas.add(linea)
            }
        }
        val hoy = Calendar.getInstance()
        hoy.set(Calendar.HOUR_OF_DAY, 0)
        hoy.set(Calendar.MINUTE, 0)
        val desde = hoy.timeInMillis
        val hasta = desde + 60L * 86400000L
        val eventos = mutableListOf<EventoCalendario>()
        var titulo = ""
        var descripcion = ""
        var fecha: Long? = null
        var dentro = false
        for (linea in lineas) {
            when {
                linea == "BEGIN:VEVENT" -> {
                    dentro = true
                    titulo = ""
                    descripcion = ""
                    fecha = null
                }
                linea == "END:VEVENT" -> {
                    val f = fecha
                    if (dentro && titulo.isNotBlank() && f != null && f in desde..hasta) {
                        eventos.add(EventoCalendario(titulo, f, descripcion))
                    }
                    dentro = false
                }
                dentro && linea.startsWith("SUMMARY") -> titulo = desescapar(linea.substringAfter(":"))
                dentro && linea.startsWith("DESCRIPTION") -> descripcion = desescapar(linea.substringAfter(":")).take(200)
                dentro && linea.startsWith("DTSTART") -> fecha = fechaDe(linea.substringAfter(":"))
            }
        }
        return eventos.distinctBy { ListaHorario.clave(it.titulo) + "|" + it.fecha / 86400000L }.sortedBy { it.fecha }
    }

    fun fechaDe(valor: String): Long? {
        return try {
            val v = valor.trim()
            if (v.length == 8) {
                SimpleDateFormat("yyyyMMdd", Locale.US).parse(v)?.time?.plus(12 * 3600000L)
            } else if (v.endsWith("Z")) {
                val formato = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US)
                formato.timeZone = TimeZone.getTimeZone("UTC")
                formato.parse(v)?.time
            } else {
                SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US).parse(v.take(15))?.time
            }
        } catch (e: Exception) {
            null
        }
    }

    fun desescapar(texto: String): String {
        return texto.replace("\\n", " ").replace("\\N", " ").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\").trim()
    }

    fun comoTarea(evento: EventoCalendario): TareaLeida {
        val clave = ListaHorario.clave(evento.titulo)
        val tipo = when {
            clave.contains("examen") || clave.contains("quiz") || clave.contains("cuestionario") || clave.contains("parcial") -> "Examen"
            clave.contains("proyecto") -> "Proyecto"
            else -> "Tarea"
        }
        var titulo = evento.titulo
        var materia = ""
        for (m in ListaMaterias.materias.sortedByDescending { it.nombre.length }) {
            val nombre = ListaHorario.clave(m.nombre)
            if (nombre.length > 3 && clave.contains(nombre)) {
                materia = m.nombre
                val corte = titulo.lastIndexOf(" - ")
                if (corte > 0 && ListaHorario.clave(titulo.substring(corte + 3)).contains(nombre)) titulo = titulo.substring(0, corte)
                break
            }
        }
        if (materia.isEmpty() && titulo.contains(" - ")) {
            materia = titulo.substringAfterLast(" - ").trim()
            titulo = titulo.substringBeforeLast(" - ").trim()
        }
        val descripcion = if (evento.descripcion.isBlank()) "Importada de Outlook" else evento.descripcion
        return TareaLeida(titulo.trim(), tipo, evento.fecha, materia, descripcion)
    }

    fun comoTexto(eventos: List<EventoCalendario>): String {
        val formato = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return eventos.joinToString("\n") {
            "- ${it.titulo} | entrega ${formato.format(it.fecha)}" + if (it.descripcion.isNotBlank()) " | ${it.descripcion}" else ""
        }
    }
}
