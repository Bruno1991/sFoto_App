package br.saile.sfoto.atualizacao

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URL
import java.nio.file.Files
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import kotlin.concurrent.thread
import kotlin.random.Random

class AtualizacaoTest {
    private lateinit var server: ServerSocket
    private lateinit var dir: File
    private val chave: KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
    private val publica = Base64.getEncoder().encodeToString(chave.public.encoded)
    private val apk = Random(7).nextBytes(300_000)
    private val sha = MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }
    private var manifesto = ByteArray(0)
    private var assinatura = ""
    private var corpoApk: ByteArray = apk
    private var tipoApk = "application/vnd.android.package-archive"
    private val ranges = mutableListOf<String?>()

    private val abrir: (String) -> HttpURLConnection = { URL(it).openConnection() as HttpURLConnection }
    private val base get() = "http://127.0.0.1:${server.localPort}"

    /** Mesmo formato do publicar.py: JSON canônico (chaves em ordem, sem espaços), assinatura DER em Base64. */
    private fun publicar(versionCode: Long, versionName: String, pacote: String = AppManifest.PACOTE, assinarCom: KeyPair = chave) {
        manifesto = """{"package":"$pacote","sha256":"$sha","size":${apk.size},"versionCode":$versionCode,"versionName":"$versionName"}""".toByteArray()
        assinatura = Base64.getEncoder().encodeToString(Signature.getInstance("SHA256withECDSA").run {
            initSign(assinarCom.private); update(manifesto); sign()
        })
    }

    /** Resposta do servidor de teste: código, cabeçalhos e corpo. */
    private class Resposta(val code: Int, val headers: Map<String, String> = emptyMap(), val body: ByteArray = ByteArray(0))

    private fun responder(path: String, range: String?): Resposta = when (path) {
        "/r/s/releases/latest/download/app_manifest.json" -> Resposta(200, body = manifesto)
        "/r/s/releases/latest/download/app_manifest.json.sig" -> Resposta(200, body = assinatura.toByteArray())
        // como o GitHub: o APK da Release redireciona para outro endereço
        "/objetos/sFoto.apk" -> {
            ranges += range
            val inicio = range?.removePrefix("bytes=")?.removeSuffix("-")?.toInt()
            if (inicio != null && corpoApk === apk) {
                Resposta(206, mapOf("Content-Type" to tipoApk, "Content-Range" to "bytes $inicio-${apk.size - 1}/${apk.size}"), apk.copyOfRange(inicio, apk.size))
            } else Resposta(200, mapOf("Content-Type" to tipoApk), corpoApk)
        }
        else -> if (path.startsWith("/r/s/releases/download/")) Resposta(302, mapOf("Location" to "$base/objetos/sFoto.apk")) else Resposta(404)
    }

    @Before
    fun setUp() {
        dir = Files.createTempDirectory("sfoto-upd").toFile()
        server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val sock = runCatching { server.accept() }.getOrNull() ?: break
                sock.use { s ->
                    val input = s.getInputStream().bufferedReader(Charsets.ISO_8859_1)
                    val path = input.readLine()?.split(" ")?.getOrNull(1) ?: return@use
                    var range: String? = null
                    while (true) {
                        val line = input.readLine() ?: break
                        if (line.isEmpty()) break
                        if (line.lowercase().startsWith("range:")) range = line.substringAfter(":").trim()
                    }
                    val r = responder(path, range)
                    val head = StringBuilder("HTTP/1.1 ${r.code} X\r\nConnection: close\r\nContent-Length: ${r.body.size}\r\n")
                    r.headers.forEach { (k, v) -> head.append("$k: $v\r\n") }
                    head.append("\r\n")
                    s.getOutputStream().apply { write(head.toString().toByteArray(Charsets.ISO_8859_1)); write(r.body); flush() }
                }
            }
        }
    }

    @After
    fun tearDown() { server.close(); dir.deleteRecursively() }

    private fun atualizador(versaoAtual: Long = 10001) =
        Atualizador("r/s", versaoAtual, ManifestVerifier(publica), dir, abrir, base)

    @Test
    fun versaoNovaApareceComOLinkDaTag() = runBlocking {
        publicar(10002, "1.0.2")
        val up = atualizador().verificar()
        assertNotNull(up)
        assertEquals("1.0.2", up!!.manifest.versionName)
        assertEquals("$base/r/s/releases/download/v1.0.2/sFoto.apk", up.link)
    }

    @Test
    fun mesmaVersaoOuMenorNaoEAtualizacao() = runBlocking {
        publicar(10001, "1.0.1")
        assertNull(atualizador().verificar())
        publicar(10000, "1.0.0")
        assertNull(atualizador().verificar())
    }

    @Test
    fun assinaturaDeOutraChaveERecusada() = runBlocking {
        val outra = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        publicar(10002, "1.0.2", assinarCom = outra)
        try { atualizador().verificar(); fail() } catch (e: ManifestRejectedException) { }
    }

    @Test
    fun manifestoDeOutroAppERecusado() = runBlocking {
        publicar(10002, "1.0.2", pacote = "com.exemplo.outro")
        try { atualizador().verificar(); fail() } catch (e: IllegalArgumentException) { }
    }

    @Test
    fun baixaSeguindoORedirecionamentoEConfereOSha() = runBlocking {
        publicar(10002, "1.0.2")
        val up = atualizador()
        val arquivo = up.baixar(up.verificar()!!)
        assertArrayEquals(apk, arquivo.readBytes())
        assertEquals(arquivo, up.pronto(up.verificar()!!))
    }

    @Test
    fun retomaDoByteEmQueParou() = runBlocking {
        publicar(10002, "1.0.2")
        val up = atualizador()
        val nova = up.verificar()!!
        File(dir, "sFoto-10002-${sha.take(12)}.partial").writeBytes(apk.copyOf(100_000))
        assertArrayEquals(apk, up.baixar(nova).readBytes())
        assertEquals("bytes=100000-", ranges.last())
    }

    @Test
    fun arquivoDiferenteDoManifestoEDescartado() = runBlocking {
        publicar(10002, "1.0.2")
        corpoApk = Random(8).nextBytes(apk.size)
        val up = atualizador()
        try { up.baixar(up.verificar()!!); fail() } catch (e: CorruptDownloadException) { }
        assertTrue(dir.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun paginaHtmlNoLugarDoApkNaoEAceita() = runBlocking {
        publicar(10002, "1.0.2")
        corpoApk = "<html>login do Wi-Fi</html>".toByteArray()
        tipoApk = "text/html"
        val up = atualizador()
        try { up.baixar(up.verificar()!!); fail() } catch (e: IOException) { assertFalse(e is CorruptDownloadException) }
    }

    @Test
    fun versaoNovaApagaOApkDaAnterior() = runBlocking {
        publicar(10002, "1.0.2")
        val up = atualizador()
        File(dir, "sFoto-10001-aaaaaaaaaaaa.apk").writeBytes(ByteArray(10))
        up.baixar(up.verificar()!!)
        assertEquals(listOf("sFoto-10002-${sha.take(12)}.apk"), dir.list()!!.toList())
    }
}
