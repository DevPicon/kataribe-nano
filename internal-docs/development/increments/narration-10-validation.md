# Narration 10 — memoria y fidelidad entregadas

Estado: entregado dentro del alcance MVP validado, 2026-11-27. [Historias y aceptación](narration-10-fidelity.md), [arquitectura](../../architecture/grounded-narrative-plans.md), [evidencia y auditoría](../../testing/narration-fidelity-2026-11-27/BOUNDARY-AUDIT.md).

## Comportamiento entregado

La memoria semántica local conserva hechos canónicos en SQLite y emplea EmbeddingGemma2/sqlite-vec para recuperarlos por campaña. Gemma 4 E2B recibe recuerdos acotados y propone un plan de referencias con tono; la app realiza el texto final desde consecuencias del motor y hechos conocidos. Se mantienen advertencias condicionales, concesiones y consumos de objetos y destinos reales. Una pregunta de recuerdo no ejecuta su contenido. El modelo no puede suministrar consecuencias arbitrarias, nuevos objetos, escenas o una muerte inexistente.

El esquema nativo Android/Swift enumera combinaciones válidas de referencias, con consecuencias obligatorias primero. La validación común sigue activa para todos los adaptadores; una reparación es explícita y usa la resolución congelada, sin repetir dados o mutaciones. Los tres formatos de prompt pasan por el mismo límite. Se cubren las 19 ramas narrativas existentes y EN/ES/PT-BR.

Se corrigió además la verdad de las fuentes: superar un chequeo de ataque ya no produce “Defeated”. La migración versionada corrige exclusivamente el patrón histórico del extractor, conserva ID/campaña y respaldo exacto, invalida vectores antiguos y los regenera. Las peticiones personalizadas sin evento confirmado no entran en recap factual. Historia y recap antiguos se conservan; no se reescriben como si hubieran sido ciertos o nuevos.

## Evidencia

- 512 tests de host y 359 tests iOS Simulator pasan; se informan por separado. Calidad Kotlin/Swift, compilación Android, iOS arm64/simulador y enlace completo de la app Swift pasan.
- 20 tests Android de UI/plegables pasan en el AVD dedicado tras corregir condiciones de teclado/foco del entorno. Se conservan los intentos fallidos previos.
- La calibración nativa pasó de 4/6 planes válidos con esquema de vocabulario a 6/6 con combinaciones válidas. Son casos usados para ajuste.
- Primera evaluación nueva v2: 14/14 planes estructuralmente válidos, pero dos fixtures de puerta no activaron la ruta prevista; solo 12 casos sirven para sus afirmaciones semánticas. Incluyen seis chequeos reales de ataque/magia/sigilo, recuerdos útiles, preguntas desconocidas y aislamiento de campaña. Tras corregir solamente los fixtures, los mismos 14 casos pasan como regresión, con ambas rutas de puerta verificadas antes de inferencia. No se cuentan como una evaluación nueva.
- S25 real: la corrección sustituyó vectores reales preexistentes únicamente para los hechos migrados, preservó lore ajeno al patrón, JSON original, respaldos y separación de campañas; pasó reapertura, borrado y prevención de resurrección.
- AVD sin red: modo avión, Wi-Fi apagado, ninguna ruta y TCP inalcanzable; memoria semántica y narración con ambos modelos locales pasan en 24.156 s. Preparación caliente del narrador 1898 ms; ver tiempos y PSS en el reporte.
- UI iOS Simulator: recuerdo correcto, respuesta explícita ante información desconocida, escena/inventario preservados y persistencia tras reinicio. Los cuatro hechos canónicos y el checksum del JSON original permanecen iguales.

[Resumen de gates](../../testing/narration-fidelity-2026-11-27/verification-gates.txt). Los JSON conservan planes brutos y texto entregado donde se capturaron; las capturas iOS conservan la UI observada. SHA256SUMS identifica los artefactos.

## Módulos y límites

La memoria ya se separa en api, impl, runtime, sqlite-native y mocks; las pruebas permanecen en sus componentes. Se mantiene narración en commonMain mientras se consolida su contrato. Extraer api/impl de narración requiere definir sus dependencias de juego; no hace falta mover todo el dominio ni crear módulos vacíos para entregar este objetivo. [Decisión de módulos](../../architecture/memory-modules.md).

Se intercambia prosa completamente libre por consecuencias verificables y variación de tono/recuerdos. Todavía pueden aparecer recuerdos opcionales tangenciales y contenido futuro sin traducción propia puede conservar el texto canónico original. Esto valida el alcance actual, no la veracidad universal del modelo, la calidad general de cualquier campaña o todos los idiomas/entradas. El fixture multilingüe valida narración con un objetivo tipado conocido, no reconocimiento libre de objetivos en varios idiomas.

No hay evidencia en iPhone físico, prueba de atomicidad ante muerte abrupta del proceso, certificación de presión térmica/memoria o ejecución Linux remota. Task 051 sigue abierto. La generación cloud de capítulos y el estudio de manuales de rol quedan fuera de este incremento. No se añadieron servicios cloud ni cambió el perfil/umbral de embeddings para ajustar estos resultados.
