# UI-02 — Posturas y bisagra en la partida

Fecha: 2026-11-17. Rama: `codex/fold-aware-gameplay-increment-2`.
[Historias y alcance](ui-02-fold-aware-gameplay.md) · [Arquitectura](../../architecture/adaptive-gameplay.md).
Commits: `873e511` (historias), `02aec8c` (implementación), `0fb9864` (foco/IME).

## Resultado

La partida recibe información nativa de Android WindowManager y evita la bisagra real reportada por el sistema. En libro separa historia/acción y contexto; en mesa coloca relato arriba y contexto/controles abajo. Cuando no caben dos regiones útiles, utiliza la región segura más amplia. Una tablet sin bisagra conserva la adaptación por tamaño. El minimapa sigue pendiente de un grafo de mundo real.

Cabecera, texto, entrada, envío, menús y detalles de juego respetan las regiones. Con un pliegue reportado, los menús se expanden dentro del compositor y los detalles usan el área de lectura. Atrás cierra esas herramientas. No hay ventanas flotantes de juego sobre la bisagra.

La revisión encontró y corrigió dos problemas: el contenido recordado retenía valores de render después de moverse; ahora recibe argumentos explícitos. Además, cambiar el padre del campo al abrir la IME en mesa hacía perder el foco y cerrar el teclado. Ahora un único Layout mantiene tres subárboles estables y modifica su medida/posición. La nueva regresión abre el teclado real, verifica el foco y comprueba que Atrás pueda ocultarlo.

## Verificación

| Comprobación | Resultado |
| --- | --- |
| Android debug + APK de pruebas | Pasó |
| Kotlin compartido para iOS Simulator arm64 | Pasó; no se ejecutó UI iOS |
| Pruebas compartidas | 444, sin fallos ni omisiones |
| Android instrumentado | 15: 11 Compose (incluye IME real) + 4 de mapeo nativo; sin fallos |
| Formato/Detekt | Pasó, incluidos hooks de commit |
| Pixel Fold AVD | Abierto, libro, mesa por rotación, cubierta, regreso, 200%, IME, menús, detalles y Atrás |
| Pixel Tablet AVD | Horizontal/vertical, IME real, 200%; sin FoldingFeature |
| Auditoría de límites visibles | Cero intersecciones con la banda de bisagra y su margen en las capturas registradas |
| Continuidad | Mismo PID durante el ciclo plegable; borrador intacto; snapshot sin cambios hasta enviar el turno; una carga y una generación en esa sesión |

Los casos con tamaños controlados interceptan la IME del sistema. El caso con dimensiones nativas deja pasar su ruta normal. Las pruebas sintéticas cubren pliegue de grosor cero, grueso/descentrado, origen/insets, fuente grande, región reducida por teclado y geometría inválida. Esos casos no se presentan como mediciones de hardware físico.

La prueba nativa usó perfiles aislados de Pixel Fold y Pixel Tablet: Android 16, imagen 36.1 arm64, cuatro vCPU, 6 GB RAM y SwiftShader. Se forzaron DeviceState 0/1/2 y rotación; WindowInfoTracker emitió HardwareFoldingFeature FLAT/HALF_OPENED con límites verticales `[1104,0,1104,1840]` y horizontales `[0,1104,1840,1104]`. Al cerrar, el sistema apagó/bloqueó la cubierta; se reactivó y descartó el bloqueo del AVD sin PIN para continuar la misma partida. No se alteraron los AVD originales del usuario.

## Turno real sin conexión

Gemma 4 E2B estaba cargado desde el archivo verificado configurado. Modo avión, Wi-Fi y datos desactivados en ambos AVDs. Se envió **Inspect**, “Inspect the sigil floor again.”: **20 vs DC 11**, 440 caracteres de narración; el historial pasó de **13 a 16** entradas. Se desplegó el dispositivo durante la generación y el resultado se guardó una sola vez. Los controles quedaron deshabilitados mientras esperaba y volvieron a habilitarse al terminar.

En esta corrida la generación tardó **74.045 ms** (74,0 s; 74.090 ms con orquestación). Es una observación de este emulador, no un benchmark de móvil ni prueba de regresión de inferencia. No se cambió el modelo, runtime, prompt o motor. La sesión nativa registrada tuvo una sola carga y una sola petición; cambiar posturas no añadió cargas ni turnos.

