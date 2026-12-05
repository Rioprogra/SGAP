package com.sgap.app

data class TareaLeida(
    var titulo: String,
    var tipo: String,
    var fechaEntrega: Long,
    var materia: String,
    var descripcion: String,
    var elegida: Boolean = true
) {
    fun idMateria(): String? {
        val buscada = ListaHorario.clave(materia)
        if (buscada.isEmpty()) return null
        for (m in ListaMaterias.materias) {
            if (ListaHorario.clave(m.nombre) == buscada || ListaHorario.clave(m.abreviatura) == buscada) return m.id
        }
        for (m in ListaMaterias.materias) {
            val nombre = ListaHorario.clave(m.nombre)
            if (nombre.length > 3 && (buscada.contains(nombre) || nombre.contains(buscada))) return m.id
        }
        return null
    }

    fun yaExiste(): Boolean {
        val dia = fechaEntrega / 86400000L
        return ListaTareas.tareas.any {
            ListaHorario.clave(it.titulo) == ListaHorario.clave(titulo) && Math.abs(it.fechaEntrega / 86400000L - dia) <= 1
        }
    }
}
