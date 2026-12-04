package soares.lucas.joao.com.example.gamehunter.modais

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.cancel
import soares.lucas.joao.com.example.gamehunter.componentes.CarregadorPrecosRegionais
import soares.lucas.joao.com.example.gamehunter.dados.Repositorios
import com.bumptech.glide.Glide
import soares.lucas.joao.com.example.gamehunter.formatarValorNaMoeda
import soares.lucas.joao.com.example.gamehunter.modelo.Moeda
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.net.toUri
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import soares.lucas.joao.com.example.gamehunter.R
import soares.lucas.joao.com.example.gamehunter.adaptadores.OfertaAdapter
import soares.lucas.joao.com.example.gamehunter.adaptadores.PrecoMoedaAdapter
import soares.lucas.joao.com.example.gamehunter.adicionarAoFlow
import soares.lucas.joao.com.example.gamehunter.dados.PreferenciasUsuario
import soares.lucas.joao.com.example.gamehunter.dados.RepositorioFavoritos
import soares.lucas.joao.com.example.gamehunter.databinding.ItemTagPlataformaBinding
import soares.lucas.joao.com.example.gamehunter.databinding.ModalJogoBinding
import soares.lucas.joao.com.example.gamehunter.exibirComoFolhaInferior
import soares.lucas.joao.com.example.gamehunter.formatarNota
import soares.lucas.joao.com.example.gamehunter.modelo.Jogo
import soares.lucas.joao.com.example.gamehunter.modelo.Oferta
import soares.lucas.joao.com.example.gamehunter.modelo.TipoConteudo
import java.util.Locale

