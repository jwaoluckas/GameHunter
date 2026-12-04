package soares.lucas.joao.com.example.gamehunter.modelo

import soares.lucas.joao.com.example.gamehunter.R

enum class TemaHome(val titulo: Int, val subtitulo: Int, val titulos: List<String>) {
    HEROIS(R.string.tema_herois, R.string.tema_herois_subtitulo, listOf(
        "Batman: Arkham Knight", "Marvel's Spider-Man Remastered", "Marvel's Guardians of the Galaxy",
        "Marvel's Spider-Man: Miles Morales", "Batman: Arkham Asylum Game of the Year Edition",
        "Batman: Arkham City - Game of the Year Edition", "LEGO Marvel Super Heroes", "Injustice 2"
    )),
    EXPLORACAO(R.string.tema_exploracao, R.string.tema_exploracao_subtitulo, listOf(
        "Red Dead Redemption 2", "No Man's Sky", "The Elder Scrolls V: Skyrim Special Edition",
        "The Witcher 3: Wild Hunt", "Cyberpunk 2077", "Horizon Zero Dawn Complete Edition",
        "Death Stranding Director's Cut", "Subnautica"
    )),
    SOBREVIVENCIA(R.string.tema_sobrevivencia, R.string.tema_sobrevivencia_subtitulo, listOf(
        "Resident Evil 4 (2023)", "Dead Space (2023)", "Dying Light Enhanced Edition",
        "Resident Evil 2 (2019)", "Resident Evil 7 Biohazard", "Alien: Isolation", "The Forest", "SOMA"
    )),
    MAIS_UMA_PARTIDA(R.string.tema_partida, R.string.tema_partida_subtitulo, listOf(
        "Hades", "Balatro", "Vampire Survivors",
        "Dead Cells", "Slay the Spire", "Hollow Knight", "Enter the Gungeon", "Risk of Rain 2"
    )),
    LEGO(R.string.tema_lego, R.string.tema_lego_subtitulo, listOf(
        "LEGO Star Wars: The Skywalker Saga", "LEGO Marvel Super Heroes", "LEGO Marvel Super Heroes 2",
        "LEGO Batman 3: Beyond Gotham", "LEGO DC Super-Villains", "LEGO Jurassic World",
        "LEGO City Undercover", "LEGO The Incredibles"
    ))
}
