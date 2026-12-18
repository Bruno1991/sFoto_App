package br.saile.sfoto.atualizacao

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection

data class AppUpdate(val manifest: AppManifest, val link: String)

/**
 * Atualização do próprio app, como no sHub: manifesto assinado da última Release do GitHub → APK com retomada →
 * SHA-256 conferido. A instalação fica com o instalador do Android (o usuário confirma), e o Android ainda exige a
 * mesma assinatura do app instalado.
 *
 * Arquivos em [dir]: `sFoto-<versionCode>-<sha12>.apk` (pronto) e `.partial` (baixando). Outra versão nunca emenda no
 * parcial desta.
 */
class Atualizador(
    private val repo: String,
    private val versaoAtual: Long,
    private val verifier: ManifestVerifier,
    private val dir: File,
    private val abrir: (String) -> HttpURLConnection,
    private val base: String = "https://github.com",
) {
    private val baixador = Baixador(abrir)

    /** Lê o manifesto da última Release; devolve a atualização, ou null se o app já está em dia. */
    suspend fun verificar(): AppUpdate? = withContext(Dispatchers.IO) {
        val raw = ler("$base/$repo/releases/latest/download/app_manifest.json")
        val sig = String(ler("$base/$repo/releases/latest/download/app_manifest.json.sig"), Charsets.UTF_8)
        parse(raw, sig)
    }

    fun parse(raw: ByteArray, sig: String): AppUpdate? {
        if (!verifier.verify(raw, sig)) throw ManifestRejectedException()
        val m = AppManifest.parse(raw)
        return if (m.versionCode > versaoAtual) AppUpdate(m, "$base/$repo/releases/download/v${m.versionName}/sFoto.apk") else null
    }

    private fun baseName(m: AppManifest) = "sFoto-${m.versionCode}-${m.sha256.take(12)}"

    /** APK já baixado e conferido para [update], se existir. */
    fun pronto(update: AppUpdate): File? =
        File(dir, baseName(update.manifest) + ".apk").takeIf { it.exists() && it.length() == update.manifest.size }

    /** Apaga APKs e parciais que não são de [keep] (depois de instalar, ou quando sai versão nova). */
    fun limpar(keep: AppUpdate? = null) {
        val prefix = keep?.let { baseName(it.manifest) }
        dir.listFiles()?.forEach { if (prefix == null || !it.name.startsWith("$prefix.")) it.delete() }
    }

    suspend fun baixar(update: AppUpdate, onBytes: (Long) -> Unit = {}): File = withContext(Dispatchers.IO) {
        dir.mkdirs()
        limpar(keep = update)
        pronto(update)?.let { return@withContext it }
        val part = File(dir, baseName(update.manifest) + ".partial")
        val sha = try {
            baixador.baixar(update.link, part, update.manifest.size, onBytes)
        } catch (e: IOException) {
            if (e is HttpStatusException) part.delete()
            throw e
        }
        if (sha != update.manifest.sha256) {
            part.delete()
            throw CorruptDownloadException("APK ${update.manifest.versionName}")
        }
        val apk = File(dir, baseName(update.manifest) + ".apk")
        apk.delete()
        check(part.renameTo(apk)) { "Não foi possível salvar o APK" }
        apk
    }

    private fun ler(url: String): ByteArray {
        val conn = abrir(url).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw HttpStatusException(code)
            return conn.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > 64 * 1024) throw IOException("Manifesto grande demais")
                }
                out.toByteArray()
            }
        } finally {
            conn.disconnect()
        }
    }
}