// Modal com os DETALHES DO JOGO (RF03 e RF04): informações, preços, preço em outras
// moedas e as lojas onde comprar. Tocar em "Ir" abre a loja no navegador (RF09)
class ModalJogo(
    private val contexto: Context,
    private val jogo: Jogo
) {

    // Quantidade de lojas exibidas antes de tocar em "Ver mais lojas" e quantidade
    // de colunas da grade de preços por moeda
    companion object {
        private const val LOJAS_INICIAIS = 3
        private const val COLUNAS_MOEDAS = 3
        private const val MAXIMO_CARACTERISTICAS = 5

        private val TRADUCOES_TAGS = mapOf(
            "action" to "Ação",
            "adventure" to "Aventura",
            "strategy" to "Estratégia",
            "simulation" to "Simulação",
            "racing" to "Corrida",
            "sports" to "Esportes",
            "horror" to "Terror",
            "open world" to "Mundo aberto",
            "story rich" to "História rica",
            "singleplayer" to "Um jogador",
            "multiplayer" to "Multijogador",
            "co-op" to "Cooperativo",
            "online co-op" to "Cooperativo online",
            "local co-op" to "Cooperativo local",
            "first-person" to "Primeira pessoa",
            "third person" to "Terceira pessoa",
            "shooter" to "Tiro",
            "fantasy" to "Fantasia",
            "sci-fi" to "Ficção científica",
            "survival" to "Sobrevivência",
            "puzzle" to "Quebra-cabeça",
            "indie" to "Independente",
            "casual" to "Casual",
            "atmospheric" to "Atmosférico"
        )
    }

    private val binding = ModalJogoBinding.inflate(LayoutInflater.from(contexto))
    private val preferencias = PreferenciasUsuario(contexto)

    private val ofertas = jogo.ofertasPorPreco
    private var mostrandoTodasAsLojas = false

    private val ofertaAdapter = OfertaAdapter(ofertas.take(LOJAS_INICIAIS)) { oferta -> abrirLoja(oferta) }
    private val precoMoedaAdapter: PrecoMoedaAdapter = PrecoMoedaAdapter(preferencias.moedasSelecionadas) { tentarNovamente(it) }
    private val escopo = contexto.criarEscopoDoModal()
    private val carregador = CarregadorPrecosRegionais(escopo, Repositorios.jogos(contexto), jogo.idItad) {
        precoMoedaAdapter.atualizarPrecos(it)
    }

    // Favoritos locais do usuário logado e se ESTE jogo está entre eles
    private val favoritos = RepositorioFavoritos(contexto)
    private var favorito = false

    private fun tentarNovamente(moeda: Moeda) {
        carregador.carregar(listOf(moeda))
    }

    // Preenche cada parte do modal, cria o AlertDialog com o layout e o exibe
    // na parte de baixo da tela
    fun exibir() {
        preencherInformacoes()
        configurarFavorito()
        preencherPrecos()
        configurarMoedas()
        configurarLojas()

        val dialogo = AlertDialog.Builder(contexto)
            .setView(binding.root)
            .create()

        dialogo.setOnDismissListener { escopo.cancel() }
        binding.btnFechar.setOnClickListener { dialogo.dismiss() }
        exibirComoFolhaInferior(dialogo)
        carregador.carregar(preferencias.moedasSelecionadas)
    }

    // Capa, nome, "gênero · desenvolvedora · ano", nota, plataformas e resumo.
    // Enquanto não há imagem, a capa mostra o título sobre um degradê.
    // Cada plataforma vira uma etiqueta criada a partir do layout item_tag_plataforma
    // e colocada no Flow, ao lado da caixa de avaliação.
    private fun preencherInformacoes() {
        binding.frameCapa.clipToOutline = true
        Glide.with(binding.imgCapa).load(jogo.capaUrl).centerCrop().into(binding.imgCapa)
        binding.txtTituloCapa.text = jogo.titulo
        binding.imgCapa.contentDescription = contexto.getString(R.string.desc_capa_jogo, jogo.titulo)

        binding.txtNome.text = jogo.titulo
        binding.txtInformacoes.text = listOf(
            jogo.genero.ifBlank { contexto.getString(R.string.itad_indisponivel) },
            jogo.desenvolvedora.ifBlank { contexto.getString(R.string.itad_indisponivel) },
            jogo.anoLancamento.takeIf { it > 0 }?.toString() ?: contexto.getString(R.string.itad_indisponivel)
        ).joinToString(" · ")

        val nota = formatarNota(jogo.nota)
        binding.txtNota.text = nota
        binding.caixaAvaliacao.contentDescription = contexto.getString(R.string.desc_nota_detalhe, nota)

        val inflater = LayoutInflater.from(contexto)
        jogo.plataformas.forEach { plataforma ->
            val etiqueta = ItemTagPlataformaBinding.inflate(inflater).root
            etiqueta.text = plataforma.sigla
            adicionarAoFlow(binding.flowPlataformas, etiqueta)
        }

        binding.txtCaracteristicas.text = textoCaracteristicas()
    }

    private fun textoCaracteristicas(): String {
        val caracteristicas = jogo.tags.asSequence()
            .map { tag -> TRADUCOES_TAGS[tag.lowercase(Locale.ROOT)] ?: tag }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(MAXIMO_CARACTERISTICAS)
            .toList()
        if (caracteristicas.isNotEmpty()) return caracteristicas.joinToString(" · ")

        return contexto.getString(when (jogo.tipoConteudo) {
            TipoConteudo.JOGO -> R.string.detalhe_caracteristicas_jogo
            TipoConteudo.DLC -> R.string.detalhe_caracteristicas_dlc
            TipoConteudo.OUTRO -> R.string.detalhe_caracteristicas_outro
        })
    }

    // Estrela de FAVORITAR na capa. Começa vazia e desabilitada enquanto o armazenamento
    // local responde se o jogo já é favorito; ao receber a resposta, mostra o estado salvo.
    // Se a leitura falhar, avisa com um Toast e libera o botão
    // mesmo assim, para o usuário poder favoritar
    private fun configurarFavorito() {
        mostrarEstrela(false)
        binding.btnFavoritar.isEnabled = false

        favoritos.verificar(
            jogo,
            aoTerminar = { jaEFavorito ->
                favorito = jaEFavorito
                mostrarEstrela(jaEFavorito)
                binding.btnFavoritar.isEnabled = true
            },
            aoFalhar = {
                binding.btnFavoritar.isEnabled = true
                Toast.makeText(contexto, R.string.erro_favoritos_carregar, Toast.LENGTH_SHORT).show()
            }
        )

        binding.btnFavoritar.setOnClickListener { alternarFavorito() }
    }

    // Toque na estrela: a tela muda NA HORA (preenchida = salvo, vazia = removido) e o
    // armazenamento local é atualizado em seguida. Se a gravação falhar, a estrela volta ao
    // estado anterior e um Toast avisa o usuário. O "if" evita desfazer um toque mais
    // recente caso o usuário tenha tocado de novo antes da falha chegar
    private fun alternarFavorito() {
        val novoEstado = !favorito
        favorito = novoEstado
        mostrarEstrela(novoEstado)

        val desfazer = {
            if (favorito == novoEstado) {
                favorito = !novoEstado
                mostrarEstrela(!novoEstado)
            }
            Toast.makeText(contexto, R.string.erro_favoritos_salvar, Toast.LENGTH_SHORT).show()
        }

        if (novoEstado) favoritos.adicionar(jogo, desfazer) else favoritos.remover(jogo, desfazer)
    }

    // Troca o ícone (vazia/preenchida) e o texto lido pelo leitor de tela, que diz
    // o que o toque vai fazer ("Adicionar aos favoritos" ou "Remover dos favoritos")
    private fun mostrarEstrela(ehFavorito: Boolean) {
        binding.btnFavoritar.setImageResource(
            if (ehFavorito) R.drawable.ic_estrela_preenchida else R.drawable.ic_estrela_vazia
        )
        binding.btnFavoritar.contentDescription = contexto.getString(
            if (ehFavorito) R.string.desc_remover_favorito else R.string.desc_adicionar_favorito
        )
    }

    // Preço de lançamento, média de hoje e o selo de desconto (escondido quando o
    // jogo não está em promoção)
    private fun preencherPrecos() {
        binding.txtPrecoLancamento.text =
            formatarValorNaMoeda(contexto, Moeda.BRL, jogo.precoLancamento)
        binding.txtPrecoMedio.text =
            formatarValorNaMoeda(contexto, Moeda.BRL, jogo.precoMedioHoje)

        if (jogo.emPromocao) {
            binding.txtDesconto.text = contexto.getString(R.string.detalhe_desconto, jogo.desconto)
            binding.txtDesconto.visibility = View.VISIBLE
        } else {
            binding.txtDesconto.visibility = View.GONE
        }
    }

    // Grade de até 3 colunas, adaptada ao espaço necessário para os valores. "Escolher moedas"
    // abre o modal Comparar moedas; depois de aplicar, a grade é atualizada com as
    // novas moedas salvas nas preferências
    private fun configurarMoedas() {
        binding.rvPrecosMoedas.layoutManager = GridLayoutManager(contexto, COLUNAS_MOEDAS)
        binding.rvPrecosMoedas.adapter = precoMoedaAdapter

        binding.rvPrecosMoedas.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) atualizarColunasMoedas()
        }
        precoMoedaAdapter.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {
            override fun onChanged() {
                atualizarColunasMoedas()
            }
        })
        atualizarColunasMoedas()

        binding.btnEscolherMoedas.setOnClickListener {
            ModalCompararMoedas(contexto, jogo) {
                precoMoedaAdapter.atualizarMoedas(preferencias.moedasSelecionadas)
                carregador.carregar(preferencias.moedasSelecionadas)
            }.exibir()
        }
    }

    private fun atualizarColunasMoedas() {
        // Aguarda a medição e evita alterar a grade durante um layout do RecyclerView.
        binding.rvPrecosMoedas.post {
            val grade = binding.rvPrecosMoedas
            val largura = grade.width - grade.paddingLeft - grade.paddingRight
            if (largura <= 0) return@post
            val larguraCard = precoMoedaAdapter.larguraMinimaDoCard(grade).coerceAtLeast(1)
            val colunas = (largura / larguraCard).coerceIn(1, COLUNAS_MOEDAS)
            val gerenciador = grade.layoutManager as GridLayoutManager
            if (gerenciador.spanCount != colunas) gerenciador.spanCount = colunas
        }
    }

    // Lista de lojas, da mais barata para a mais cara. Mostra só as primeiras e o
    // botão "Ver mais lojas" alterna entre a lista curta e a completa (o botão
    // nem aparece quando o jogo tem poucas lojas)
    private fun configurarLojas() {
        binding.rvOfertas.layoutManager = LinearLayoutManager(contexto)
        binding.rvOfertas.adapter = ofertaAdapter

        binding.btnVerMaisLojas.visibility =
            if (ofertas.size > LOJAS_INICIAIS) View.VISIBLE else View.GONE

        binding.btnVerMaisLojas.setOnClickListener {
            mostrandoTodasAsLojas = !mostrandoTodasAsLojas

            if (mostrandoTodasAsLojas) {
                ofertaAdapter.atualizarOfertas(ofertas)
                binding.btnVerMaisLojas.setText(R.string.detalhe_ver_menos_lojas)
            } else {
                ofertaAdapter.atualizarOfertas(ofertas.take(LOJAS_INICIAIS))
                binding.btnVerMaisLojas.setText(R.string.detalhe_ver_mais_lojas)
            }
        }
    }

    // Abre a página da loja no navegador com uma Intent implícita (ACTION_VIEW).
    // Antes, confere se existe algum app capaz de abrir o link; se não houver,
    // avisa o usuário com um Toast
    private fun abrirLoja(oferta: Oferta) {
        val url = oferta.url ?: oferta.loja?.linkDeBusca(jogo.titulo) ?: return
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())

        if (intent.resolveActivity(contexto.packageManager) != null) {
            contexto.startActivity(intent)
        } else {
            Toast.makeText(contexto, R.string.erro_abrir_link, Toast.LENGTH_SHORT).show()
        }
    }
}
