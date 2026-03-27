package com.example

import io.ktor.http.*
import io.ktor.http.content.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import java.io.File
import java.sql.DriverManager

fun main() {
    embeddedServer(Netty, port = 8080, host = "0.0.0.0") {
        install(ContentNegotiation) { json() }

        routing {
            get("/") { call.respondText("✅ SERVIDOR DIF METEPEC FUNCIONANDO") }

            // --- 1. RUTA DE REGISTRO ---
            post("/register") {
                val params = call.receiveParameters()
                val nombre = params["nombre"] ?: ""
                val correo = params["correo"] ?: ""
                val pass = params["password"] ?: ""
                try {
                    val conn = DriverManager.getConnection("jdbc:mysql://localhost:3306/dif_metepec", "root", "")
                    val ps = conn.prepareStatement("INSERT INTO usuarios (nombre, correo, password) VALUES (?, ?, ?)")
                    ps.setString(1, nombre); ps.setString(2, correo); ps.setString(3, pass)
                    ps.executeUpdate()
                    conn.close()
                    call.respond(mapOf("status" to "ok"))
                } catch (e: Exception) {
                    call.respond(HttpStatusCode.InternalServerError, mapOf("error" to e.message))
                }
            }

            // --- 2. RUTA DE LOGIN ---
            post("/login") {
                val params = call.receiveParameters()
                val email = params["correo"] ?: ""
                val pass = params["password"] ?: ""
                try {
                    val conn = DriverManager.getConnection("jdbc:mysql://localhost:3306/dif_metepec", "root", "")
                    val stmt = conn.prepareStatement("SELECT id, nombre FROM usuarios WHERE correo = ? AND password = ?")
                    stmt.setString(1, email); stmt.setString(2, pass)
                    val rs = stmt.executeQuery()
                    if (rs.next()) {
                        call.respond(mapOf("id" to rs.getInt("id").toString(), "nombre" to rs.getString("nombre")))
                    } else {
                        call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "No encontrado"))
                    }
                    conn.close()
                } catch (e: Exception) {
                    call.respond(HttpStatusCode.InternalServerError, mapOf("error" to e.message))
                }
            }

            // --- 3. RUTA DE DONACIÓN ---
            post("/donar") {
                val params = call.receiveParameters()
                val uId = params["usuario_id"] ?: ""
                val articulo = params["articulo"] ?: ""
                try {
                    val conn = DriverManager.getConnection("jdbc:mysql://localhost:3306/dif_metepec", "root", "")
                    val ps = conn.prepareStatement("INSERT INTO donaciones (usuario_id, tipo_articulo, descripcion) VALUES (?, 'alimento', ?)")
                    ps.setString(1, uId); ps.setString(2, articulo)
                    ps.executeUpdate()
                    conn.close()
                    call.respond(mapOf("status" to "ok"))
                } catch (e: Exception) {
                    call.respond(HttpStatusCode.InternalServerError, mapOf("error" to e.message))
                }
            }

            // --- 4. RUTA DE SOLICITUD (CON FOTO) ---
            post("/solicitar") {
                val multipart = call.receiveMultipart()
                var uId = ""; var desc = ""; var fileName = "no_image.jpg"

                File("uploads").mkdirs() // Crea la carpeta si no existe

                multipart.forEachPart { part ->
                    when (part) {
                        is PartData.FormItem -> {
                            if (part.name == "usuario_id") uId = part.value
                            if (part.name == "descripcion") desc = part.value
                        }
                        is PartData.FileItem -> {
                            fileName = "solicitud_${System.currentTimeMillis()}.jpg"
                            val fileBytes = part.streamProvider().readBytes()
                            File("uploads/$fileName").writeBytes(fileBytes)
                        }
                        else -> {}
                    }
                    part.dispose()
                }

                try {
                    val conn = DriverManager.getConnection("jdbc:mysql://localhost:3306/dif_metepec", "root", "")
                    val ps = conn.prepareStatement("INSERT INTO solicitudes (usuario_id, descripcion, imagen_url) VALUES (?, ?, ?)")
                    ps.setString(1, uId); ps.setString(2, desc); ps.setString(3, fileName)
                    ps.executeUpdate()
                    conn.close()
                    call.respond(mapOf("status" to "ok"))
                } catch (e: Exception) {
                    call.respond(HttpStatusCode.InternalServerError, mapOf("error" to e.message))
                }
            }
        }
    }.start(wait = true)
}