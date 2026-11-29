package soares.lucas.joao.com.example.gamehunter.dados

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// Criptografia simetrica dos dados locais. A chave AES e gerada dentro do Android
// Keystore e nunca e gravada no APK, no SharedPreferences ou nos arquivos do app.
internal object CriptografiaLocal {
    private const val ALIAS_CHAVE = "gamehunter_dados_locais_v1"
    private const val PROVEDOR_CHAVE = "AndroidKeyStore"
    private const val TRANSFORMACAO = "AES/GCM/NoPadding"
    private const val TAMANHO_TAG_BITS = 128
    private const val TAMANHO_IV = 12
    private const val PREFIXO_TEXTO = "GH1:"
    private val CABECALHO_ARQUIVO = byteArrayOf(
        'G'.code.toByte(), 'H'.code.toByte(), 'F'.code.toByte(), 1
    )

    fun textoEstaCriptografado(valor: String): Boolean = valor.startsWith(PREFIXO_TEXTO)

    fun criptografarTexto(valor: String, contexto: String): String? = runCatching {
        val cifra = novaCifra(Cipher.ENCRYPT_MODE)
        cifra.updateAAD(contexto.toByteArray(Charsets.UTF_8))
        val conteudo = cifra.doFinal(valor.toByteArray(Charsets.UTF_8))
        PREFIXO_TEXTO + Base64.encodeToString(cifra.iv + conteudo, Base64.NO_WRAP)
    }.getOrNull()

    fun descriptografarTexto(valor: String, contexto: String): String? {
        if (!textoEstaCriptografado(valor)) return valor
        return runCatching {
            val pacote = Base64.decode(valor.removePrefix(PREFIXO_TEXTO), Base64.NO_WRAP)
            require(pacote.size > TAMANHO_IV)
            val iv = pacote.copyOfRange(0, TAMANHO_IV)
            val conteudo = pacote.copyOfRange(TAMANHO_IV, pacote.size)
            val cifra = novaCifra(Cipher.DECRYPT_MODE, iv)
            cifra.updateAAD(contexto.toByteArray(Charsets.UTF_8))
            String(cifra.doFinal(conteudo), Charsets.UTF_8)
        }.getOrNull()
    }

    fun arquivoEstaCriptografado(arquivo: File): Boolean = runCatching {
        FileInputStream(arquivo).use { entrada ->
            val cabecalho = ByteArray(CABECALHO_ARQUIVO.size)
            entrada.read(cabecalho) == cabecalho.size &&
                cabecalho.contentEquals(CABECALHO_ARQUIVO)
        }
    }.getOrDefault(false)

    fun abrirSaidaCriptografada(arquivo: File, contexto: String): OutputStream {
        val cifra = novaCifra(Cipher.ENCRYPT_MODE)
        cifra.updateAAD(contexto.toByteArray(Charsets.UTF_8))
        val arquivoSaida = FileOutputStream(arquivo)
        return try {
            arquivoSaida.write(CABECALHO_ARQUIVO)
            arquivoSaida.write(cifra.iv)
            CipherOutputStream(arquivoSaida, cifra)
        } catch (erro: Exception) {
            arquivoSaida.close()
            throw erro
        }
    }

    fun lerArquivoCriptografado(arquivo: File, contexto: String): ByteArray? = runCatching {
        DataInputStream(FileInputStream(arquivo)).use { entrada ->
            val cabecalho = ByteArray(CABECALHO_ARQUIVO.size)
            entrada.readFully(cabecalho)
            require(cabecalho.contentEquals(CABECALHO_ARQUIVO))
            val iv = ByteArray(TAMANHO_IV)
            entrada.readFully(iv)
            val cifra = novaCifra(Cipher.DECRYPT_MODE, iv)
            cifra.updateAAD(contexto.toByteArray(Charsets.UTF_8))
            cifra.doFinal(entrada.readBytes())
        }
    }.getOrNull()

    private fun novaCifra(modo: Int, iv: ByteArray? = null): Cipher =
        Cipher.getInstance(TRANSFORMACAO).apply {
            if (modo == Cipher.ENCRYPT_MODE) {
                init(modo, obterOuCriarChave())
            } else {
                require(iv != null && iv.size == TAMANHO_IV)
                init(modo, obterOuCriarChave(), GCMParameterSpec(TAMANHO_TAG_BITS, iv))
            }
        }

    @Synchronized
    private fun obterOuCriarChave(): SecretKey {
        val repositorio = KeyStore.getInstance(PROVEDOR_CHAVE).apply { load(null) }
        (repositorio.getKey(ALIAS_CHAVE, null) as? SecretKey)?.let { return it }

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVEDOR_CHAVE).apply {
            init(
                KeyGenParameterSpec.Builder(
                    ALIAS_CHAVE,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
        }.generateKey()
    }
}
