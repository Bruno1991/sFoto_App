package br.saile.sfoto.atualizacao

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.net.HttpURLConnection
import java.net.URL

/**
 * Redes da atualização, como no sHub: a automática só no Wi-Fi sem cobrança; a que o usuário pede usa qualquer rede
 * com internet validada (dados móveis também). A conexão é aberta direto na rede escolhida.
 */
object Rede {
    private fun cm(context: Context) = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    private fun ok(cm: ConnectivityManager, n: Network?, soWifi: Boolean): Boolean = n != null && cm.getNetworkCapabilities(n)?.let {
        it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            (!soWifi || (it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)))
    } == true

    fun rede(context: Context, soWifi: Boolean): Network? {
        val cm = cm(context) ?: return null
        return cm.activeNetwork.takeIf { ok(cm, it, soWifi) } ?: cm.allNetworks.firstOrNull { ok(cm, it, soWifi) }
    }

    fun abrir(context: Context, soWifi: Boolean): (String) -> HttpURLConnection = { url ->
        val net = rede(context, soWifi) ?: throw NoNetworkException(if (soWifi) "Sem Wi-Fi" else "Sem internet")
        (net.openConnection(URL(url)) as HttpURLConnection).apply {
            setRequestProperty("User-Agent", "sFoto-Android")
        }
    }
}
