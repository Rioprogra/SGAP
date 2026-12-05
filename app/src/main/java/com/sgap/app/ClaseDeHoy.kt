package com.sgap.app

import java.util.Calendar

object ClaseDeHoy {

    class Estado(val etiqueta: String, val clase: Clase?, val detalle: String, val despues: String)

    fun diaDeHoy(): Int {
        val dia = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        return if (dia == Calendar.SUNDAY) 7 else dia - 1
    }

    fun minutos(hora: String): Int {
        val h = hora.substringBefore(":").trim().toIntOrNull() ?: return -1
        val m = hora.substringAfter(":", "0").take(2).toIntOrNull() ?: 0
        return h * 60 + m
    }

    fun ahoraEnMinutos(): Int {
        val ahora = Calendar.getInstance()
        return ahora.get(Calendar.HOUR_OF_DAY) * 60 + ahora.get(Calendar.MINUTE)
    }

    fun deHoy(): List<Clase> {
        val hoy = diaDeHoy()
        return ListaHorario.unicas().filter { it.diaNumero == hoy }.sortedBy { minutos(it.inicio) }
    }

    fun texto(minutos: Int): String {
        if (minutos < 60) return "$minutos min"
        val horas = minutos / 60
        val resto = minutos % 60
        return if (resto == 0) "$horas h" else "$horas h $resto min"
    }

    fun estado(): Estado? {
        if (ListaHorario.clases.isEmpty()) return null
        val hoy = deHoy()
        val ahora = ahoraEnMinutos()

        val actual = hoy.firstOrNull { minutos(it.inicio) <= ahora && ahora < minutos(it.fin) }
        val siguiente = hoy.firstOrNull { minutos(it.inicio) > ahora }

        if (actual != null) {
            val salon = if (actual.salon != "") "Salón ${actual.salon} · " else ""
            val despues = if (siguiente != null) "Después: ${siguiente.materia} a las ${siguiente.inicio}" else "Es tu última clase de hoy"
            return Estado("AHORA · ${actual.inicio} – ${actual.fin}", actual,
                "${salon}termina en ${texto(minutos(actual.fin) - ahora)}", despues)
        }
        if (siguiente != null) {
            val salon = if (siguiente.salon != "") " · Salón ${siguiente.salon}" else ""
            val restantes = hoy.size - hoy.indexOf(siguiente) - 1
            val despues = if (restantes > 0) "Te quedan $restantes clases más hoy" else "Es tu última clase de hoy"
            return Estado("SIGUE · ${siguiente.inicio} – ${siguiente.fin}", siguiente,
                "Empieza en ${texto(minutos(siguiente.inicio) - ahora)}$salon", despues)
        }

        val proxima = proximoDiaConClases()
        if (proxima != null) {
            val primera = proxima.second
            val nombres = listOf("DOMINGO", "LUNES", "MARTES", "MIÉRCOLES", "JUEVES", "VIERNES", "SÁBADO")
            val cuando = if (proxima.first == 1) "MAÑANA" else nombres[(diaDeHoy() + proxima.first) % 7]
            val salon = if (primera.salon != "") " · Salón ${primera.salon}" else ""
            val despues = if (hoy.isEmpty()) "Hoy no tienes clases: aprovecha para adelantar pendientes" else "Terminaste tus clases de hoy"
            return Estado("PRÓXIMA CLASE · $cuando", primera, "${primera.inicio} – ${primera.fin}$salon", despues)
        }
        return null
    }

    fun proximoDiaConClases(): Pair<Int, Clase>? {
        val todas = ListaHorario.unicas()
        val hoy = diaDeHoy()
        for (salto in 1..7) {
            val dia = (hoy - 1 + salto) % 7 + 1
            val primera = todas.filter { it.diaNumero == dia }.minByOrNull { minutos(it.inicio) }
            if (primera != null) return Pair(salto, primera)
        }
        return null
    }

    fun resumenParaGemini(): String {
        val hoy = deHoy()
        if (hoy.isEmpty()) return "Hoy el estudiante no tiene clases."
        val lineas = hoy.map {
            "- ${it.inicio} a ${it.fin}: ${it.materia}" + (if (it.salon != "") " en el salón ${it.salon}" else "")
        }
        return "Clases de hoy del estudiante:\n" + lineas.joinToString("\n")
    }

    fun resumenLocal(): String {
        val hoy = deHoy()
        val pendientes = ListaTareas.pendientes()
        val tareas = when (pendientes) {
            0 -> "no tienes pendientes"
            1 -> "tienes 1 pendiente"
            else -> "tienes $pendientes pendientes"
        }
        if (hoy.isEmpty()) return "Hoy no tienes clases y $tareas."
        val clases = if (hoy.size == 1) "1 clase" else "${hoy.size} clases"
        return "Hoy tienes $clases, de ${hoy.first().inicio} a ${hoy.last().fin}, y $tareas."
    }
}
