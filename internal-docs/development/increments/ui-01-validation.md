# UI-01 — Resultado del primer incremento

Fecha: 2026-11-17. Rama: `codex/adaptive-gameplay-increment-1`.
Historias y alcance: [UI-01](ui-01-adaptive-gameplay.md).
Commits: `0921e03` (historias), `f5e2f6b` (implementación), `33d7a2e` (anclaje de lectura).

## Resultado

La partida ahora prioriza la historia y un compositor compacto. Personaje, atributos, última tirada y escena aparecen en un panel lateral cuando el espacio lo permite; en móvil se consultan con **Details**. Las herramientas existentes siguen en un menú secundario. En ventanas anchas y bajas el compositor se coloca junto al relato y puede desplazarse.

El criterio usa ancho, altura útil y escala de texto, después de los insets. La UI compartida conserva el borrador, cursor y estado de lectura al cambiar de disposición. Elegir un tipo de acción conserva el texto exactamente, incluso vacío: ya no inserta un verbo inglés. Los controles nuevos tienen etiquetas EN/ES/PT-BR.

Durante generación se deshabilitan edición, selección y envío. Es una solución acotada al problema previo: la actualización final del ViewModel reemplazaba el texto escrito mientras se esperaba. Todavía no existe un borrador independiente en cola.

La prueba manual detectó que una ventana grande podía hacer que toda la lista cupiera y que LazyColumn ajustara su posición al inicio. Se añadió espacio final para permitir mantener el pasaje anclado arriba, con una regresión automatizada y una nueva comprobación móvil → amplio → móvil.

## Verificación realizada

| Comprobación | Resultado |
| --- | --- |
| Compilación Android debug y APK de pruebas | Pasó |
| Compilación Kotlin para iOS Simulator arm64 | Pasó; no se ejecutó UI iOS |
| Pruebas compartidas de host | 436, sin fallos ni omisiones |
| Pruebas Compose Android sobre pantalla con datos controlados | 6, sin fallos: callbacks/detalles, tres disposiciones con borrador/cursor, restauración, bloqueo durante generación, 200%, retorno desde lista que cabe completa |
| Formato y Detekt (`./quality-kotlin verify`) | Pasó, incluido el hook de commit |
| App real en AVD Android 16, modo avión, Wi-Fi/datos apagados | Envío táctil y narración local, controles deshabilitados mientras espera, recuperación y guardado del turno |
| Retrato + IME / texto 200% + IME | Historia y envío visibles; viewport de lectura 929 / 537 px |
| Horizontal + IME | Historia y envío visibles; viewport de 142 px; controles secundarios desplazables |
| Ventana amplia simulada | Dos paneles con personaje/atributos/dados; vuelta al móvil conserva el pasaje |
| Estado tras pruebas y cambios de tamaño finales | Snapshot intacto, 13 entradas; sin nuevas generaciones ni cargas por redimensionar |

Turno real: **Inspect**, “I inspect the sigil floor.”, tirada **16 vs DC 11**. Gemma 4 E2B respondió en **9.703 ms**, 461 caracteres. El historial pasó de 10 a 13 entradas. Es una observación del emulador, no un benchmark ni una medida de autonomía o rendimiento de un móvil físico. El modelo cargado conservó el checksum configurado `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c`.

## Evidencia

[Datos, entorno y resultados](ui-01-evidence/verification.json), [build](ui-01-evidence/build.txt), [6 pruebas instrumentadas](ui-01-evidence/instrumentation.txt), [runtime nativo](ui-01-evidence/runtime.txt), [hashes de archivos](ui-01-evidence/SHA256SUMS.json).

- [Móvil con teclado](ui-01-evidence/ui01-phone-ime.png), [200% con teclado](ui-01-evidence/ui01-phone-200-ime.png), [horizontal con teclado](ui-01-evidence/ui01-landscape-ime.png).
- [Generación](ui-01-evidence/ui01-generating.png), [turno completado](ui-01-evidence/ui01-turn-complete.png).
- Corrección final: [móvil](ui-01-evidence/ui01-final-phone.png), [amplio](ui-01-evidence/ui01-final-wide.png), [regreso al móvil](ui-01-evidence/ui01-final-returned-phone.png), [detalles](ui-01-evidence/ui01-final-details.png). Cada captura tiene XML acompañante.

Las pruebas de pantalla usan acciones semánticas para callbacks en tamaños controlados; el envío y los detalles también se probaron mediante toques en la app real. La regresión final se ejecutó instalando ambos APK con `adb install -r` y usando `adb shell am instrument -w dev.picon.mobile.ondevice.kataribenano.test/androidx.test.runner.AndroidJUnitRunner`.

**Entorno aislado:** `connectedDebugAndroidTest` desinstala la app al finalizar por configuración predeterminada de UTP. Se restauró el snapshot de auditoría y el modelo verificado antes del smoke real. La ejecución final directa conserva ambos. Para repetir, usar un AVD dedicado; no ejecutar el flujo de Gradle sobre una instalación con datos que se quieran conservar sin copia.

## Revisión y límites

No quedaron bloqueantes nuevos identificados dentro de UI-01 tras corregir el anclaje. No es una certificación de toda la app. Las observaciones de la auditoría sobre resolver objetivos, preparación, navegación, traducción previa y reglas/narración siguen abiertas; Task 051 conserva sus condiciones pendientes.

Compromisos: hay espacio de desplazamiento al final del relato para conservar su anclaje; no hay cola de borradores y el compositor se bloquea durante la espera. En horizontal con teclado la lectura mejora frente a quedar oculta, pero sigue siendo corta. La última narración sigue atrayendo el scroll cuando llega; controlar ese salto mientras se lee historia anterior requiere una política separada. Ni borrador ni selección se prometen persistentes después de matar el proceso.

La ventana amplia se simuló cambiando la densidad de este AVD a 200 y luego restaurando 420. No se probó una tablet o plegable físico, bisagra separadora, postura tabletop ni UI iOS. El emulador queda en retrato, texto 100%, densidad original y modo avión, con la partida y el modelo local disponibles.

Siguiente recomendación: un incremento específico para postura/bisagra y continuidad al plegar, con historias propias y pruebas en un emulador plegable y tablet; mantener el minimapa como entrega independiente que dependa de un grafo de mundo real.
