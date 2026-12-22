# Kataribe Nano — Informe de experiencia de uso y juego

**Fecha:** 17 de noviembre de 2026.
**Enfoque:** jugar durante un viaje sin conexión, con las restricciones reales de un modelo local.
**Estado:** evaluación y propuestas; no se modificaron pantallas, reglas ni dependencias.

## Diagnóstico

Kataribe ya permite una experiencia local real: cargué el narrador con el modo avión activado, Wi-Fi y datos desactivados, completé tres acciones, recibí narración en inglés y español, cerré el proceso y recuperé el personaje y el historial. Ese es el punto de partida que conviene conservar.

La oportunidad principal no es competir con la imaginación o velocidad de un modelo cloud. Es hacer que el jugador pueda **prepararse antes de viajar, entender sus decisiones, leer cómodamente, esperar con confianza y retomar la aventura sin perder nada**. Hoy varias decisiones de interfaz interfieren con ese recorrido: el teclado y los paneles desplazan la historia, se pierde un borrador durante la generación y la configuración del narrador exige entender estados técnicos.

Recomiendo corregir primero los problemas de lectura, conservación de entrada, interpretación de acciones y continuidad offline. Una ampliación de memoria semántica no corregirá esos problemas de interacción.

## Qué se probó y qué significa la evidencia

- Checkout evaluado: `4ac7b6c`, rama `codex/semantic-memory-experiment`. El experimento anterior no cambió el código de la app.
- APK **debug**, versión 1.0 / código 1, paquete `dev.picon.mobile.ondevice.kataribenano`. SHA-256: `0abefd237d2be902b816491418e7cbc33e59b7f0a1a9c34547d222dce595087d`.
- Android 16, API 36, imagen 36.1 / build 14574095, arm64; 1080 × 2400, densidad 420, aproximadamente 411 dp de ancho.
- Primera pasada: `Medium_Phone_API_36.1`, abierto sin guardar cambios al AVD original, 6 GB de RAM y partición de datos de 6 GB. La configuración original tenía un núcleo. Se reprodujo falta de espacio al descargar.
- Segunda pasada: AVD temporal limpio `Kataribe_UX_Review`, cuatro núcleos, 6 GB de RAM, partición de 8 GB. Se usó para jugar, recuperar estado y probar accesibilidad visual.
- Gemma 4 E2B, archivo de 2.588.147.712 bytes y SHA-256 `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c`. Runtime Android actual 0.15.0.
- Para continuar tras el fallo de descarga se transfirió al segundo AVD el modelo real verificado y el personaje creado por la interfaz en la primera pasada. **No se simuló READY ni se usó un narrador falso**: la app realizó su verificación y carga nativa.
- Tres acciones ejecutadas: inspeccionar el suelo de sigilos (éxito), hablar con el custodio sobre la puerta (fallo), escuchar/esperar junto a la puerta con acción libre. La última recibió narración nueva en español.
- Las tres generaciones tardaron 14,35 s, 10,91 s y 13,69 s en este emulador; solo se usan para observar el comportamiento durante la espera. La carga nativa tras reiniciar tardó 1,81 s y omitió el hash completo usando su verificación guardada; véase el [registro del narrador](native-session.txt).
- Se probó texto al 100% y 200%, teclado abierto/cerrado, orientación horizontal, Ajustes/Atrás, cambio EN→ES y cierre completo del proceso entre sesiones.
- El snapshot conservó exactamente los mismos bytes tras reiniciar: 10 entradas de historial, 3 acciones, 4 entradas narrativas incluyendo la introducción, personaje Akira y 3 entradas de recap. Hash y registro en [sesión](session.json).

**D** = observación directa con interacción/captura; **C** = comprobación en código; **P** = propuesta de producto que requiere validar su valor. Las capturas son originales, sin retoque. Los XML se conservan para las pantallas utilizadas como evidencia; no sustituyen una prueba con lector de pantalla.

No se midieron rendimiento físico, consumo de batería, temperatura, una sesión prolongada, lectores de pantalla completos, gamepad, iOS ni una build release. Un ANR inicial de **System UI** del primer emulador se excluyó de los hallazgos de la app. Las esperas medidas en emulador sirven para observar la interfaz, no para predecir la velocidad de un teléfono.

## Lo que conviene conservar

- Identidad de consola fantástica, oscura y estructurada; no hace falta sustituirla por un launcher genérico ni añadir ilustraciones decorativas.
- Separación entre motor de reglas y narrador. Tiradas visibles, resultado de éxito/fallo y desglose opcional son una buena base para generar confianza.
- Creación de personaje con clase, equipo inicial y explicación de 4d6 descartando el dado menor. La información existe; necesita una presentación progresiva.
- Capacidad de crear el personaje mientras se prepara el modelo.
- Inferencia efectiva sin conexión y persistencia local del historial y del idioma.
- Reutilización de verificación guardada al recargar: el segundo arranque omitió el hash completo y cargó el modelo sin red.
- Contraste alto de los colores principales de lectura: los pares de tokens evaluados dan aproximadamente 13,34:1 para texto principal y 10,10:1 para secundario sobre la superficie. No hay motivo para afirmar que toda la paleta tiene mal contraste.

