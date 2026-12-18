package br.saile.sfoto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import br.saile.sfoto.camera.CameraScreen
import br.saile.sfoto.ui.SFotoTheme

/** O app abre direto na câmera; galeria, lixeira e ajustes são páginas dela. Voltar na câmera fecha o app. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            SFotoTheme {
                CameraScreen(onBack = { finish() })
            }
        }
    }
}
