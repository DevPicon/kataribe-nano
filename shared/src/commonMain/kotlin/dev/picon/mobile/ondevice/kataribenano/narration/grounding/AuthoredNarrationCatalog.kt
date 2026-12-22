package dev.picon.mobile.ondevice.kataribenano.narration.grounding

import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage
import dev.picon.mobile.ondevice.kataribenano.story.model.AuthoredOutcome

internal data class NarrativeWords(
    val en: String,
    val es: String,
    val pt: String,
) {
    fun inLanguage(language: AppLanguage): String =
        when (language) {
            AppLanguage.ENGLISH -> en
            AppLanguage.SPANISH -> es
            AppLanguage.PORTUGUESE_BRAZIL -> pt
        }
}

/** Authored realizations of existing engine outcomes, not model-written consequences. */
internal object AuthoredNarrationCatalog {
    private val passages =
        mapOf(
            AuthoredOutcome.GATE_MISSING_KEY to
                NarrativeWords(
                    "The obsidian gate remains sealed. You do not hold the brass key needed to open it.",
                    "La puerta de obsidiana sigue sellada. No tienes la llave de latón necesaria para abrirla.",
                    "O portão de obsidiana continua selado. Você não possui a chave de latão necessária para abri-lo.",
                ),
            AuthoredOutcome.GATE_WRONG_USE to
                NarrativeWords(
                    "The gate stays sealed. The brass key must be used on the obsidian gate.",
                    "La puerta sigue sellada. Debes usar la llave de latón en la puerta de obsidiana.",
                    "O portão continua selado. É preciso usar a chave de latão no portão de obsidiana.",
                ),
            AuthoredOutcome.GATE_OPEN to
                NarrativeWords(
                    "The brass key opens the obsidian gate. You enter the Inner Archive and keep the key. A " +
                        "ledger rests on the reading desk.",
                    "La llave de latón abre la puerta de obsidiana. Entras en Inner Archive y conservas la " +
                        "llave. Hay un registro sobre el escritorio.",
                    "A chave de latão abre o portão de obsidiana. Você entra no Inner Archive e conserva a " +
                        "chave. Há um livro de registros na mesa.",
                ),
            AuthoredOutcome.ARCHIVE_READ to
                NarrativeWords(
                    "The missing caravan was last recorded at North Weighstation. You may keep the caravan " +
                        "page as evidence or give it to the custodian for a stamped writ; either choice is final.",
                    "La caravana desaparecida fue registrada por última vez en North Weighstation. Puedes " +
                        "conservar la página como prueba o entregarla al custodio a cambio de un salvoconducto " +
                        "sellado; la elección es definitiva.",
                    "A caravana desaparecida foi registrada pela última vez em North Weighstation. Você pode " +
                        "guardar a página como prova ou entregá-la ao guardião em troca de uma autorização " +
                        "selada; a escolha é definitiva.",
                ),
            AuthoredOutcome.ARCHIVE_READ_DECIDED to
                NarrativeWords(
                    "The caravan was last recorded at North Weighstation. Your decision is recorded; you can " +
                        "travel there to follow the lead.",
                    "La caravana fue registrada por última vez en North Weighstation. Tu decisión está " +
                        "registrada; puedes viajar allí para seguir la pista.",
                    "A caravana foi registrada pela última vez em North Weighstation. Sua decisão está " +
                        "registrada; você pode viajar até lá para seguir a pista.",
                ),
            AuthoredOutcome.CHOICE_LOCKED to
                NarrativeWords(
                    "Your decision is already recorded and cannot be changed.",
                    "Tu decisión ya está registrada y no puede cambiarse.",
                    "Sua decisão já está registrada e não pode ser alterada.",
                ),
            AuthoredOutcome.READ_PAGE_FIRST to
                NarrativeWords(
                    "Read the caravan page at the Archive ledger before making this choice.",
                    "Lee la página de la caravana en el registro del archivo antes de elegir.",
                    "Leia a página da caravana no registro do arquivo antes de escolher.",
                ),
            AuthoredOutcome.KEEP_PAGE to
                NarrativeWords(
                    "You keep the original caravan page as filed evidence. You can now follow its lead to " +
                        "North Weighstation.",
                    "Conservas la página original como prueba archivada. Ahora puedes seguir su pista hasta " +
                        "North Weighstation.",
                    "Você conserva a página original como prova arquivada. Agora pode " +
                        "seguir a pista até North Weighstation.",
                ),
            AuthoredOutcome.TRADE_PAGE to
                NarrativeWords(
                    "You hand the caravan page to the custodian and receive a stamped writ in exchange. You " +
                        "can now follow the lead to North Weighstation.",
                    "Entregas la página de la caravana al custodio y recibes un salvoconducto sellado a " +
                        "cambio. Ahora puedes seguir la pista hasta North Weighstation.",
                    "Você entrega a página da caravana ao guardião e recebe uma autorização selada em troca. " +
                        "Agora pode seguir a pista até North Weighstation.",
                ),
            AuthoredOutcome.CHOICE_HELP to
                NarrativeWords(
                    "Keep the caravan page as evidence or hand it to the custodian for a stamped writ. The " +
                        "choice cannot be undone.",
                    "Conserva la página como prueba o entrégala al custodio por un salvoconducto sellado. La " +
                        "elección no puede deshacerse.",
                    "Guarde a página como prova ou entregue-a ao guardião por uma autorização selada. A " +
                        "escolha não pode ser desfeita.",
                ),
            AuthoredOutcome.WEIGH_CHOICE_FIRST to
                NarrativeWords(
                    "Choose what to do with the caravan page at the Archive ledger before travelling.",
                    "Decide qué hacer con la página de la caravana en el registro del archivo antes de viajar.",
                    "Decida o que fazer com a página da caravana no registro do arquivo antes de viajar.",
                ),
            AuthoredOutcome.TRAVEL_EVIDENCE to
                NarrativeWords(
                    "You reach North Weighstation. You can show the original caravan evidence to the weighmaster.",
                    "Llegas a North Weighstation. Puedes mostrar la prueba original " +
                        "de la caravana al encargado de pesaje.",
                    "Você chega a North Weighstation. Pode mostrar a prova original " +
                        "da caravana ao responsável pela pesagem.",
                ),
            AuthoredOutcome.TRAVEL_WRIT to
                NarrativeWords(
                    "You reach North Weighstation. You can present the custodian's writ at the records hatch.",
                    "Llegas a North Weighstation. Puedes presentar el salvoconducto del custodio en la " +
                        "ventanilla de registros.",
                    "Você chega a North Weighstation. Pode apresentar a autorização " +
                        "do guardião na janela de registros.",
                ),
            AuthoredOutcome.HINT_EVIDENCE to
                NarrativeWords(
                    "You can show the original caravan evidence to the weighmaster.",
                    "Puedes mostrar la prueba original de la caravana al encargado de pesaje.",
                    "Você pode mostrar a prova original da caravana ao responsável pela pesagem.",
                ),
            AuthoredOutcome.HINT_WRIT to
                NarrativeWords(
                    "You can present the custodian's writ at the records hatch.",
                    "Puedes presentar el salvoconducto del custodio en la ventanilla de registros.",
                    "Você pode apresentar a autorização do guardião na janela de registros.",
                ),
            AuthoredOutcome.HINT_MISSING to
                NarrativeWords(
                    "The weighstation requires original caravan evidence or a stamped writ.",
                    "El puesto requiere la prueba original de la caravana o un salvoconducto sellado.",
                    "O posto exige a prova original da caravana ou uma autorização selada.",
                ),
            AuthoredOutcome.CHECKPOINT_DENIED to
                NarrativeWords(
                    "That attempt does not clear the checkpoint. Inspect the weighstation for your options.",
                    "Ese intento no permite pasar el control. Examina el puesto para conocer tus opciones.",
                    "Essa tentativa não permite passar pelo controle. Examine o posto para conhecer suas opções.",
                ),
            AuthoredOutcome.CLEAR_EVIDENCE to
                NarrativeWords(
                    "The weighmaster recognizes the original evidence and guides you along the yard path to " +
                        "River Fork. The caravan trail continues beyond the checkpoint.",
                    "El encargado reconoce la prueba original y te guía por el patio hasta River Fork. El " +
                        "rastro de la caravana continúa más allá del control.",
                    "O responsável reconhece a prova original e guia você pelo pátio até River Fork. A " +
                        "trilha da caravana continua além do controle.",
                ),
            AuthoredOutcome.CLEAR_WRIT to
                NarrativeWords(
                    "The clerk verifies the writ. You follow the official towpath to River Fork; the caravan " +
                        "trail continues beyond the checkpoint.",
                    "El escribano verifica el salvoconducto. Sigues el camino oficial hasta River Fork; el " +
                        "rastro de la caravana continúa más allá del control.",
                    "O escrivão verifica a autorização. Você segue o caminho oficial até River Fork; a " +
                        "trilha da caravana continua além do controle.",
                ),
        )

    fun text(
        outcome: AuthoredOutcome,
        language: AppLanguage,
    ): String = passages.getValue(outcome).inLanguage(language)
}