## Cambios prioritarios

Se usa la escala del proyecto: **S1** afecta seriamente una tarea o la confianza; **S2** es una mejora importante; **S3** es refinamiento. No se atribuye una caída de la app que no haya sido observada.

| ID | Nivel / evidencia | Hallazgo y cambio recomendado | Criterio de aceptación |
| --- | --- | --- | --- |
| UX-01 | S1 · D/C | **La narración pierde su espacio.** Con teclado abierto casi desaparece; al 200% y en horizontal no se ve la historia. Reducir el compositor a entrada + envío, hacer secundarias las herramientas y adaptar la estructura a la altura disponible. | Leer el último pasaje y alcanzar los controles en vertical, horizontal y al 200%, sin texto oculto ni bloquear el escalado. |
| UX-02 | S1 · D/C | **Se borra un borrador escrito durante la espera.** Separar la acción ya enviada del siguiente borrador; conservarlo o impedir editarlo explícitamente. | Lo escrito mientras se genera una respuesta permanece byte por byte después de recibirla. |
| UX-03 | S1 · D/C | **La intención puede dirigirse al objetivo equivocado.** «Talk to the custodian about the gate» terminó con recap «Spoke with Obsidian gate». Mostrar objetivo y tipo de acción antes de resolver; ofrecer entidades de la escena como opciones. | Hablar con el custodio sobre la puerta selecciona al custodio; una ambigüedad se hace visible y puede corregirse antes de gastar el turno. |
| UX-04 | S1 · D/C | **Descarga sin espacio suficiente.** Se aceptó descargar ~2,6 GB con unos 420 MB libres y terminó en ENOSPC. Comprobar espacio y explicar cuánto liberar antes de iniciar. | No comienza una descarga inviable; el error explica el problema y ofrece recuperación sin mensajes internos. |
| UX-05 | S1 · D | **Retomar exige cargar manualmente el modelo.** Tras cerrar el proceso, el archivo está presente pero jugar vuelve a estar deshabilitado. «Continuar partida» debería preparar el narrador automáticamente. | Un reinicio sin red restaura la partida y prepara el modelo con una acción del jugador; distingue archivo disponible de modelo en memoria. |
| UX-06 | S1 · D/C | **Ajustes es una salida del juego.** No tiene regreso dentro de la app; Atrás del sistema llevó al launcher Android. Añadir navegación de retorno consistente. | Atrás desde Ajustes vuelve al contexto anterior, conserva el estado y no obliga a relanzar la app. |
| UX-07 | S1 · D/C | **Borrar el modelo es demasiado fácil para quien viaja offline.** Se expone junto a cargar/descargar, incluso durante LOADING. Apartar la acción, confirmar consecuencias y deshabilitarla cuando esté en uso. | Ningún toque accidental elimina el recurso que permite jugar offline; se distingue claramente de borrar la partida. |
| UX-08 | S2 · D/C | **El autoscroll salta al final de la respuesta.** El inicio de la narración quedó fuera de vista al priorizar el resultado de dados al final. Anclar al comienzo del pasaje nuevo y respetar a quien está leyendo arriba. | La nueva respuesta empieza legible; no se pierde la posición de lectura y existe «Ir a lo nuevo». |
| UX-09 | S2 · D/C | **La espera ofrece poco control.** Se muestra «Narrador generando…», sin conservar un contexto de lectura cómodo ni una política visible de interrupción. Confirmar acción y resultado del motor, explicar la fase y definir salida/reintento seguro. | La acción se reconoce una vez; un reintento de narración no vuelve a tirar dados ni aplica consecuencias otra vez. No se inventan porcentajes ni cancelaciones. |
| UX-10 | S2 · D/C | **Localización incompleta.** En español persisten MODEL STATUS, READY, CURRENT SCENE, los verbos, Send y textos de error; la respuesta nueva sí fue española. Completar toda la experiencia funcional. | Preparar, crear, jugar y recuperar errores se puede hacer sin comprender inglés. El historial antiguo puede conservar su idioma original. |
| UX-11 | S2 · D | **La navegación española se recorta.** La fila principal deja poco ancho para AJUSTES; al aumentar texto empeora la competencia. Usar navegación adaptable y etiquetas breves. | Todas las opciones y su estado se ven y se activan con el idioma más largo y texto ampliado. |
| UX-12 | S2 · D | **La confirmación de personaje se aleja de la decisión.** Tras revisar atributos y tiradas hay que volver al inicio para crear. Fijar un resumen/CTA accesible o cerrar con una revisión final. | Se puede revisar y confirmar sin buscar el botón fuera de pantalla; se explican los requisitos pendientes. |
| UX-13 | S2 · D/P | **Muchas decisiones iniciales antes de jugar.** Se muestran 13 clases, atributos y equipo. Añadir selección por estilo y una ruta rápida opcional, con detalle expandible. | Una persona nueva entiende qué ofrece su clase, qué significan los atributos y cuándo terminó de preparar su personaje. |
| UX-14 | S2 · D/C | **Selección poco expresiva para accesibilidad.** En el árbol, Fighter y Custom seleccionados no exponen `selected`/`checked`; la diferencia principal es el borde. Añadir semántica de selección, agrupación y etiquetas de estado. | TalkBack anuncia opción, grupo y selección; no depende del color. Requiere validar con el lector real. |
| UX-15 | S2 · D/C | **Objetivos táctiles pequeños o disputados.** Algunos bounds interactivos miden 97 px ≈37 dp de alto. Verificar área efectiva y asegurar 48 dp sin solapamientos. | Clases y acciones se pueden activar con un dedo sin cambiar la opción contigua. |
| UX-16 | S2 · D/C | **Barras Android con poco contraste en juego.** Hora/iconos oscuros sobre fondo oscuro; el teclado también sigue el tema claro del sistema. Alinear superficie oscura, barras e insets, manteniendo preferencias del usuario. | Hora, batería y navegación son legibles; no hay contenido bajo barras ni salto que tape la lectura al abrir IME. |
| UX-17 | S2 · D/P | **Falta una preparación explícita para viajar.** El menú prioriza estado técnico y «Iniciar juego» incluso con historial existente. Mostrar partida actual, guardado y «Listo para jugar sin conexión». | Antes de salir se comprueba modelo, partida y preparación pendiente; durante el viaje se ofrece «Continuar». |
| UX-18 | S2 · D/C | **La preparación se pierde de vista al cerrar la hoja.** Durante la descarga el menú seguía mostrando MISSING; no hay pausa/reanudación en el flujo inspeccionado. Mantener progreso global y estados recuperables. | Se puede crear personaje o salir de la hoja sin perder información de progreso; una reanudación no promete conservar bytes si el descargador no lo soporta. |
| UX-19 | S2 · D/P | **La primera escena no ofrece un objetivo de juego suficientemente concreto.** Hay atmósfera, puerta, custodio y sigilos, pero el siguiente paso depende de conocer el sistema. Añadir objetivo breve y pistas accionables fieles al estado. | El jugador puede explicar qué intenta conseguir y decidir una primera acción sin leer documentación técnica. |
| UX-20 | S2 · D/P | **Los verbos no enseñan sus consecuencias.** Ataque, hablar, hechizo o acción libre parecen equivalentes; cambiar el chip cambia la mecánica. Mostrar atributo relevante y sugerencias contextuales sin eliminar escritura libre. | La intención elegida coincide con la tirada; equipo y capacidades mostrados reflejan reglas realmente implementadas. |
| UX-21 | S2 · D/C/P | **Memoria y continuidad no son visibles como información de juego.** El trasfondo debug muestra scores; un jugador necesita hechos, personajes y asuntos pendientes. Diseñar un diario de hechos confirmados con procedencia. | Distingue lo resuelto por el motor de lo contado por el narrador; no convierte invenciones en reglas ni promete recordar detalles nunca guardados. |
| UX-22 | S2 · D/C/P | **Falta confianza visible en el guardado.** La recuperación funcionó, pero no hay confirmación clara de qué se conserva ni exportación accesible en los ajustes recorridos. Añadir guardado discreto y una política de backup/exportación. | Cerrar y retomar sin red no pierde turnos confirmados; el jugador conoce la última partida guardada y el alcance de una copia. |
| UX-23 | S3 · D/P | **Lectura y duración sin preferencias propias del jugador.** Ofrecer tamaño/interlineado y extensión breve/normal, evaluados en el dispositivo. Conservar monospace en controles; probar alternativas para prosa. | Preferencias persisten y siguen siendo usables al 200%; ninguna opción promete una mejora de energía o velocidad no medida. |
| UX-24 | S3 · D/C/P | **Herramientas de diagnóstico compiten con jugar.** Lore y Copiar registro son de debug; Prompt permanece en el flujo común. Conservarlas en un acceso avanzado secundario. | La acción principal ocupa el espacio dominante; información educativa/técnica sigue accesible sin invadir lectura ni envío. |

