package br.saile.sfoto.atualizacao

import org.json.JSONObject
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/** O que a Release publicou: o APK de [versionCode]/[versionName], com [size] bytes e o [sha256] dele. */
data class AppManifest(val versionCode: Long, val versionName: String, val size: Long, val sha256: String) {
    companion object {
        const val PACOTE = "br.saile.sfoto"

        fun parse(raw: ByteArray): AppManifest {
            val o = JSONObject(String(raw, Charsets.UTF_8))
            require(o.getString("package") == PACOTE) { "manifesto de outro app" }
            val m = AppManifest(o.getLong("versionCode"), o.getString("versionName"), o.getLong("size"), o.getString("sha256").lowercase())
            require(m.size > 0 && m.sha256.matches(Regex("[0-9a-f]{64}"))) { "manifesto inválido" }
            require(m.versionName.matches(Regex("[0-9A-Za-z.\\-]+"))) { "versão inválida" }
            return m
        }
    }
}

/** Manifesto com assinatura que não confere com nenhuma chave embutida no app. */
class ManifestRejectedException : java.io.IOException("Manifesto com assinatura inválida")

/**
 * Verifica a assinatura ECDSA P-256 (DER/Base64) dos manifestos com as chaves públicas embutidas no app, como no sHub.
 * Aceita mais de uma chave (vírgula, espaço ou linha): um manifesto vale se qualquer uma conferir, o que permite trocar
 * a chave de publicação sem deixar os aparelhos sem atualização.
 */
class ManifestVerifier(publicKeysSpkiBase64: String) {
    private val keys = publicKeysSpkiBase64.split(',', ' ', '\n', '\r', '\t').map { it.trim() }.filter { it.isNotEmpty() }
        .map { KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(it))) }
        .also { require(it.isNotEmpty()) { "nenhuma chave pública de manifesto" } }

    fun verify(raw: ByteArray, signatureBase64: String): Boolean {
        val sig = runCatching { Base64.getDecoder().decode(signatureBase64.trim()) }.getOrNull() ?: return false
        return keys.any { key ->
            runCatching {
                Signature.getInstance("SHA256withECDSA").run {
                    initVerify(key)
                    update(raw)
                    verify(sig)
                }
            }.getOrDefault(false)
        }
    }
}
