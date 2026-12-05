package com.sgap.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.WorkManager
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.concurrent.TimeUnit

object AvisoClases {

    const val MINUTOS_ANTES = 10
    private const val PREFERENCIAS = "avisos_clases"
    private const val CLAVE_CLASES = "clases"

    fun programarTodas(context: Context) {
        val nuevas = JSONArray()
        for (clase in ListaHorario.unicas()) {
            if (clase.idHorario == "") continue
            val dato = JSONObject()
            dato.put("idHorario", clase.idHorario)
            dato.put("dia", clase.diaNumero)
            dato.put("inicio", clase.inicio)
            dato.put("materia", clase.materia)
            dato.put("salon", clase.salon)
            dato.put("profesor", clase.profesor)
            nuevas.put(dato)
        }

        val idsNuevos = mutableSetOf<String>()
        for (i in 0 until nuevas.length()) {
            idsNuevos.add(nuevas.getJSONObject(i).getString("idHorario"))
        }
        for (anterior in leerGuardadas(context)) {
            val id = anterior.getString("idHorario")
            if (!idsNuevos.contains(id)) cancelar(context, id)
        }

        context.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE)
            .edit().putString(CLAVE_CLASES, nuevas.toString()).apply()

        val workManager = WorkManager.getInstance(context)
        for (id in idsNuevos) workManager.cancelUniqueWork("clase_$id")

        reprogramarGuardadas(context)
    }

    fun reprogramarGuardadas(context: Context) {
        for (dato in leerGuardadas(context)) {
            programar(
                context,
                dato.getString("idHorario"), dato.optInt("dia", 1), dato.optString("inicio"),
                dato.optString("materia"), dato.optString("salon"), dato.optString("profesor")
            )
        }
    }

    fun cancelarTodas(context: Context) {
        for (dato in leerGuardadas(context)) cancelar(context, dato.getString("idHorario"))
        context.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun leerGuardadas(context: Context): List<JSONObject> {
        val texto = context.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE)
            .getString(CLAVE_CLASES, "[]") ?: "[]"
        val lista = mutableListOf<JSONObject>()
        try {
            val arreglo = JSONArray(texto)
            for (i in 0 until arreglo.length()) lista.add(arreglo.getJSONObject(i))
        } catch (e: Exception) {
            return lista
        }
        return lista
    }

    fun siguienteAviso(diaNumero: Int, inicio: String): Long {
        val hora = inicio.substringBefore(":").trim().toIntOrNull() ?: 7
        val minuto = inicio.substringAfter(":", "0").take(2).toIntOrNull() ?: 0

        val aviso = Calendar.getInstance()
        val diaCalendario = if (diaNumero == 7) Calendar.SUNDAY else diaNumero + 1
        aviso.set(Calendar.DAY_OF_WEEK, diaCalendario)
        aviso.set(Calendar.HOUR_OF_DAY, hora)
        aviso.set(Calendar.MINUTE, minuto)
        aviso.set(Calendar.SECOND, 0)
        aviso.set(Calendar.MILLISECOND, 0)
        aviso.add(Calendar.MINUTE, -MINUTOS_ANTES)

        while (aviso.timeInMillis <= System.currentTimeMillis()) {
            aviso.add(Calendar.DAY_OF_MONTH, 7)
        }
        while (aviso.timeInMillis - System.currentTimeMillis() > TimeUnit.DAYS.toMillis(7)) {
            aviso.add(Calendar.DAY_OF_MONTH, -7)
        }
        return aviso.timeInMillis
    }

    fun puedeSerExacto(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    private fun intentDe(
        context: Context, idHorario: String, diaNumero: Int, inicio: String,
        materia: String, salon: String, profesor: String
    ): PendingIntent {
        val intent = Intent(context, AlarmaClaseReceiver::class.java)
        intent.action = "com.sgap.app.AVISO_CLASE"
        intent.putExtra("idHorario", idHorario)
        intent.putExtra("dia", diaNumero)
        intent.putExtra("inicio", inicio)
        intent.putExtra("materia", materia)
        intent.putExtra("salon", salon)
        intent.putExtra("profesor", profesor)
        return PendingIntent.getBroadcast(
            context, ("clase_$idHorario").hashCode(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun alarmaEn(context: Context, cuando: Long, pendiente: PendingIntent) {
        val alarmas = context.getSystemService(AlarmManager::class.java)
        if (puedeSerExacto(context)) {
            alarmas.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, pendiente)
        } else {
            alarmas.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, pendiente)
        }
    }

    fun programar(
        context: Context, idHorario: String, diaNumero: Int, inicio: String,
        materia: String, salon: String, profesor: String
    ) {
        if (idHorario == "") return
        val pendiente = intentDe(context, idHorario, diaNumero, inicio, materia, salon, profesor)
        alarmaEn(context, siguienteAviso(diaNumero, inicio), pendiente)
    }

    fun probar(context: Context, clase: Clase, segundos: Int) {
        val pendiente = intentDe(context, "prueba", clase.diaNumero, clase.inicio, clase.materia, clase.salon, clase.profesor)
        alarmaEn(context, System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(segundos.toLong()), pendiente)
    }

    fun cancelar(context: Context, idHorario: String) {
        val pendiente = intentDe(context, idHorario, 1, "", "", "", "")
        context.getSystemService(AlarmManager::class.java).cancel(pendiente)
    }

    fun mostrar(context: Context, idHorario: String, inicio: String, materia: String, salon: String, profesor: String) {
        var texto = "Empieza a las $inicio"
        if (salon != "") texto += " en el salón $salon"
        if (profesor != "") texto += " · $profesor"

        Recordatorios.avisar(
            context,
            "En $MINUTOS_ANTES min: $materia",
            texto,
            null,
            ("clase_$idHorario").hashCode()
        )
    }
}

class AlarmaClaseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val idHorario = intent.getStringExtra("idHorario") ?: return
        val dia = intent.getIntExtra("dia", 1)
        val inicio = intent.getStringExtra("inicio") ?: ""
        val materia = intent.getStringExtra("materia") ?: "Clase"
        val salon = intent.getStringExtra("salon") ?: ""
        val profesor = intent.getStringExtra("profesor") ?: ""

        AvisoClases.mostrar(context, idHorario, inicio, materia, salon, profesor)

        if (idHorario != "prueba") {
            AvisoClases.programar(context, idHorario, dia, inicio, materia, salon, profesor)
        }
    }
}

class ReinicioReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AvisoClases.reprogramarGuardadas(context)
    }
}