### Evidencia de los problemas de lectura

| Teclado abierto | Texto al 200% |
| --- | --- |
| ![El panel desplaza la historia](evidence/24-action-keyboard.png) | ![La narración desaparece con texto ampliado](evidence/30-game-font-200.png) |

Al 200% se documenta el estado automático al final del log: el resultado de dados ocupa la pequeña zona disponible y la narración queda fuera de vista. No se afirma que el texto se haya borrado ni que sea imposible desplazar ese contenedor.

En ambos casos el problema es la distribución del espacio, no que el usuario haya elegido una configuración incorrecta. En [horizontal](evidence/44-landscape.png) también desaparecieron escena/historia y se recortaron controles inferiores. La solución debe adaptarse y permitir desplazar contenido; no reducir a la fuerza la letra del sistema.

En el ejemplo con teclado, el chip Inspect había insertado el verbo y el texto escrito se añadió como «InspectI inspect…». Además de compactar, conviene definir un contrato claro: o el chip selecciona el tipo de acción, o precompleta una frase editable con separación y selección adecuadas. No debe pedir al usuario que adivine cómo se combinan modo y texto.

### Evidencia de pérdida de borrador

Durante la segunda generación escribí «Wait for the custodian» sin enviarlo. La [captura durante la espera](evidence/28-draft-during-generation.png) muestra el texto y el estado de generación; al terminar, el campo quedó [vacío](evidence/29-second-turn-result.png).

