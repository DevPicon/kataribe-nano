package dev.picon.mobile.ondevice.kataribenano.settings

/** The user-facing choices exposed by Settings. */
enum class AppLanguageSelection(
    val persistedValue: String,
    val label: String,
) {
    SYSTEM("system", "System default"),
    ENGLISH("en", "English"),
    SPANISH("es", "Español"),
    PORTUGUESE_BRAZIL("pt-BR", "Português (Brasil)"),
    ;

    companion object {
        fun fromPersistedValue(value: String?): AppLanguageSelection =
            entries.firstOrNull { it.persistedValue.equals(value, ignoreCase = true) } ?: SYSTEM
    }
}

/** Languages for which the app owns a complete catalog and narration instruction. */
enum class AppLanguage(
    val languageTag: String,
) {
    ENGLISH("en"),
    SPANISH("es"),
    PORTUGUESE_BRAZIL("pt-BR"),
    ;

    companion object {
        fun fromLanguageTag(tag: String?): AppLanguage {
            val normalized = tag.orEmpty().lowercase()
            return when {
                normalized.startsWith("pt") -> PORTUGUESE_BRAZIL
                normalized.startsWith("es") -> SPANISH
                else -> ENGLISH
            }
        }
    }

    val narrationInstruction: String
        get() =
            when (this) {
                ENGLISH -> "Write the narration in English."
                SPANISH -> "Escribe la narración en español."
                PORTUGUESE_BRAZIL -> "Escreva a narração em português do Brasil."
            }
}

data class AppLanguageState(
    val selection: AppLanguageSelection,
    val effectiveLanguage: AppLanguage,
)

/** Languages the whole game can be played in: commands, targets and items, not only labels and narration. */
val RELEASED_LANGUAGES: Set<AppLanguage> = setOf(AppLanguage.ENGLISH)

/** Falls back to English when the saved or system language is not released, without discarding the preference. */
fun AppLanguageSelection.resolve(
    systemLanguageTag: String,
    released: Set<AppLanguage> = RELEASED_LANGUAGES,
): AppLanguage {
    val requested =
        when (this) {
            AppLanguageSelection.SYSTEM -> AppLanguage.fromLanguageTag(systemLanguageTag)
            AppLanguageSelection.ENGLISH -> AppLanguage.ENGLISH
            AppLanguageSelection.SPANISH -> AppLanguage.SPANISH
            AppLanguageSelection.PORTUGUESE_BRAZIL -> AppLanguage.PORTUGUESE_BRAZIL
        }
    return if (requested in released) requested else AppLanguage.ENGLISH
}

