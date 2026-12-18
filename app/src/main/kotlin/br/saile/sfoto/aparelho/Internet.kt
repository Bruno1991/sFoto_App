package br.saile.sfoto.aparelho

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Internet de verdade em qualquer rede (Wi-Fi ou dados móveis): é o que libera o endereço do carimbo (Geocoder).
 * Validada = o Android confirmou acesso real; Wi-Fi com página de login (portal cativo) não conta.
 */
object Internet {
    fun available(context: Context): Boolean {
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return false
        return cm.getNetworkCapabilities(cm.activeNetwork)?.let {
            it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } == true
    }
}