Es diferente de limpiar la acción ya enviada. El jugador había escrito otra cosa mientras esperaba. Debe preservarse como borrador independiente. Mientras no exista ese contrato, es preferible deshabilitar claramente la edición a aceptar texto y descartarlo.

### Evidencia de objetivo incorrecto

La entrada fue «Talk to the custodian about the gate». El recap persistido registra «Spoke with Obsidian gate» y la [respuesta](evidence/29-second-turn-result.png) describe el intento de hablar con la puerta. El resolver actual cuenta tokens y desempata por orden de objetivos de la escena; no usa la relación «hablar con X sobre Y».

Esto no se debe atribuir simplemente a que el modelo local es pequeño. La interfaz puede eliminar la ambigüedad antes de narrar: **Hablar → Custodio**, con «sobre la puerta» como intención. Las identidades y alias deben ser independientes del idioma; pedir escribir el nombre inglés exacto no es una buena solución para jugar en español.

### Evidencia de preparación y recuperación offline

La descarga se inició con unos 420 MB libres. Después mostró [«write failed: ENOSPC»](evidence/17-model-after-failure.png). El archivo temporal fue eliminado tras el fallo, lo cual es positivo; la app debería haber evitado transferir datos antes de comprobar el espacio.

Tras cerrar el proceso, el archivo seguía allí y el guardado se conservó, pero [Iniciar juego quedó deshabilitado](evidence/39-cold-restart-offline.png). Fue necesario entrar en la hoja del modelo y pulsar Cargar modelo. La recarga fue local y usó la verificación guardada: **la capacidad offline existe; falta convertirla en un recorrido sencillo**.

El borrado no se ejecutó para conservar el entorno de prueba. En [LOADING](evidence/20-offline-model-load.png), Delete Model estaba habilitado. El código conecta la acción al borrado sin un diálogo de confirmación en el flujo inspeccionado. La consecuencia de quedarse sin narrador durante un viaje justifica tratarlo como riesgo importante, sin afirmar que se observó una caída.

## Recorrido recomendado para el viajero

### Antes de salir

El inicio presenta la promesa del juego y una preparación breve: **1. Prepara tu narrador · 2. Crea tu personaje · 3. Prueba una escena**. Descargar es una tarea previa al viaje, con tamaño comprensible, espacio necesario, recomendación de Wi-Fi y condiciones/licencia accesibles. No se promete jugar offline antes de tener los recursos.

El jugador puede crear el personaje mientras descarga. El progreso permanece visible fuera de la hoja. Una interrupción se explica y se recupera; pausa y reanudación solo se anuncian cuando realmente existen. No se fuerzan actualizaciones ni una descarga nueva al detectar que no hay red.

El estado final dice «Listo para jugar sin conexión» porque el archivo y la preparación fueron comprobados, no porque la app haya conseguido hacer ping a un servidor. La comprobación no necesita enviar contenido ni apagar conexiones del usuario automáticamente.

### Durante el viaje

La pantalla principal ofrece **Continuar: Akira · Anticámara · guardado reciente**. El jugador no elige entre escanear, verificar y montar un runtime. Al continuar, el narrador se prepara cuando haga falta y la app explica esa espera sin bloquear el acceso a su historial.

La pantalla de juego prioriza: contexto breve, relato legible, intención/objetivo, entrada y enviar. Dados, ficha, inventario y diario tienen acceso claro pero secundario. Una propuesta contextual como «Hablar con el custodio» reduce escritura y ambigüedad; «Otra acción…» conserva libertad.

Tras enviar, la acción queda confirmada una vez. El resultado del motor puede comunicarse antes de completar la narración. Si se escribe el siguiente intento, se conserva. Si el jugador vuelve a leer un párrafo anterior, la app no lo arrastra al final.

### Ante una interrupción

Al cambiar de app, perder pantalla o cerrar el proceso, debe quedar claro qué está guardado y qué está pendiente. Reintentar una narración no vuelve a ejecutar la acción. Cancelar debe tener un efecto real y definido; ocultar una pantalla mientras sigue consumiendo CPU no debe presentarse como cancelación.

Si el narrador no está disponible, el juego explica qué puede hacerse localmente. Un posible modo con resolución del motor y texto breve predefinido merece un experimento aparte: es una alternativa explícita, no una respuesta generada disfrazada ni un fallback cloud automático.

