package com.sgap.app

object ListaHorario {
    val clases = mutableListOf<Clase>()

    fun unicas(): List<Clase> {
        return clases.distinctBy { "${it.diaNumero}|${it.inicio}|${it.materia.trim().lowercase()}" }
    }
}
