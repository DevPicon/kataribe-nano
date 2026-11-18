# UI-03 — Espera de narración y próximo borrador

Fecha: 2026-11-17. Rama: `codex/narration-wait-increment-3`.
[Historias y alcance](ui-03-narration-wait.md) · [Arquitectura](../../architecture/adaptive-gameplay.md).
Commits: `1911693` (historias antes de código), `44bc586` (implementación), `6ed955e` (cancelación y texto grande).

## Resultado

Mientras el modelo narra, el jugador puede escribir y cambiar el tipo de su próxima acción. El turno enviado conserva su texto, personaje, resultado de dados, historial y recapitulación originales. Se muestran la acción enviada, la espera local y el tiempo transcurrido de cada intento, con textos EN/ES/PT-BR. Al terminar, el borrador permanece; el jugador decide cuándo enviarlo.

Un error de narración ofrece **Reintentar narración**, reutilizando la resolución original. Un error de guardado ofrece **Reintentar guardado**, escribiendo el mismo snapshot completado. Este segundo camino no genera texto, no tira dados y no añade otro turno al historial.

El menú explica que existe un turno pendiente en esta sesión. Se bloquea sustituir el personaje mientras esté pendiente, y modificar el modelo mientras narra/guarda o necesita guardar. Después de un error de narración se permite reparar el modelo. Lectura, detalles, navegación y borrador siguen disponibles.

## Verificación

| Comprobación | Resultado |
| --- | --- |
| Android debug y APK de pruebas | Pasó |
| Kotlin compartido para iOS Simulator arm64 | Pasó; no se ejecutó la UI iOS |
| Pruebas de lógica | 456, sin fallos; 12 nuevas respecto de UI-02 |
| Android instrumentado | 19: 15 Compose y 4 de mapeo nativo, sin fallos |
| Calidad Kotlin | ktlint y Detekt, incluidos hooks de commit |
| Concurrencia y errores | Doble envío/reintento, borrador editado/vaciado, errores repetidos, guardado fallido antes/después de escribir, guardado suspendido y cancelación |
| Accesibilidad y disposición | Controles de espera/reintento alcanzables al 200%, foco/IME real y regresiones libro/mesa |
| Narración real sin red | Dos envíos manuales; dos narraciones; exactamente seis nuevas entradas de historial |
| Geometría de juego observada | 9 capturas, 302 nodos visibles comprobados, cero intersecciones con la banda excluida de bisagra |

Los tests usan un narrador suspendido controlable, dados contados, reloj monotónico inyectado y almacenamiento que falla antes o después de escribir. Verifican que se conserva el mismo objeto de resolución en cada intento; extracción de memoria después del snapshot duradero y una sola vez tras su éxito; cancelación de narración/guardado propagada; y que la cancelación de memoria derivada no deja bloqueado un turno ya guardado.

## Prueba real offline

Pixel Fold AVD temporal preparado en UI-02, Android con modo avión activo, Wi-Fi apagado y Gemma 4 E2B local en LiteRT-LM. Instalación con `adb install -r`, conservando modelo y partida; instrumentación directa, sin la desinstalación que hace UTP. Sin cambios de runtime, modelo, prompt ni reglas.

1. **Inspect**: «Inspect the sigil floor for traces». Resultado **4 contra DC 11**, fallo. Durante la espera se escribió «Wait beside the custodian» con teclado real y foco conservado. La narración terminó en **14.622 ms**; el borrador sobrevivió.
2. Se eligió manualmente **Talk** y se envió ese borrador. Resultado **16 contra DC 10**, éxito. Durante la espera se escribió «Keep this next draft», se pasó de mesa a libro y se cambió el tipo del próximo borrador a **Inspect**. La acción enviada siguió siendo **Talk**. La narración terminó en **19.871 ms**, estando en el menú.
3. Al volver a la partida, luego a la cubierta y a texto al 200%, permanecieron el borrador y su tipo Inspect. No se enviaron automáticamente. Mismo PID durante el recorrido, una carga del modelo y dos llamadas de narración.
4. El snapshot pasó de **16 a 22 entradas**: dos grupos de acción, dados y narración. Su prefijo de 16 entradas permaneció idéntico; el próximo borrador no aparece en él.

Estos tiempos describen esta sesión de emulador; **no demuestran una mejora de velocidad** ni predicen el rendimiento físico. El segundo turno terminó antes de la reentrada nativa; la conservación del temporizador durante reentrada en espera está cubierta por pruebas Compose y de ViewModel.

Capturas: [edición con teclado durante espera](ui-03-evidence/10-wait-editing.png), [libro durante narración](ui-03-evidence/16-book-during-narration.png), [tipo nuevo y acción enviada intacta](ui-03-evidence/17-next-type-during-narration.png), [menú con turno pendiente](ui-03-evidence/18-menu-during-narration.png), [regreso y borrador](ui-03-evidence/21-reentered-complete.png), [cubierta](ui-03-evidence/22-cover-draft.png), [200%](ui-03-evidence/23-cover-200.png).
Cada captura tiene XML y metadatos JSON. [Comprobaciones](ui-03-evidence/checks.json), [log nativo](ui-03-evidence/native-runtime.txt), [snapshot previo](ui-03-evidence/before-snapshot.json), [snapshot posterior](ui-03-evidence/after-snapshot.json) y [SHA256SUMS](ui-03-evidence/SHA256SUMS).

## Decisiones y límites

- Una reserva en ViewModel precede a la resolución de dados. Los toques repetidos se descartan; no forman una cola.
- Las actualizaciones de StateFlow combinan el resultado con el borrador actual. No asignan una copia anterior de toda la pantalla después de esperar al modelo.
- El reloj monotónico pertenece a la sesión del ViewModel; solo un pequeño componente de tiempo se actualiza cada segundo. En errores el tiempo queda fijo; reintentar narración inicia otro intento.
- El snapshot autoritativo se guarda antes de extraer memoria derivada. No hay transacción entre ambos almacenes: después de un cierre o fallo puede faltar memoria derivada aunque el turno esté guardado.
- **Borrador, turno pendiente y cronómetro viven en memoria**. Sobreviven a reentrada y configuración dentro del mismo ViewModel, pero no a muerte del proceso o reinicio. La recuperación duradera de acciones pendientes queda para otro incremento.
- Sin cancelación nativa, porcentajes/ETA inventados, ejecución automática, cloud ni optimizaciones de inferencia.
- La adaptación de bisagra sigue limitada a juego. El menú conserva **cinco intersecciones** con la banda de pliegue en la captura pendiente; están registradas, no se contabilizan como juego aprobado. Preparación/Settings necesitan un incremento propio.
- No certifica hardware plegable/tablet físico, lectores de pantalla, usuarios reales ni UI iOS. Task 051, minimapa/grafo y la migración de memoria semántica siguen fuera de este incremento.

## Reproducción

```sh
./gradlew :androidApp:assembleDebug :androidApp:assembleDebugAndroidTest :shared:testAndroidHostTest :shared:compileKotlinIosSimulatorArm64
./quality-kotlin verify
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
adb install -r androidApp/build/outputs/apk/androidTest/debug/androidApp-debug-androidTest.apk
adb shell am instrument -w dev.picon.mobile.ondevice.kataribenano.test/androidx.test.runner.AndroidJUnitRunner
```

Las pruebas controladas no necesitan el modelo; el recorrido offline usa el modelo previamente descargado y montado. Evitar `connectedDebugAndroidTest` en el AVD preparado: puede desinstalar la aplicación y borrar sus datos. Los scripts de captura adjuntos usan una carpeta temporal local; ajustar su ruta antes de reutilizarlos.
