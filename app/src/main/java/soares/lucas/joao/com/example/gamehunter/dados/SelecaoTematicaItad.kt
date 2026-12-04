package soares.lucas.joao.com.example.gamehunter.dados

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale
import soares.lucas.joao.com.example.gamehunter.modelo.Jogo
import soares.lucas.joao.com.example.gamehunter.modelo.TemaHome

/** Seleção editorial pequena. Não depende dos filtros ou do ranking da home. */
internal class SelecaoTematicaItad(
    private val consultar: suspend (String, String?) -> String,
    private val agora: () -> Long
) {
    private data class Entrada(val instante: Long, val jogos: List<Jogo>)
    private val cache = mutableMapOf<TemaHome, Entrada>()
    private val mutex = Mutex()

    suspend fun carregar(tema: TemaHome): List<Jogo> = mutex.withLock {
        cache[tema]?.takeIf { agora() - it.instante < 300_000 }?.let { return@withLock it.jogos }
        val bases = tema.titulos.mapNotNull { titulo ->
            val caminho = "/games/search/v1?title=${URLEncoder.encode(titulo, "UTF-8")}&results=5"
            JSONArray(consultar(caminho, null)).objetos().firstOrNull {
                it.optString("type") == "game" && normalizar(it.optString("title")) == normalizar(titulo)
            }
        }.distinctBy { it.getString("id") }
        val jogos = if (bases.isEmpty()) emptyList() else {
            // Um único pedido de preços por seção; detalhes só dos títulos selecionados.
            val ids = JSONArray(bases.map { it.getString("id") }).toString()
            val precos = JSONArray(consultar("/games/prices/v3?country=BR&vouchers=false", ids))
                .objetos().associateBy { it.getString("id") }
            bases.map { base ->
                val id = base.getString("id")
                val detalhes = try {
                    JSONObject(consultar("/games/info/v2?id=${URLEncoder.encode(id, "UTF-8")}", null))
                } catch (erro: ErroItad) {
                    if (erro.tipo != ErroItad.Tipo.NAO_ENCONTRADO) throw erro
                    JSONObject()
                }
                MapeadorItad.jogo(base, detalhes, precos[id])
            }
        }
        cache[tema] = Entrada(agora(), jogos)
        jogos
    }

    private fun normalizar(titulo: String): String = Normalizer.normalize(titulo, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]"), "")
}
