package br.saile.sfoto.atualizacao

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/**
 * Atualização automática, como no sHub: a cada 6 h, só no Wi-Fi sem cobrança e com espaço, confere a Release e baixa o
 * APK novo. O APK nunca é instalado sozinho (o Android exige toque): uma notificação leva à instalação. Se o Wi-Fi
 * cair, o download retoma na próxima rodada.
 */
class TrabalhoAtualizacao(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val avisar = try {
            val nova = Atualizacoes.verificar(applicationContext, soWifi = true) ?: return Result.success()
            val jaPronto = Atualizacoes.estado.value.apkPronto != null
            Atualizacoes.baixar(applicationContext, soWifi = true)
            nova.takeIf { !jaPronto }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.retry()
        }
        avisar?.let { Notificacao.pronto(applicationContext, it) }
        return Result.success()
    }
}

object AgendaAtualizacao {
    private const val TRABALHO = "sfoto-atualizacao-automatica"

    fun agendar(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .setRequiresStorageNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<TrabalhoAtualizacao>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(TRABALHO, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}

/** Notificação "pronto para instalar" (só se o usuário permitiu notificações). */
object Notificacao {
    private const val CANAL = "sfoto_atualizacoes"
    private const val ID = 3001

    fun pronto(context: Context, up: AppUpdate) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CANAL) == null) {
            nm.createNotificationChannel(NotificationChannel(CANAL, "Atualizações do sFoto", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val abrir = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        NotificationManagerCompat.from(context).notify(ID, NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("sFoto ${up.manifest.versionName} pronto para instalar")
            .setContentText("Toque para abrir e instalar em Configurações.")
            .setContentIntent(abrir).setAutoCancel(true).build())
    }
}
