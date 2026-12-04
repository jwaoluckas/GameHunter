package soares.lucas.joao.com.example.gamehunter.notificacoes

import android.content.Context
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import soares.lucas.joao.com.example.gamehunter.BuildConfig
import soares.lucas.joao.com.example.gamehunter.dados.ClienteItad
import soares.lucas.joao.com.example.gamehunter.dados.CriptografiaLocal
import soares.lucas.joao.com.example.gamehunter.dados.ErroItad
import soares.lucas.joao.com.example.gamehunter.dados.LeitorPromocoesItad
import soares.lucas.joao.com.example.gamehunter.dados.PreferenciasUsuario
import soares.lucas.joao.com.example.gamehunter.dados.PromocaoAtual
import soares.lucas.joao.com.example.gamehunter.dados.RepositorioFavoritos
import soares.lucas.joao.com.example.gamehunter.modelo.Jogo
import java.io.IOException

class VerificarPromocoesWorker(
    contexto: Context,
    parametros: WorkerParameters
) : CoroutineWorker(contexto, parametros) {

    companion object {
        // Impede disputa entre a tarefa periódica e a solicitada pela home.
        private val bloqueio = Mutex()
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        bloqueio.withLock { verificar() }
    }

    private suspend fun verificar(): Result {
        if (!PreferenciasUsuario(applicationContext).alertasPromocao) return Result.success()
        val usuario = FirebaseAuth.getInstance().currentUser ?: return Result.success()
        val solicitante = inputData.getString(AgendadorAlertasPromocao.CHAVE_USUARIO)
        if (solicitante != null && solicitante != usuario.uid) return Result.success()
        if (!NotificacoesPromocao.podeNotificar(applicationContext)) return Result.success()

        val consultas = applicationContext.getSharedPreferences("consultas_alertas_promocao", Context.MODE_PRIVATE)
        val ultimaConsulta = consultas.getLong(usuario.uid, -1L)
        if (!IntervaloConsultasPromocao.podeConsultar(ultimaConsulta, System.currentTimeMillis())) {
            return Result.success()
        }

        val favoritos = try {
            RepositorioFavoritos(applicationContext).listarParaAlertas().filter { it.idItad != null }
        } catch (erro: CancellationException) {
            throw erro
        } catch (_: Exception) {
            return Result.retry()
        }
        if (favoritos.isEmpty()) return Result.success()
        if (!sessaoAtiva(usuario.uid)) return Result.success()

        val promocoes = try {
            consultarPromocoes(favoritos.mapNotNull { it.idItad })
        } catch (erro: CancellationException) {
            throw erro
        } catch (erro: ErroItad) {
            return if (erro.tipo == ErroItad.Tipo.SEM_CHAVE || erro.tipo == ErroItad.Tipo.CHAVE_INVALIDA) {
                Result.failure()
            } else {
                Result.retry()
            }
        } catch (_: IOException) {
            return Result.retry()
        } catch (_: Exception) {
            return Result.failure()
        }

        val estados = EstadosAlertas(applicationContext)
        var todasProcessadas = true
        favoritos.forEach { jogo ->
            if (!sessaoAtiva(usuario.uid)) return Result.success()
            val id = jogo.idItad ?: return@forEach
            val atual = promocoes[id] ?: return@forEach
            val anterior = estados.ler(usuario.uid, id) ?: jogo.emPromocao
            val entrouEmPromocao = !anterior && atual.emPromocao
            val notificada = !entrouEmPromocao || NotificacoesPromocao.exibir(
                applicationContext,
                usuario.uid,
                id,
                jogo.titulo,
                atual.precoMedio,
                atual.desconto
            )
            if (notificada) estados.salvar(usuario.uid, id, atual.emPromocao)
            else todasProcessadas = false
        }
        // Falhas de rede não chegam aqui; não bloqueiam uma nova tentativa ao abrir.
        if (todasProcessadas && sessaoAtiva(usuario.uid)) {
            consultas.edit { putLong(usuario.uid, System.currentTimeMillis()) }
        }
        return Result.success()
    }

    private fun sessaoAtiva(uid: String): Boolean = !isStopped &&
        FirebaseAuth.getInstance().currentUser?.uid == uid &&
        PreferenciasUsuario(applicationContext).alertasPromocao &&
        NotificacoesPromocao.podeNotificar(applicationContext)

    private suspend fun consultarPromocoes(ids: List<String>): Map<String, PromocaoAtual> {
        val cliente = ClienteItad(BuildConfig.ITAD_API_KEY)
        return ids.distinct().chunked(50).flatMap { lote ->
            val resposta = cliente.consultar(
                "/games/prices/v3?country=BR&vouchers=false",
                JSONArray(lote).toString()
            )
            LeitorPromocoesItad.ler(resposta).values
        }.associateBy { it.idItad }
    }
}

private class EstadosAlertas(contexto: Context) {
    private val preferencias = contexto.getSharedPreferences("estados_alertas_promocao", Context.MODE_PRIVATE)

    fun ler(uid: String, idItad: String): Boolean? {
        val chave = chave(uid, idItad)
        val armazenado = preferencias.all[chave] ?: return null
        val texto = when (armazenado) {
            is String -> armazenado
            is Boolean -> armazenado.toString()
            else -> return null
        }
        val valor = CriptografiaLocal.descriptografarTexto(texto, chave) ?: return null
        if (!CriptografiaLocal.textoEstaCriptografado(texto)) {
            salvarProtegido(chave, valor)
        }
        return valor.toBooleanStrictOrNull()
    }

    fun salvar(uid: String, idItad: String, emPromocao: Boolean) {
        salvarProtegido(chave(uid, idItad), emPromocao.toString())
    }

    private fun salvarProtegido(chave: String, valor: String) {
        CriptografiaLocal.criptografarTexto(valor, chave)?.let { protegido ->
            preferencias.edit { putString(chave, protegido) }
        }
    }

    private fun chave(uid: String, idItad: String): String = "$uid:$idItad"
}