## Hacer que se sienta como juego

La atmósfera funcionó en las acciones probadas, incluida una respuesta española que planteó un precio para cruzar la puerta. Para convertirlo en decisiones comprensibles conviene:

- Mostrar una meta corta y las entidades relevantes, sin revelar secretos de la escena. No hace falta añadir un mapa para resolver este problema.
- Vincular acción, objetivo, atributo y consecuencia. Explicar qué significa «3 contra dificultad 10», con números detallados opcionales.
- Ayudar después de un fallo: que el jugador comprenda qué cambió y qué sigue siendo posible. El narrador no debe inventar recursos, recompensas o bloqueos que el motor no pueda sostener.
- Presentar capacidades y equipo con su efecto real. No deshabilitar hechizos a una clase ni prometer habilidades nuevas sin revisar las reglas actuales.
- Dar continuidad a asuntos pendientes en un diario. Una promesa, deuda o pista requiere un hecho guardado explícito; buscar vectores no crea esos hechos.
- Probar longitud narrativa breve/normal como preferencia. Las tres generaciones de esta sesión tuvieron 458, 607 y 882 caracteres. No se evalúan contra un modelo cloud; se evalúa cuánto cabe leer, qué decisión permiten y cuánto cuesta esperar en el dispositivo objetivo.

No recomiendo ampliar ahora combate, progresión o inventario para ocultar problemas de interacción. Primero debe resultar cómodo y fiable el ciclo actual.

## Accesibilidad y legibilidad

