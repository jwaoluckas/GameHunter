package soares.lucas.joao.com.example.gamehunter

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.google.firebase.auth.FirebaseAuth

/** Entrada sem interface: o login só é aberto quando não existe sessão salva. */
class AberturaActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val temSessao = FirebaseAuth.getInstance().currentUser != null
        val destino = if (temSessao) PrincipalActivity::class.java else MainActivity::class.java
        startActivity(Intent(this, destino).apply {
            addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            if (temSessao) putExtra(PrincipalActivity.EXTRA_ATUALIZAR_PERFIL, true)
        })
        // Theme.NoDisplay exige finalizar sem esperar operações assíncronas.
        finish()
    }
}