/** Minimal product vocabulary shared by Compose screens and previews. */
data class AppStrings(
    val appDescription: String,
    val mainMenu: String,
    val settings: String,
    val startGame: String,
    val ready: String,
    val close: String,
    val cancel: String,
    val create: String,
    val back: String,
    val storyGameplay: String,
    val modelLifecycle: String,
    val modelLifecycleDescription: String,
    val scanDevice: String,
    val downloadModel: String,
    val loadModel: String,
    val deleteModel: String,
    val characterDossier: String,
    val characterCreation: String,
    val characterName: String,
    val characterNamePlaceholder: String,
    val rollStats: String,
    val declareAction: String,
    val actionInput: String,
    val actionPlaceholder: String,
    val narratorGenerating: String,
    val lore: String,
    val copyLog: String,
    val dossier: String,
    val prompt: String,
    val language: String,
    val systemDefault: String,
    val languageDescription: String,
    val noOperator: String,
) {
    companion object {
        @Suppress("LongMethod")
        fun forLanguage(language: AppLanguage): AppStrings =
            when (language) {
                AppLanguage.ENGLISH -> {
                    AppStrings(
                        appDescription = "Arcane command shell for the offline RPG MVP.",
                        mainMenu = "MAIN MENU",
                        settings = "SETTINGS",
                        startGame = "START GAME",
                        ready = "READY",
                        close = "CLOSE",
                        cancel = "CANCEL",
                        create = "CREATE",
                        back = "< BACK",
                        storyGameplay = "STORY GAMEPLAY",
                        modelLifecycle = "[MODEL LIFECYCLE]",
                        modelLifecycleDescription = "Scan device, download, load, or remove the local model file.",
                        scanDevice = "SCAN DEVICE",
                        downloadModel = "DOWNLOAD MODEL",
                        loadModel = "LOAD MODEL",
                        deleteModel = "DELETE MODEL",
                        characterDossier = "[CHARACTER DOSSIER]",
                        characterCreation = "[CHARACTER CREATION]",
                        characterName = "Character Name",
                        characterNamePlaceholder = "Name the next operator of the archive.",
                        rollStats = "ROLL STATS",
                        declareAction = "[DECLARE ACTION]",
                        actionInput = "Action Input",
                        actionPlaceholder = "Describe what your character attempts next.",
                        narratorGenerating = "NARRATOR GENERATING...",
                        lore = "LORE",
                        copyLog = "COPY LOG",
                        dossier = "DOSSIER",
                        prompt = "PROMPT",
                        language = "Language",
                        systemDefault = "System default",
                        languageDescription = "The game is currently available in English only.",
                        noOperator = "No operator is on record. Tap to create.",
                    )
                }

                AppLanguage.SPANISH -> {
                    AppStrings(
                        appDescription = "Consola arcana para el MVP de RPG sin conexión.",
                        mainMenu = "MENÚ PRINCIPAL",
                        settings = "AJUSTES",
                        startGame = "INICIAR JUEGO",
                        ready = "LISTO",
                        close = "CERRAR",
                        cancel = "CANCELAR",
                        create = "CREAR",
                        back = "< ATRÁS",
                        storyGameplay = "JUEGO DE HISTORIA",
                        modelLifecycle = "[CICLO DEL MODELO]",
                        modelLifecycleDescription = "Escanea, descarga, carga o elimina el modelo local.",
                        scanDevice = "ESCANEAR DISPOSITIVO",
                        downloadModel = "DESCARGAR MODELO",
                        loadModel = "CARGAR MODELO",
                        deleteModel = "ELIMINAR MODELO",
                        characterDossier = "[DOSSIER DEL PERSONAJE]",
                        characterCreation = "[CREACIÓN DEL PERSONAJE]",
                        characterName = "Nombre del personaje",
                        characterNamePlaceholder = "Nombra al próximo operador del archivo.",
                        rollStats = "LANZAR ATRIBUTOS",
                        declareAction = "[DECLARAR ACCIÓN]",
                        actionInput = "Entrada de acción",
                        actionPlaceholder = "Describe el próximo intento de tu personaje.",
                        narratorGenerating = "NARRADOR GENERANDO...",
                        lore = "TRASFONDO",
                        copyLog = "COPIAR REGISTRO",
                        dossier = "DOSSIER",
                        prompt = "PROMPT",
                        language = "Idioma",
                        systemDefault = "Idioma del sistema",
                        languageDescription = "Elige el idioma de esta app y de su narrador.",
                        noOperator = "No hay operador registrado. Toca para crear uno.",
                    )
                }

                AppLanguage.PORTUGUESE_BRAZIL -> {
                    AppStrings(
                        appDescription = "Console arcana para o MVP de RPG offline.",
                        mainMenu = "MENU PRINCIPAL",
                        settings = "CONFIGURAÇÕES",
                        startGame = "INICIAR JOGO",
                        ready = "PRONTO",
                        close = "FECHAR",
                        cancel = "CANCELAR",
                        create = "CRIAR",
                        back = "< VOLTAR",
                        storyGameplay = "JOGO DA HISTÓRIA",
                        modelLifecycle = "[CICLO DO MODELO]",
                        modelLifecycleDescription = "Analise, baixe, carregue ou remova o modelo local.",
                        scanDevice = "VERIFICAR DISPOSITIVO",
                        downloadModel = "BAIXAR MODELO",
                        loadModel = "CARREGAR MODELO",
                        deleteModel = "EXCLUIR MODELO",
                        characterDossier = "[DOSSIÊ DO PERSONAGEM]",
                        characterCreation = "[CRIAÇÃO DO PERSONAGEM]",
                        characterName = "Nome do personagem",
                        characterNamePlaceholder = "Dê um nome ao próximo operador do arquivo.",
                        rollStats = "ROLAR ATRIBUTOS",
                        declareAction = "[DECLARAR AÇÃO]",
                        actionInput = "Entrada da ação",
                        actionPlaceholder = "Descreva a próxima tentativa do seu personagem.",
                        narratorGenerating = "NARRADOR GERANDO...",
                        lore = "CONHECIMENTO",
                        copyLog = "COPIAR REGISTRO",
                        dossier = "DOSSIÊ",
                        prompt = "PROMPT",
                        language = "Idioma",
                        systemDefault = "Idioma do sistema",
                        languageDescription = "Escolha o idioma desta app e do narrador.",
                        noOperator = "Nenhum operador registrado. Toque para criar.",
                    )
                }
            }
    }
}
