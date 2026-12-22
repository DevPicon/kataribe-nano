package dev.picon.mobile.ondevice.kataribenano.narration.grounding

import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage

/** Exact source matches prevent stale translations from changing edited canonical facts. */
internal object WorldNarrationWords {
    private val translations =
        mapOf(
            "The Whispering custodian explained that a brass key opens the sealed obsidian gate." to
                NarrativeWords(
                    "The Whispering custodian explained that a brass key opens the sealed obsidian gate.",
                    "El custodio susurrante explicó que una llave de latón abre la puerta de obsidiana sellada.",
                    "O guardião sussurrante explicou que uma chave de latão abre o portão de obsidiana selado.",
                ),
            "The Whispering custodian warned that the sigil floor's runes flare when touched." to
                NarrativeWords(
                    "The Whispering custodian warned that the sigil floor's runes flare when touched.",
                    "El custodio susurrante advirtió que las runas del suelo se iluminan al tocarlas.",
                    "O guardião sussurrante avisou que as runas do chão se iluminam quando são tocadas.",
                ),
            "Brass key" to
                NarrativeWords(
                    "Brass key",
                    "Llave de latón",
                    "Chave de latão",
                ),
            "Caravan page" to
                NarrativeWords(
                    "Caravan page",
                    "Página de la caravana",
                    "Página da caravana",
                ),
            "Filed caravan evidence" to
                NarrativeWords(
                    "Filed caravan evidence",
                    "Prueba archivada de la caravana",
                    "Prova arquivada da caravana",
                ),
            "Custodian's writ" to
                NarrativeWords(
                    "Custodian's writ",
                    "Salvoconducto del custodio",
                    "Autorização do guardião",
                ),
            "Ford directions" to
                NarrativeWords(
                    "Ford directions",
                    "Indicaciones del vado",
                    "Indicações do vau",
                ),
            "Ferry counterseal" to
                NarrativeWords(
                    "Ferry counterseal",
                    "Contrasello del ferry",
                    "Contrasselo da balsa",
                ),
            "The key handed over by the Whispering custodian." to
                NarrativeWords(
                    "The key handed over by the Whispering custodian.",
                    "La llave entregada por el custodio susurrante.",
                    "A chave entregue pelo guardião sussurrante.",
                ),
            "The missing caravan was last recorded at the North Weighstation." to
                NarrativeWords(
                    "The missing caravan was last recorded at the North Weighstation.",
                    "La caravana desaparecida fue registrada por última vez en North Weighstation.",
                    "A caravana desaparecida foi registrada pela última vez em North Weighstation.",
                ),
            "A stamped credential authorizing a records request in the custodian's name." to
                NarrativeWords(
                    "A stamped credential authorizing a records request in the custodian's name.",
                    "Una credencial sellada que autoriza solicitar registros en nombre del custodio.",
                    "Uma credencial selada que autoriza solicitar registros em nome do guardião.",
                ),
            "At River Fork, look for a broken-wheel mark on the river stones to find the hidden ford." to
                NarrativeWords(
                    "At River Fork, look for a broken-wheel mark on the river stones to find the hidden ford.",
                    "En River Fork, busca una marca de rueda rota en las piedras del " +
                        "río para encontrar el vado oculto.",
                    "Em River Fork, procure uma marca de roda quebrada nas pedras do rio para encontrar o vau oculto.",
                ),
            "At River Fork, show the counterseal to the west-bank ferryman to claim a crossing." to
                NarrativeWords(
                    "At River Fork, show the counterseal to the west-bank ferryman to claim a crossing.",
                    "En River Fork, muestra el contrasello al barquero de la orilla oeste para solicitar el cruce.",
                    "Em River Fork, mostre o contrasselo ao barqueiro da margem oeste para solicitar a travessia.",
                ),
            (
                "A damp archive chamber opens around a sealed obsidian gate, a " +
                    "whispering custodian, and sigils that flare when touched."
            ) to
                NarrativeWords(
                    "A damp archive chamber opens around a sealed obsidian gate, a whispering custodian, and " +
                        "sigils that flare when touched.",
                    "La húmeda antesala del archivo rodea una puerta de obsidiana sellada, un custodio " +
                        "susurrante y símbolos que se iluminan al tocarlos.",
                    "A antecâmara úmida do arquivo abriga um portão de obsidiana selado, um guardião " +
                        "sussurrante e símbolos que se iluminam quando tocados.",
                ),
            (
                "Beyond the obsidian gate, an open ledger rests on a stone reading " +
                    "desk among quiet shelves."
            ) to
                NarrativeWords(
                    "Beyond the obsidian gate, an open ledger rests on a stone reading desk among quiet shelves.",
                    "Más allá de la puerta de obsidiana, un registro abierto reposa sobre un escritorio de " +
                        "piedra entre estantes silenciosos.",
                    "Além do portão de obsidiana, um registro aberto repousa sobre uma mesa de pedra entre " +
                        "estantes silenciosas.",
                ),
            "A weighmaster watches the yard while a records clerk tends the shuttered hatch." to
                NarrativeWords(
                    "A weighmaster watches the yard while a records clerk tends the shuttered hatch.",
                    "El encargado de pesaje observa el patio mientras un escribano atiende la ventanilla cerrada.",
                    "O responsável pela pesagem observa o pátio enquanto um escrivão cuida da janela fechada.",
                ),
            (
                "The road ends at a fork in the river. The caravan's trail continues " +
                    "beyond the checkpoint."
            ) to
                NarrativeWords(
                    "The road ends at a fork in the river. The caravan's trail continues beyond the checkpoint.",
                    "El camino termina en una bifurcación del río. El rastro de la " +
                        "caravana continúa más allá del control.",
                    "O caminho termina em uma bifurcação do rio. A trilha da caravana continua além do controle.",
                ),
        )

    fun text(
        source: String,
        language: AppLanguage,
    ): String = translations[source]?.inLanguage(language) ?: source
}
