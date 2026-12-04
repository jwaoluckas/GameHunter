package soares.lucas.joao.com.example.gamehunter.dados

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.net.URLDecoder
import soares.lucas.joao.com.example.gamehunter.modelo.TemaHome

class SelecaoTematicaItadTest {
    @Test fun selecionaSomenteTitulosExatosAgrupaPrecosEReutilizaCache() = runBlocking {
        var tempo = 0L
        val chamadas = mutableListOf<String>()
        val lotes = mutableListOf<String>()
        val selecao = SelecaoTematicaItad({ caminho, corpo ->
            chamadas += caminho
            when {
                caminho.startsWith("/games/search/") -> {
                    val titulo = URLDecoder.decode(caminho.substringAfter("title=").substringBefore("&"), "UTF-8")
                    JSONArray()
                        .put(JSONObject().put("id", "dlc").put("title", titulo).put("type", "dlc"))
                        .put(JSONObject().put("id", "outro").put("title", "$titulo Soundtrack").put("type", "game"))
                        .put(JSONObject().put("id", titulo).put("title", titulo).put("type", "game"))
                        .toString()
                }
                caminho.startsWith("/games/prices/") -> {
                    lotes += corpo!!
                    "[]"
                }
                else -> "{}"
            }
        }, { tempo })
        val jogos = selecao.carregar(TemaHome.MAIS_UMA_PARTIDA)
        assertEquals(TemaHome.MAIS_UMA_PARTIDA.titulos, jogos.map { it.titulo })
        val quantidade = TemaHome.MAIS_UMA_PARTIDA.titulos.size
        val consultasPorCarga = quantidade * 2 + 1 // Buscas + lote de preços + detalhes.
        assertEquals(quantidade, JSONArray(lotes.single()).length())
        assertEquals(consultasPorCarga, chamadas.size)
        assertEquals(jogos, selecao.carregar(TemaHome.MAIS_UMA_PARTIDA))
        assertEquals(consultasPorCarga, chamadas.size)
        tempo = 300_000L
        selecao.carregar(TemaHome.MAIS_UMA_PARTIDA)
        assertEquals(consultasPorCarga * 2, chamadas.size)
    }

    @Test fun ausenciaDeTitulosNaoCriaJogosNemConsultaPrecos() = runBlocking {
        val chamadas = mutableListOf<String>()
        val selecao = SelecaoTematicaItad({ caminho, _ ->
            chamadas += caminho
            "[]"
        }, { 0L })
        assertTrue(selecao.carregar(TemaHome.HEROIS).isEmpty())
        assertTrue(selecao.carregar(TemaHome.HEROIS).isEmpty())
        assertEquals(TemaHome.HEROIS.titulos.size, chamadas.size)
        assertTrue(chamadas.all { it.startsWith("/games/search/") })
    }

    @Test fun cancelamentoNaoViraResultadoVazioEmCache() = runBlocking {
        var cancelar = true
        var chamadas = 0
        val selecao = SelecaoTematicaItad({ _, _ ->
            chamadas++
            if (cancelar) throw CancellationException()
            "[]"
        }, { 0L })
        try {
            selecao.carregar(TemaHome.HEROIS)
            fail("O cancelamento deve ser propagado")
        } catch (_: CancellationException) { }
        cancelar = false
        assertTrue(selecao.carregar(TemaHome.HEROIS).isEmpty())
        assertEquals(TemaHome.HEROIS.titulos.size + 1, chamadas)
    }
}