La guía Android recomienda objetivos táctiles de al menos **48 × 48 dp**. En los XML, algunos controles exponen 97 px de alto a densidad 420, aproximadamente 37 dp; la expansión real del área táctil y posibles solapamientos necesitan comprobarse, no inferirse solo de la apariencia. [Guía Android](https://developer.android.com/design/ui/mobile/guides/foundations/accessibility).

Los colores de texto principales tienen buen contraste en los pares medidos. El borde `#3B4B37` sobre `#1C1B1B` ronda 1,84:1: no debería ser la única pista de selección o interactividad. Las referencias de contraste distinguen texto normal y grande; no se declara conformidad WCAG a partir de cuatro pares de tokens. Tampoco se consideran automáticamente fallos los estados deshabilitados. [Contraste mínimo, W3C](https://www.w3.org/WAI/WCAG21/Understanding/contrast-minimum.html).

Pendiente para una revisión completa: TalkBack real, orden y agrupación de foco, anuncios de errores/generación/guardado, lectura de prosa larga, teclado físico, reducción de movimiento y dispositivos físicos. La presencia de TalkBack instalada o de texto en un XML no demuestra accesibilidad funcional.

## Historias propuestas para implementar después

Son un backlog de UX, **no cambios de aplicación autorizados por este informe**. Cada historia necesita conservar la separación entre motor y narrador.

| Historia | Definición y alcance | Casos de aceptación |
| --- | --- | --- |
| HU-UX-01 | Como viajero quiero preparar todos los recursos antes de salir para jugar sin red. Incluye espacio, descarga y disponibilidad persistente. | Espacio insuficiente; red interrumpida; recurso válido; modo avión sin actualizaciones obligatorias. |
| HU-UX-02 | Como jugador quiero continuar mi partida con un botón, aunque el narrador no esté cargado en RAM. | Proceso cerrado; carga local automática; idioma/personaje/historial intactos; error recuperable. |
| HU-UX-03 | Como lector quiero ver la historia mientras escribo y con texto grande. Incluye adaptación, insets y controles secundarios. | IME abierta; 200%; horizontal; último pasaje legible y todos los controles alcanzables. |
| HU-UX-04 | Como jugador quiero conservar el siguiente borrador mientras espero. | Escribir, editar y pegar durante generación; respuesta, error, cambio de pantalla y cierre/reapertura según política explícita. |
| HU-UX-05 | Como jugador quiero comprobar a quién y cómo dirijo una acción. | Custodio sobre puerta; objetivos homónimos; nombres ES/EN; acción libre; ninguna tirada antes de confirmar. |
| HU-UX-06 | Como jugador quiero interrumpir o reintentar sin duplicar consecuencias. | Una acción/resolución por ID; retorno desde background; cancelación real o limitación explícita; fallo del modelo. |
| HU-UX-07 | Como usuario quiero que todo el recorrido respete mi idioma y mi navegación. | Ajustes→Atrás vuelve al origen; labels/errores localizados; textos largos sin recortes. |
| HU-UX-08 | Como principiante quiero crear un personaje entendiendo mis opciones. | Clase con estilo y capacidad real; atributos explicados; CTA accesible tras revisar; confirmación de reemplazo. |
| HU-UX-09 | Como usuario de TalkBack quiero reconocer selección y estados. | Grupo/clase/acción seleccionada anunciados; progreso y errores oportunos; no robo de foco por narración. |
| HU-UX-10 | Como viajero quiero proteger mi partida y mi modelo descargado. | Guardado verificable; borrado diferenciado/confirmado; exportar/restaurar offline; política de backups clara. |

## Propuesta adaptativa: handset, plegables y tablets

**Añadido a partir del boceto del usuario.** Esta propuesta amplía UX-01 y UX-24. Describe una dirección de diseño; los layouts plegables/tablet todavía no se han implementado ni probado en esta auditoría.

![Boceto del usuario: relato a la izquierda; personaje, dados y minimapa a la derecha](references/user-adaptive-layout-sketch.jpg)

La imagen es una referencia de diseño aportada por el usuario, no una captura de la aplicación. Su distribución separa el relato y la entrada de acciones de la información de apoyo. Puede aplicarse a una ventana amplia de tablet o plegable, con adaptación a las zonas útiles de cada dispositivo.

### Distribución candidata

```text
┌───────────────────────────┬─────────────────────┐
│ Escena y objetivo actual  │ Personaje resumido  │
│                           ├─────────────────────┤
│ Relato e historial        │ Última tirada       │
│                           │ y sus consecuencias │
│                           ├─────────────────────┤
│                           │ Ruta descubierta    │
│                           │ ○──○──●             │
├───────────────────────────┤                     │
│ Tu acción          Enviar │                     │
└───────────────────────────┴─────────────────────┘
```

El relato es el contenido principal. Cuando no haya una bisagra que determine la división, conviene darle más ancho que al panel auxiliar y limitar la longitud de línea para una lectura cómoda. Las proporciones se validarán con contenido real; no se fija un reparto universal 50/50 o 60/40.

El panel auxiliar contiene una ficha resumida, el resultado de la última tirada y la ruta conocida. La ficha completa y el cálculo de dados se expanden bajo demanda. Si la altura no permite mostrar las tres secciones cómodamente, se alternan mediante accesos Ficha/Dados/Ruta. El mapa no debe reservar espacio vacío ni desplazar la lectura cuando todavía no exista información útil.

### Comportamiento por espacio y postura

| Situación | Distribución propuesta | Comportamiento que debe preservarse |
| --- | --- | --- |
| Handset o plegable cerrado | Relato y compositor compacto; información de apoyo en vistas secundarias. | Leer, escribir y volver al relato sin perder contexto ni borrador. |
| Plegable abierto en postura de libro | Relato a un lado, apoyo al otro; división compatible con la bisagra o separación real. | Ninguna línea, botón o ruta interactiva queda atravesada por una zona no utilizable. |
| Tablet o ventana amplia sin bisagra | Mismos dos paneles; proporciones y ancho de prosa ajustados al espacio. | Evitar estirar el texto a todo el ancho o duplicar controles para llenar la pantalla. |
| Plegado tipo portátil, con separación horizontal | Explorar relato en la parte superior y acciones/apoyo en la inferior, si ambas zonas son utilizables. | La postura y el teclado determinan cuánto apoyo cabe; no se imponen tres bloques verticales. |
| Ventana pequeña, multitarea o altura compacta | Reducir o esconder apoyo; escoger la distribución que conserve lectura y envío. | Una tablet en pantalla dividida puede necesitar la vista handset. Un teléfono horizontal no obliga a mostrar dos paneles. |
| Teclado abierto o texto ampliado | Recalcular el espacio útil y compactar información secundaria. | Mantener una zona de lectura utilizable y controles alcanzables, sin reducir la escala elegida por el usuario. |

La selección del layout se basa en **ancho y altura disponibles, insets, postura y zonas de separación**, además de la orientación. El nombre comercial o la categoría «tablet» no bastan. Se diseñan dos áreas dentro de la ventana de la app; no se presupone que pantalla exterior e interior puedan usarse simultáneamente.

La relación entre relato e información contextual corresponde al patrón de panel de apoyo documentado para pantallas adaptativas. Compose Multiplatform permite compartir adaptación por tamaño de ventana; el acceso a postura/bisagra y su integración efectiva deben verificarse por plataforma antes de elegir APIs o dependencias. [Layouts canónicos de Android](https://developer.android.com/develop/adaptive-apps/guides/canonical-layouts), [layouts adaptativos de Compose Multiplatform](https://kotlinlang.org/docs/multiplatform/compose-adaptive-layouts.html).

### Continuidad y ejecución local

Plegar, desplegar, rotar, abrir el teclado o redimensionar la ventana solo cambia la presentación. Debe conservar:

- Borrador y selección del texto, foco y panel auxiliar seleccionado.
- Posición de lectura y anclaje al pasaje actual.
- Partida, objetivo de la acción, tirada ya resuelta y narración pendiente.
- Una única sesión de juego y un único propietario del runtime: mostrar dos paneles no crea dos modelos ni dos generaciones.

La política de continuidad debe evitar recargar el modelo o repetir el turno por un cambio de distribución. Cualquier suspensión impuesta por el sistema se trata mediante el contrato de recuperación, sin asumir que la postura garantiza mantener el proceso vivo.

### Ruta o minimapa

El dibujo de nodos puede representar una **ruta de escenas descubiertas**. Cada nodo necesita una identidad persistente y un estado verificable: actual, visitado y conexiones conocidas. Las zonas no descubiertas no deben revelar secretos por el simple hecho de abrir el panel.

No se presupone que hoy exista un grafo navegable de campaña. Hay que definir qué datos produce el motor, cómo se guardan y qué significa tocar un nodo. Consultar una escena conocida y desplazarse hasta ella son acciones diferentes; el mapa no autoriza un viaje que las reglas no soporten. La narración generada no establece por sí sola conexiones, coordenadas ni estados de visita.

### Entregas y nuevas historias propuestas

**Entrega 1 — Adaptar componentes existentes.** Redistribuir relato, compositor, ficha y dados; ofrecer apoyo secundario en handset y panel lateral cuando quepa. Resolver los fallos de lectura ya observados sin hacer depender la mejora de un mapa nuevo.

**Entrega 2 — Incorporar la ruta.** Definir primero el modelo de escenas/conexiones, su persistencia, descubrimiento e interacción. Añadir el minimapa cuando pueda mostrar estado real y tenga una función de juego clara.

| Historia | Definición y alcance | Casos de aceptación |
| --- | --- | --- |
| HU-UX-11 | Como jugador quiero una distribución que aproveche el espacio disponible para leer y consultar información de apoyo. Incluye handset, ventana amplia y multitarea. | Un panel en espacio compacto; dos cuando caben; misma partida y contenido; Ficha/Dados accesibles en ambos modos; texto real y localizaciones largas sin recortes. |
| HU-UX-12 | Como viajero quiero plegar, rotar o cambiar de ventana sin perder lo que estaba haciendo. Incluye teclado, foco, lectura y generación en curso. | Cambiar de postura durante edición y generación; conservar borrador/cursor; no repetir tirada ni generación; bisagra libre; texto al 200% y altura compacta utilizables. |
| HU-UX-13 | Como jugador quiero consultar mi ruta descubierta para orientarme sin recibir información que mi personaje desconoce. Incluye datos persistentes de escenas y conexiones conocidas. | Escena actual identificable; visitas conservadas tras reiniciar offline; nodos táctiles/accesibles; secretos ocultos; tocar un nodo cumple la función definida y no altera el mundo sin resolución del motor. |

Estas historias amplían el backlog de diseño del informe; no representan implementación realizada. La validación necesita un emulador plegable, una tablet, pruebas de redimensionamiento y dispositivos físicos de las plataformas soportadas. Los resultados handset de esta auditoría no certifican esos formatos.


## Orden recomendado de trabajo

1. **Fiabilidad de interacción:** UX-01, 02, 03 y 06. La propuesta adaptativa anterior amplía UX-01; su primera entrega reorganiza lo existente y deja la ruta para una entrega separada. Son correcciones del ciclo que más afectan leer, escribir y entender lo que ocurrió. Validarlas con narrador controlado y con modelo real.
2. **Viaje y continuidad:** UX-04, 05, 07, 17, 18 y 22. Preparar antes de salir, continuar sin comprender el runtime y conservar progreso.
3. **Comprensión y accesibilidad:** UX-08 a 16. Localización, anclaje de lectura, estados, personaje, controles y navegación de sistema.
4. **Profundidad de experiencia:** UX-19 a 24. Probar objetivos, sugerencias, diario y preferencias con jugadores; mantener las herramientas de desarrollo disponibles en segundo plano.

No estimaría días sin convertir estas historias en tareas de diseño/ingeniería: por ejemplo, conservar un borrador puede ser acotado; reintento sin duplicar consecuencias atraviesa el contrato del turno y requiere más cuidado.

### Criterios para aceptar la siguiente iteración

- Una persona nueva prepara la app sin consultar documentación técnica; entiende cuándo necesita red y cuándo ya puede viajar.
- Tras una prueba real en modo avión, puede completar acciones, cerrar el proceso y continuar sin pérdida ni descarga nueva.
- No se pierde texto introducido durante espera, error o navegación conforme al contrato definido.
- Leer y enviar siguen siendo posibles con IME, horizontal y 200%; se valida también la variante release.
- El objetivo confirmado coincide con la intención y la resolución; reintentar no cambia la tirada.
- Idioma, selección, progreso, errores y guardado son comprensibles con y sin lector de pantalla.
- En dispositivos físicos se mide una sesión de 30–60 minutos con batería/temperatura, background y almacenamiento limitado. No se exige alcanzar rendimiento cloud.

## Evidencia y referencias para ingeniería

Capturas principales: [inicio](evidence/04-menu.png), [modelo](evidence/06-model-current.png), [descarga](evidence/08-download-state.png), [personaje](evidence/13-character-selected.png), [atributos tras scroll](evidence/14-stats-scroll.png), [error de espacio](evidence/17-model-after-failure.png), [carga offline](evidence/20-offline-model-load.png), [primera escena](evidence/23-offline-first-scene.png), [teclado](evidence/24-action-keyboard.png), [espera](evidence/25-offline-narrating.png), [borrador](evidence/28-draft-during-generation.png), [resultado](evidence/29-second-turn-result.png), [200%](evidence/30-game-font-200.png), [Ajustes](evidence/34-settings-es.png), [menú español](evidence/35-spanish-return-menu.png), [narración española](evidence/38-spanish-offline-result.png), [reinicio](evidence/39-cold-restart-offline.png), [restauración](evidence/43-offline-restored-story.png), [horizontal](evidence/44-landscape.png).

Puntos de código inspeccionados, sin modificarlos:

- `shared/src/commonMain/.../ui/screens/KataribeNanoAppRoot.kt`: SettingsScreen (212), MainMenuScreen (326), creación (589), juego (697), compositor (944).
- `shared/src/commonMain/.../KataribeNanoAppViewModel.kt`: envío y guardado del turno (275), extracción y persistencia (296).
- `shared/src/commonMain/.../story/engine/SceneTargetResolver.kt`: solapamiento y desempate de objetivos.
- `shared/src/commonMain/.../ui/components/ClassSelectionGrid.kt`, `ActionChip.kt`, `TerminalInput.kt`, `StoryLog.kt`: selección, entrada y lectura.
- `shared/src/commonMain/.../ui/theme/ArcaneConsoleTheme.kt` y `androidApp/.../MainActivity.kt`: tokens, tema e insets.
- `shared/src/androidMain/.../modelsetup/engine/AndroidModelDownloader.kt`: descarga reiniciada desde cero y borrado del temporal ante error.

**Observación provisional de entrada:** una inyección rápida `adb input text Karmon` produjo «KKarmon» en la primera pasada. Sustituir por «Akira» mediante seleccionar todo funcionó. Esto requiere reproducción con Gboard por pulsaciones normales y en dispositivo físico; no se presenta como regresión confirmada ni se mezcla con la pérdida de borrador, que sí fue reproducida.

Esta revisión documenta el alcance probado y propuestas amplias; no certifica haber encontrado todos los problemas posibles ni sustituye pruebas con jugadores. La app quedó en un AVD temporal, sin red, orientación vertical y escala de texto normal, con la partida recuperada.


## Seguimiento: primer incremento UI-01

La auditoría anterior conserva su carácter histórico. Posteriormente se implementó la base de lectura y composición adaptable: historia prioritaria, compositor compacto, detalles en móvil y panel de personaje/dados con espacio suficiente. Incluye protección del texto durante generación y conservación de borrador/cursor/lectura al redimensionar.

[Historias y alcance](../../../development/increments/ui-01-adaptive-gameplay.md) · [Validación y capturas](../../../development/increments/ui-01-validation.md). Se verificaron 436 pruebas compartidas, 6 de interfaz Android, compilación Android/iOS simulator y un turno real sin conexión.

La vista amplia es una simulación de ventana; postura/bisagra, tablet física, minimapa, cola de borradores y el resto de hallazgos siguen pendientes.


## Seguimiento: segundo incremento UI-02

La partida incorpora datos nativos de bisagra de Android y distribuciones libro/mesa, con regreso a cubierta, tablet y fuente grande. Sus menús/detalles permanecen dentro de regiones seguras. Se corrigieron refresco del contenido movible y pérdida de foco al abrir teclado en mesa.

[Historias](../../../development/increments/ui-02-fold-aware-gameplay.md) · [Informe de validación y capturas nativas](../../../development/increments/ui-02-validation.md). Pasaron 444 pruebas compartidas y 15 Android; se verificaron posturas del emulador Pixel Fold y la distribución en Pixel Tablet.

Un turno local tomó 74 s en este AVD y se completó una sola vez al desplegar durante generación. La espera merece prioridad en el siguiente incremento. Preparación/Settings, prueba física, iOS nativo y minimapa permanecen pendientes.


## Seguimiento: tercer incremento UI-03

La espera permite editar un próximo borrador y cambiar su tipo, mostrando la acción enviada y tiempo transcurrido. Los errores permiten reintentar la misma narración o el mismo guardado, sin volver a tirar dados ni duplicar el turno. El menú explica y protege el estado pendiente.

[Historias](../../../development/increments/ui-03-narration-wait.md) · [Validación y evidencia offline](../../../development/increments/ui-03-validation.md). Pasaron 456 pruebas de lógica, 19 Android, compilación Android/iOS compartida y calidad Kotlin. Dos envíos reales sin conexión conservaron el próximo borrador; se probaron escritura con teclado, mesa/libro, menú, cubierta y 200%.

Los tiempos observados fueron 14,6 y 19,9 s en esa sesión de emulador; no son evidencia de una optimización del modelo. El próximo borrador y el turno pendiente aún no sobreviven a muerte del proceso. Preparación/Settings siguen sin adaptación de bisagra: el menú conserva intersecciones, registradas expresamente en el informe del incremento.
