package br.saile.sfoto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import br.saile.sfoto.atualizacao.AgendaAtualizacao
import br.saile.sfoto.atualizacao.Atualizacoes
import br.saile.sfoto.camera.CameraScreen
import br.saile.sfoto.ui.SFotoTheme
import kotlinx.coroutines.launch

/** O app abre direto na câmera; galeria, lixeira e ajustes são páginas dela. Voltar na câmera fecha o app. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // como no sHub: confere a Release ao abrir (qualquer internet) e a cada 6 h no Wi-Fi, em segundo plano
        AgendaAtualizacao.agendar(this)
        if (savedInstanceState == null) lifecycleScope.launch { Atualizacoes.verificar(applicationContext) }
        setContent {
            SFotoTheme {
                CameraScreen(onBack = { finish() })
            }
        }
    }
}