La tablet recibió una copia del snapshot como datos de prueba y mantuvo exactamente su hash, con 16 entradas. No se implementó sincronización entre dispositivos. No se generó otro turno en tablet.

## Capturas y datos

| Caso | Captura |
| --- | --- |
| Libro / teclado | [Libro](ui-02-evidence/25-book.png) · [IME](ui-02-evidence/26-book-ime.png) |
| Mesa / teclado | [Mesa](ui-02-evidence/27-tabletop.png) · [IME corregida](ui-02-evidence/28-tabletop-ime.png) |
| Cubierta | [Continuación tras activar la cubierta](ui-02-evidence/30-closed-awake.png) |
| Texto 200% | [Región segura](ui-02-evidence/32-book-200.png) · [IME](ui-02-evidence/33-book-200-ime.png) |
| Menús y detalles | [Acciones](ui-02-evidence/35-action-menu.png) · [Detalles](ui-02-evidence/37-details.png) · [Herramientas](ui-02-evidence/39-tools-menu.png) |
| Turno y despliegue | [Generando](ui-02-evidence/41-generating-unfolded.png) · [Terminado](ui-02-evidence/42-turn-complete.png) · [Regreso a libro](ui-02-evidence/43-book-complete.png) |
| Tablet | [Horizontal](ui-02-evidence/54-tablet-landscape.png) · [Vertical](ui-02-evidence/55-tablet-portrait.png) · [IME](ui-02-evidence/56-tablet-ime.png) · [200%](ui-02-evidence/57-tablet-200.png) |

Cada PNG tiene XML y JSON con evento nativo, PID, escala/densidad, teclado, hash del snapshot y comprobación de límites. La captura selecciona la pantalla física de cubierta cuando corresponde y extrae el PNG sin el aviso textual que screencap antepone en dispositivos con varias pantallas.

[Resumen verificable y SHA del APK](ui-02-evidence/verification.json) · [Build](ui-02-evidence/build.txt) · [15 pruebas Android](ui-02-evidence/instrumentation.txt) · [Sesión nativa plegable](ui-02-evidence/fold-native.txt) · [Tablet](ui-02-evidence/tablet-native.txt) · [Hashes de evidencia](ui-02-evidence/SHA256SUMS.json).

Reproducción: construir APK/app y tests; instalar ambos con `adb install -r`; ejecutar `adb shell am instrument -w dev.picon.mobile.ondevice.kataribenano.test/androidx.test.runner.AndroidJUnitRunner`. Usar un AVD dedicado: el comando Gradle connectedDebugAndroidTest desinstala por defecto los datos. Los scripts de observación incluidos apuntan a emulator-5554 y a este entorno temporal; adaptar esas rutas para repetir en otro entorno.

## Revisión y límites

No quedaron S0/S1 nuevos identificados dentro de UI-02 tras las correcciones. Esta revisión no certifica toda la app ni dispositivos físicos.

- **S2 pendiente:** preparación, menú principal y Settings aún pueden atravesar la bisagra; esta entrega adapta la partida y sus herramientas.
- **S2 pendiente:** la espera observada de 74 s necesita un incremento de experiencia: borrador independiente y feedback recuperable; investigar cancelación nativa por separado. Continúa el bloqueo temporal de edición de UI-01.
- **S2 pendiente:** validación en plegable/tablet físicos, bisagra gruesa/descentrada real y UI iOS. Solo se admite un pliegue que abarque la ventana.
- **S3 compromiso:** fuente grande puede reducir la vista a una sola región y requerir consultar detalles; controles en regiones muy cortas se desplazan en lugar de reducir tipografía.

Los hallazgos anteriores sobre objetivos, descarga/espacio, navegación y traducción previa siguen abiertos. Task 051 conserva sus condiciones pendientes. No se añadieron mapa, reglas ni cambios al modelo o memoria.

Siguiente recomendación: priorizar espera de narración y borrador independiente, y después extender la protección de bisagra a preparación/Settings. El minimapa permanece como entrega separada con estado de mundo real.
