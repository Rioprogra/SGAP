package com.sgap.app

import java.text.Normalizer

object ListaHorario {
    val clases = mutableListOf<Clase>()

    fun clave(texto: String): String {
        return Normalizer.normalize(texto.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
    }

    fun unicas(): List<Clase> {
        return clases.distinctBy { "${it.diaNumero}|${it.inicio}|${clave(it.materia)}" }
    }
}
