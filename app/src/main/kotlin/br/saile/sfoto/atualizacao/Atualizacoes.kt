package br.saile.sfoto.atualizacao

import android.content.Context
import br.saile.sfoto.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException

/** O que a tela mostra da atualização do app. */
data class EstadoAtualizacao(
    val verificando: Boolean = false,
    val atualizacao: AppUpdate? = null,
    val apkPronto: File? = null,
    /** Bytes baixados (null = sem download em andamento). */
    val baixados: Long? = null,
    val erro: String? = null,
    val ultimaVerificacao: Long? = null,
)

/** Estado da atualização do app, compartilhado pela tela e pelo trabalho em segundo plano. */
object Atualizacoes {
    private val _estado = MutableStateFlow(EstadoAtualizacao())
    val estado: StateFlow<EstadoAtualizacao> = _estado.asStateFlow()
    private val lock = Mutex()

    private fun atualizador(context: Context, soWifi: Boolean) = Atualizador(
        repo = BuildConfig.REPO,
        versaoAtual = BuildConfig.VERSION_CODE.toLong(),
        verifier = ManifestVerifier(BuildConfig.MANIFEST_PUBLIC_KEY),
        dir = File(context.applicationContext.filesDir, "updates"),
        abrir = Rede.abrir(context, soWifi),
    )

    /** Confere a última Release. [soWifi]: rodada automática. Erros de rede ficam no estado, sem exceção. */
    suspend fun verificar(context: Context, soWifi: Boolean = false): AppUpdate? = lock.withLock {
        val up = atualizador(context, soWifi)
        _estado.update { it.copy(verificando = true, erro = null) }
        try {
            val nova = up.verificar()
            if (nova == null) up.limpar()
            _estado.update { it.copy(verificando = false, atualizacao = nova, apkPronto = nova?.let(up::pronto), ultimaVerificacao = System.currentTimeMillis()) }
            nova
        } catch (e: CancellationException) {
            _estado.update { it.copy(verificando = false) }
            throw e
        } catch (e: Exception) {
            _estado.update { it.copy(verificando = false, erro = if (soWifi) null else mensagem(e)) }
            null
        }
    }

    /** Baixa a atualização conhecida; devolve o APK conferido, ou null com o erro no estado. */
    suspend fun baixar(context: Context, soWifi: Boolean = false): File? = lock.withLock {
        val nova = _estado.value.atualizacao ?: return@withLock null
        val up = atualizador(context, soWifi)
        _estado.update { it.copy(baixados = 0L, erro = null) }
        try {
            val apk = up.baixar(nova) { n -> _estado.update { it.copy(baixados = n) } }
            _estado.update { it.copy(baixados = null, apkPronto = apk) }
            apk
        } catch (e: CancellationException) {
            _estado.update { it.copy(baixados = null) }
            throw e
        } catch (e: Exception) {
            _estado.update { it.copy(baixados = null, erro = if (soWifi) null else mensagem(e)) }
            if (soWifi) throw e
            null
        }
    }

    private fun mensagem(e: Exception): String = when (e) {
        is NoNetworkException -> "Sem internet. Tente de novo com Wi-Fi ou dados móveis."
        is ManifestRejectedException -> "A publicação não confere com a assinatura do sFoto."
        is CorruptDownloadException -> "O arquivo baixado veio corrompido. Tente de novo."
        is HttpStatusException -> "O GitHub respondeu ${e.status}. Tente mais tarde."
        is IOException -> "Falha na conexão. Tente de novo."
        else -> "Não foi possível procurar atualização."
    }
}
