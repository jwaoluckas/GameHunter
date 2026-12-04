package soares.lucas.joao.com.example.gamehunter.notificacoes

internal object IntervaloConsultasPromocao {
    private const val INTERVALO_MINIMO_MS = 15 * 60 * 1_000L

    fun podeConsultar(ultimaConsulta: Long, agora: Long): Boolean =
        ultimaConsulta < 0 || agora < ultimaConsulta || agora - ultimaConsulta >= INTERVALO_MINIMO_MS
}
