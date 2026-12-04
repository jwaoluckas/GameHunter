package soares.lucas.joao.com.example.gamehunter.dados

import android.content.Context
import androidx.core.content.edit
import soares.lucas.joao.com.example.gamehunter.modelo.Moeda

// Dados locais protegidos com AES-GCM. Valores antigos em texto puro sao migrados
// automaticamente na primeira leitura, sem alterar as telas que usam esta classe.
class PreferenciasUsuario(contexto: Context) {

    companion object {
        private const val NOME_ARQUIVO = "preferencias_gamehunter"
        private const val CHAVE_NOME = "nome"
        private const val CHAVE_EMAIL = "email"
        private const val CHAVE_DATA_NASCIMENTO = "data_nascimento"
        private const val CHAVE_FOTO_CAMINHO = "foto_caminho"
        private const val CHAVE_MOEDA_PADRAO = "moeda_padrao"
        private const val CHAVE_ALERTAS_PROMOCAO = "alertas_promocao"
        private const val CHAVE_MOEDAS_SELECIONADAS = "moedas_selecionadas"

        private val MOEDA_PADRAO = Moeda.BRL
    }

    private val preferences = contexto.getSharedPreferences(NOME_ARQUIVO, Context.MODE_PRIVATE)

    val nome: String
        get() = lerTexto(CHAVE_NOME, "")

    val email: String
        get() = lerTexto(CHAVE_EMAIL, "")

    val dataNascimento: String
        get() = lerTexto(CHAVE_DATA_NASCIMENTO, "")

    // Cada UID usa uma chave diferente para nao misturar caminhos entre contas.
    fun fotoCaminho(uid: String): String = lerTexto("${CHAVE_FOTO_CAMINHO}_$uid", "")

    val alertasPromocao: Boolean
        get() = lerTexto(CHAVE_ALERTAS_PROMOCAO, true.toString())
            .toBooleanStrictOrNull() ?: true

    val moedaPadrao: Moeda
        get() {
            val codigo = lerTexto(CHAVE_MOEDA_PADRAO, MOEDA_PADRAO.name)
            return Moeda.entries.find { it.name == codigo } ?: MOEDA_PADRAO
        }

    val moedasSelecionadas: List<Moeda>
        get() {
            val codigos = lerTexto(CHAVE_MOEDAS_SELECIONADAS, "").split(",")
            val moedas = codigos.mapNotNull { codigo ->
                Moeda.entries.find { it.name == codigo }
            }
            return moedas.ifEmpty { listOf(moedaPadrao) }
        }

    fun salvarEmail(email: String) {
        salvarTexto(CHAVE_EMAIL, email)
    }

    fun salvarPerfil(nome: String, email: String, dataNascimento: String) {
        val nomeProtegido = proteger(nome, CHAVE_NOME)
        val emailProtegido = proteger(email, CHAVE_EMAIL)
        val dataProtegida = proteger(dataNascimento, CHAVE_DATA_NASCIMENTO)
        preferences.edit {
            if (nomeProtegido != null) putString(CHAVE_NOME, nomeProtegido)
            if (emailProtegido != null) putString(CHAVE_EMAIL, emailProtegido)
            if (dataProtegida != null) putString(CHAVE_DATA_NASCIMENTO, dataProtegida)
        }
    }

    fun salvarFotoPerfil(uid: String, caminho: String) {
        salvarTexto("${CHAVE_FOTO_CAMINHO}_$uid", caminho)
    }

    fun salvarPreferencias(moedaPadrao: Moeda, alertasPromocao: Boolean) {
        val mudouMoedaPadrao = moedaPadrao != this.moedaPadrao
        val moedaProtegida = proteger(moedaPadrao.name, CHAVE_MOEDA_PADRAO)
        val selecaoProtegida = if (mudouMoedaPadrao) {
            proteger(moedaPadrao.name, CHAVE_MOEDAS_SELECIONADAS)
        } else null
        val alertasProtegidos = proteger(alertasPromocao.toString(), CHAVE_ALERTAS_PROMOCAO)
        preferences.edit {
            // Trocar a referência inicia a comparação só com essa moeda. Salvar
            // outras configurações preserva as moedas adicionadas manualmente.
            if (moedaProtegida != null && (!mudouMoedaPadrao || selecaoProtegida != null)) {
                putString(CHAVE_MOEDA_PADRAO, moedaProtegida)
                if (selecaoProtegida != null) {
                    putString(CHAVE_MOEDAS_SELECIONADAS, selecaoProtegida)
                }
            }
            if (alertasProtegidos != null) {
                putString(CHAVE_ALERTAS_PROMOCAO, alertasProtegidos)
            }
        }
    }

    fun salvarMoedasSelecionadas(moedas: List<Moeda>) {
        salvarTexto(
            CHAVE_MOEDAS_SELECIONADAS,
            moedas.joinToString(",") { it.name }
        )
    }

    // Tambem aceita Boolean das versoes anteriores e o converte para texto cifrado.
    private fun lerTexto(chave: String, padrao: String): String {
        val armazenado = preferences.all[chave] ?: return padrao
        val texto = when (armazenado) {
            is String -> armazenado
            is Boolean, is Number -> armazenado.toString()
            else -> return padrao
        }
        val valor = CriptografiaLocal.descriptografarTexto(texto, chave) ?: return padrao
        if (!CriptografiaLocal.textoEstaCriptografado(texto)) {
            salvarTexto(chave, valor)
        }
        return valor
    }

    private fun salvarTexto(chave: String, valor: String) {
        proteger(valor, chave)?.let { protegido ->
            preferences.edit { putString(chave, protegido) }
        }
    }

    private fun proteger(valor: String, chave: String): String? =
        CriptografiaLocal.criptografarTexto(valor, chave)
}
