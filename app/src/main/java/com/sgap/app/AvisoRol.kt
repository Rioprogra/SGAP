package com.sgap.app

import android.content.Context

object AvisoRol {

    fun revisar(context: Context) {
        val uid = BaseDatos.uid()
        if (uid == "") return
        val preferencias = context.getSharedPreferences("aviso_rol", Context.MODE_PRIVATE)
        val anterior = preferencias.getString(uid, null)
        val actual = "${Usuario.estadoRol}|${Usuario.rolSolicitado}"
        preferencias.edit().putString(uid, actual).apply()

        if (anterior == null || !anterior.startsWith("PENDIENTE")) return
        val rol = Usuario.nombreRol(Usuario.rolSolicitado)

        if (Usuario.estadoRol == "APROBADO" && Usuario.puedeCrearGrupos()) {
            Recordatorios.avisar(
                context,
                "¡Ya eres $rol! 🎉",
                "Te autorizaron. Ahora puedes crear tu grupo con una foto de tu horario desde Perfil.",
                null,
                "rol_$uid".hashCode()
            )
        } else if (Usuario.estadoRol == "RECHAZADO") {
            Recordatorios.avisar(
                context,
                "No se autorizó tu solicitud",
                "Sigues como Alumno. Puedes pedir el rol de $rol otra vez desde Perfil.",
                null,
                "rol_$uid".hashCode()
            )
        }
    }
}
