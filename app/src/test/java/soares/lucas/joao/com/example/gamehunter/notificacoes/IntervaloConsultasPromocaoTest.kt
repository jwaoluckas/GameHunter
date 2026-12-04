package soares.lucas.joao.com.example.gamehunter.notificacoes

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IntervaloConsultasPromocaoTest {
    @Test fun primeiraAberturaPodeConsultar() {
        assertTrue(IntervaloConsultasPromocao.podeConsultar(-1, 1_000_000))
    }

    @Test fun reaberturasProximasAguardamQuinzeMinutos() {
        val ultima = 1_000_000L
        assertFalse(IntervaloConsultasPromocao.podeConsultar(ultima, ultima))
        assertFalse(IntervaloConsultasPromocao.podeConsultar(ultima, ultima + 899_999))
        assertTrue(IntervaloConsultasPromocao.podeConsultar(ultima, ultima + 900_000))
        assertTrue(IntervaloConsultasPromocao.podeConsultar(ultima, ultima + 6 * 60 * 60 * 1_000))
    }

    @Test fun ajusteDoRelogioNaoBloqueiaConsultas() {
        assertTrue(IntervaloConsultasPromocao.podeConsultar(2_000_000, 1_000_000))
    }
}
