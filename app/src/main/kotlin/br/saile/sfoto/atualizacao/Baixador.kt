package br.saile.sfoto.atualizacao

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.security.MessageDigest

/** Resposta HTTP de erro (404 = arquivo que não está na Release). */
class HttpStatusException(val status: Int) : IOException("O servidor respondeu $status")

/** O arquivo baixado não confere com o SHA-256 do manifesto (o parcial é descartado). */
class CorruptDownloadException(name: String) : IOException("Arquivo corrompido: $name")

/** Sem rede permitida agora (só Wi-Fi na atualização automática). */
class NoNetworkException(message: String) : IOException(message)

/**
 * Download com retomada (HTTP Range), como o do sHub, mas seguindo o redirecionamento do GitHub (o APK da Release
 * sai de outro endereço). Continua do byte em que parou, nunca grava além do tamanho do manifesto, não aceita página
 * HTML (portal de Wi-Fi) no lugar do arquivo, calcula o SHA-256 durante o download e faz fsync no fim.
 */
class Baixador(private val abrir: (String) -> HttpURLConnection) {

    /** Baixa [url] em [part] até [size] bytes e devolve o SHA-256 (hex) do arquivo completo. */
    suspend fun baixar(url: String, part: File, size: Long, onBytes: (Long) -> Unit = {}): String {
        require(url.startsWith("https://") || url.startsWith("http://127.0.0.1")) { "link inválido" }
        part.parentFile?.mkdirs()
        var have = if (part.exists()) part.length() else 0L
        if (have > size) { part.delete(); have = 0L }
        val md = MessageDigest.getInstance("SHA-256")
        if (have > 0) FileInputStream(part).use { input -> copiar(input, have) { b, n -> md.update(b, 0, n) } }
        if (have < size) {
            val conn = abrir(url).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 60_000
                if (have > 0) setRequestProperty("Range", "bytes=$have-")
            }
            try {
                val code = conn.responseCode
                val start = when (code) {
                    206 -> have
                    200 -> {
                        val type = conn.contentType.orEmpty().lowercase()
                        if (conn.contentLengthLong != size || type.startsWith("text/")) {
                            throw IOException("Resposta inesperada do servidor (${conn.contentType ?: "sem tipo"})")
                        }
                        md.reset()
                        0L
                    }
                    else -> throw HttpStatusException(code)
                }
                RandomAccessFile(part, "rw").use { raf ->
                    raf.setLength(start)
                    raf.seek(start)
                    var done = start
                    conn.inputStream.use { input ->
                        val buf = ByteArray(64 * 1024)
                        while (done < size) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buf, 0, minOf(buf.size.toLong(), size - done).toInt())
                            if (n < 0) break
                            raf.write(buf, 0, n)
                            md.update(buf, 0, n)
                            done += n
                            onBytes(done)
                        }
                    }
                    if (done < size) throw IOException("Download interrompido em $done de $size bytes")
                    raf.fd.sync()
                }
            } finally {
                conn.disconnect()
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun copiar(input: java.io.InputStream, limit: Long, f: (ByteArray, Int) -> Unit) {
        val buf = ByteArray(64 * 1024)
        var left = limit
        while (left > 0) {
            val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
            if (n < 0) break
            f(buf, n)
            left -= n
        }
    }
}
