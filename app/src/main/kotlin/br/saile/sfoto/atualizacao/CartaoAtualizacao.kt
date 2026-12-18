package br.saile.sfoto.atualizacao

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import br.saile.sfoto.BuildConfig
import br.saile.sfoto.comum.Formats
import kotlinx.coroutines.launch
import java.io.File

/** Atualização do app nas Configurações: versão instalada, procurar, baixar (qualquer internet) e instalar. */
@Composable
fun CartaoAtualizacao() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s by Atualizacoes.estado.collectAsState()
    val notificacoes = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notificacoes.launch(Manifest.permission.POST_NOTIFICATIONS)
        if (!s.verificando && s.baixados == null) Atualizacoes.verificar(context)
    }
    // recebe o APK em vez de ler `s`: logo depois do download o collectAsState ainda não trouxe o estado novo
    fun instalar(apk: File) {
        if (!Instalador.podeInstalar(context)) Instalador.abrirPermissao(context) else Instalador.instalar(context, apk)
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Atualização do app", style = MaterialTheme.typography.titleMedium)
        Text("Versão instalada: ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val nova = s.atualizacao
        val baixados = s.baixados
        val apk = s.apkPronto
        when {
            s.verificando -> Text("Procurando atualização…")
            baixados != null && nova != null -> {
                Text("Baixando sFoto ${nova.manifest.versionName}: ${Formats.bytes(baixados)} de ${Formats.bytes(nova.manifest.size)}")
                LinearProgressIndicator(progress = { (baixados.toFloat() / nova.manifest.size).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            }
            nova != null && apk != null -> {
                Text("sFoto ${nova.manifest.versionName} pronto para instalar.")
                Button(onClick = { instalar(apk) }, modifier = Modifier.fillMaxWidth()) { Text("Instalar") }
            }
            nova != null -> {
                Text("sFoto ${nova.manifest.versionName} disponível (${Formats.bytes(nova.manifest.size)}).")
                Button(onClick = { scope.launch { Atualizacoes.baixar(context)?.let(::instalar) } }, modifier = Modifier.fillMaxWidth()) { Text("Baixar e instalar") }
            }
            s.ultimaVerificacao != null && s.erro == null -> Text("O sFoto está em dia.")
        }
        s.erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (!s.verificando && baixados == null && apk == null) {
            OutlinedButton(onClick = { scope.launch { Atualizacoes.verificar(context) } }, modifier = Modifier.fillMaxWidth()) { Text("Procurar atualização") }
        }
    }
}
