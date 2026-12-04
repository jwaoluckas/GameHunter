package soares.lucas.joao.com.example.gamehunter.notificacoes

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.workDataOf
import com.google.firebase.auth.FirebaseAuth
import soares.lucas.joao.com.example.gamehunter.dados.PreferenciasUsuario
import java.util.concurrent.TimeUnit

object AgendadorAlertasPromocao {
    private const val NOME_TRABALHO = "verificar_promocoes_favoritos"
    private const val INTERVALO_HORAS = 6L
    private const val TAG_ABERTURA = "verificar_promocoes_ao_abrir"
    internal const val CHAVE_USUARIO = "uid_solicitante"

    fun verificarAoAbrir(contexto: Context) {
        if (!PreferenciasUsuario(contexto).alertasPromocao ||
            !NotificacoesPromocao.podeNotificar(contexto)) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val requisicao = OneTimeWorkRequestBuilder<VerificarPromocoesWorker>()
            .setInputData(workDataOf(CHAVE_USUARIO to uid))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .addTag(TAG_ABERTURA)
            .build()
        WorkManager.getInstance(contexto).enqueueUniqueWork(
            "$TAG_ABERTURA:$uid", ExistingWorkPolicy.KEEP, requisicao
        )
    }

    fun sincronizar(contexto: Context) {
        val workManager = WorkManager.getInstance(contexto)
        if (!PreferenciasUsuario(contexto).alertasPromocao) {
            workManager.cancelUniqueWork(NOME_TRABALHO)
            workManager.cancelAllWorkByTag(TAG_ABERTURA)
            return
        }

        val restricoes = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val requisicao = PeriodicWorkRequestBuilder<VerificarPromocoesWorker>(
            INTERVALO_HORAS,
            TimeUnit.HOURS
        ).setConstraints(restricoes).build()

        workManager.enqueueUniquePeriodicWork(
            NOME_TRABALHO,
            ExistingPeriodicWorkPolicy.KEEP,
            requisicao
        )
    }
}
