package soares.lucas.joao.com.example.gamehunter

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import soares.lucas.joao.com.example.gamehunter.dados.PreferenciasUsuario
import soares.lucas.joao.com.example.gamehunter.databinding.ActivityPrincipalBinding
import soares.lucas.joao.com.example.gamehunter.databinding.DialogMenuPerfilBinding
import soares.lucas.joao.com.example.gamehunter.notificacoes.AgendadorAlertasPromocao

// Tela PRINCIPAL, aberta depois do login. Mostra o header (logo + perfil) e hospeda
// o InicioFragment, que tem o conteúdo da tela
class PrincipalActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ATUALIZAR_PERFIL = "atualizar_perfil_ao_abrir"
    }

    private lateinit var binding: ActivityPrincipalBinding
    private val solicitarPermissaoNotificacoes =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedida ->
            if (concedida) AgendadorAlertasPromocao.verificarAoAbrir(this)
        }

    // Cria a tela e coloca o InicioFragment no container com o supportFragmentManager.
    // O "if" evita adicionar o Fragment de novo quando a tela é recriada (ex.: girar o
    // celular), pois nesse caso o Android já o restaura sozinho
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPrincipalBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.containerFragment, InicioFragment())
                .commit()
        }

        binding.btnPerfil.setOnClickListener { mostrarMenuPerfil() }
        configurarBotaoVoltar()
        prepararAlertasPromocao()
        if (intent.getBooleanExtra(EXTRA_ATUALIZAR_PERFIL, false)) {
            intent.removeExtra(EXTRA_ATUALIZAR_PERFIL)
            atualizarPerfilEmSegundoPlano()
        }
    }

    override fun onResume() {
        super.onResume()
        AgendadorAlertasPromocao.verificarAoAbrir(this)
        // Atualiza também quando o usuário volta após salvar uma nova foto.
        binding.btnPerfil.apply {
            clipToOutline = true
            scaleType = ImageView.ScaleType.CENTER
            setImageResource(R.drawable.ic_perfil)
        }
        FirebaseAuth.getInstance().currentUser?.uid?.let { uid ->
            carregarFotoPerfil(binding.btnPerfil, PreferenciasUsuario(this).fotoCaminho(uid))
        }
    }

    // A home usa o perfil local enquanto a sessão e os dados remotos são atualizados.
    private fun atualizarPerfilEmSegundoPlano() {
        val autenticacao = FirebaseAuth.getInstance()
        val usuario = autenticacao.currentUser ?: return
        val contexto = applicationContext
        usuario.reload().addOnCompleteListener { resultado ->
            // Não aplica dados de uma sessão que já foi encerrada ou substituída.
            val usuarioAtual = autenticacao.currentUser
            if (usuarioAtual != null && usuarioAtual.uid != usuario.uid) return@addOnCompleteListener
            if (usuarioAtual == null || resultado.exception is FirebaseAuthInvalidUserException) {
                if (!isFinishing && !isDestroyed) sair()
                return@addOnCompleteListener
            }
            // Falhas de conexão não encerram uma sessão local existente.
            val email = autenticacao.currentUser?.email.orEmpty()
            FirebaseFirestore.getInstance().collection("usuarios").document(usuario.uid)
                .get()
                .addOnSuccessListener { documento ->
                    if (autenticacao.currentUser?.uid != usuario.uid) return@addOnSuccessListener
                    val preferencias = PreferenciasUsuario(contexto)
                    val emailDocumento = documento.getString("email").orEmpty()
                    if (documento.exists()) {
                        preferencias.salvarPerfil(
                            documento.getString("nome").orEmpty(),
                            email.ifEmpty { emailDocumento },
                            documento.getString("dataNascimento").orEmpty()
                        )
                        if (email.isNotBlank() && email != emailDocumento) {
                            documento.reference.set(mapOf("email" to email), SetOptions.merge())
                        }
                    } else {
                        preferencias.salvarEmail(email)
                    }
                }
                .addOnFailureListener {
                    if (autenticacao.currentUser?.uid == usuario.uid) {
                        PreferenciasUsuario(contexto).salvarEmail(email)
                    }
                }
        }
    }

    private fun prepararAlertasPromocao() {
        AgendadorAlertasPromocao.sincronizar(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            PreferenciasUsuario(this).alertasPromocao &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            solicitarPermissaoNotificacoes.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Menu do perfil (Configurações, Favoritos e Sair), feito com um AlertDialog usando o
    // layout dialog_menu_perfil.xml. Nome e e-mail vêm das preferências salvas no Login,
    // Cadastro e Configurações; sem nome salvo, aparece "Jogador".
    // Cada item fecha o menu antes de abrir a tela correspondente
    private fun mostrarMenuPerfil() {
        val menuBinding = DialogMenuPerfilBinding.inflate(layoutInflater)
        val preferencias = PreferenciasUsuario(this)

        menuBinding.txtNomeUsuario.text = preferencias.nome.ifEmpty { getString(R.string.usuario_padrao) }
        menuBinding.txtEmailUsuario.text = preferencias.email
        menuBinding.imgFotoUsuario.clipToOutline = true
        FirebaseAuth.getInstance().currentUser?.uid?.let { uid ->
            carregarFotoPerfil(menuBinding.imgFotoUsuario, preferencias.fotoCaminho(uid))
        }

        val dialogo = AlertDialog.Builder(this)
            .setView(menuBinding.root)
            .create()

        menuBinding.itemConfiguracoes.setOnClickListener {
            dialogo.dismiss()
            startActivity(Intent(this, ConfiguracoesActivity::class.java))
        }

        menuBinding.itemFavoritos.setOnClickListener {
            dialogo.dismiss()
            startActivity(Intent(this, FavoritosActivity::class.java))
        }

        menuBinding.itemSair.setOnClickListener {
            dialogo.dismiss()
            sair()
        }

        dialogo.show()

        // Ajusta a janela do diálogo para ficar como no Figma: fundo transparente
        // (aparece só o bg_menu_perfil), no canto superior direito, logo abaixo do header,
        // com 232dp de largura. Os valores em dp são convertidos para pixels pela densidade da tela
        dialogo.window?.let { janela ->
            janela.setBackgroundDrawableResource(android.R.color.transparent)
            janela.setGravity(Gravity.TOP or Gravity.END)

            val densidade = resources.displayMetrics.density
            val atributos = janela.attributes
            atributos.x = (16 * densidade).toInt()
            atributos.y = (64 * densidade).toInt()
            atributos.width = (232 * densidade).toInt()
            janela.attributes = atributos
        }
    }

    // Volta para o Login limpando a pilha de telas (as flags fazem com que o botão
    // de voltar no Login não retorne para a Principal)
    // Encerra a sessão do Firebase antes de voltar para o Login.
    private fun sair() {
        FirebaseAuth.getInstance().signOut()
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    // Ao apertar voltar, pergunta com um AlertDialog se o usuário quer mesmo sair
    private fun configurarBotaoVoltar() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                AlertDialog.Builder(this@PrincipalActivity)
                    .setTitle(R.string.sair_titulo)
                    .setMessage(R.string.sair_mensagem)
                    .setPositiveButton(R.string.sim) { _, _ -> finish() }
                    .setNegativeButton(R.string.nao, null)
                    .show()
            }
        })
    }
}
