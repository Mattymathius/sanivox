# Criterios de aceptación de las funcionalidades nuevas

Cada criterio tiene al menos un test automático asociado (indicado entre corchetes).

## HU-09. Mover transcripciones entre carpetas (v1.4)

Como sanitario, quiero mover transcripciones a otra carpeta para reorganizar los registros de una intervención sin perder de dónde venían.

- **CA-09.1.** Dado una transcripción en «General», cuando la muevo a «Aviso 1», entonces deja de estar en «General», aparece en «Aviso 1» con su fecha original y consta que viene de «General». [`moverTranscripcionesGuardaElOrigen`]
- **CA-09.2.** Dado una transcripción movida dos veces, entonces se conservan todos los movimientos y la carpeta donde se grabó. [`variosMovimientosConservanElHistorialCompleto`]
- **CA-09.3.** Dado que en la carpeta destino hay otra transcripción del mismo instante, cuando muevo la mía, ninguna se sobrescribe. [`moverAUnaCarpetaConElMismoInstanteNoSobrescribe`]
- **CA-09.4.** Cuando muevo una transcripción a la carpeta en la que ya está, no cambia nada. [`moverALaMismaCarpetaNoHaceNada`]
- **CA-09.5.** Cuando la carpeta destino no existe, se informa del error. [`moverAUnaCarpetaInexistenteDaError`]
- **CA-09.6.** Cada movimiento queda en el historial de cambios sin copiar el texto clínico. [`elRegistroApuntaLosCambiosSinGuardarElTexto`]
- **CA-09.7.** Las exportaciones incluyen el origen y los movimientos. [`laExportacionIncluyeLosMovimientos`]

## HU-10. Corregir una transcripción (v1.5)

Como sanitario, quiero corregir errores del reconocimiento de voz sin perder lo que se dictó.

- **CA-10.1.** Dado una transcripción, cuando cambio su texto, entonces se muestra el nuevo, la fecha de grabación no cambia y el texto anterior queda guardado con la fecha del cambio. [`editarConservaElTextoOriginal`]
- **CA-10.2.** Cuando guardo sin cambiar el texto, no se crea ninguna versión. [`editarSinCambiosNoCreaVersion`]
- **CA-10.3.** No se puede dejar una transcripción vacía. [`editarConTextoVacioDaError`]
- **CA-10.4.** Al mover una transcripción corregida se conservan sus versiones. [`moverUnaTranscripcionEditadaConservaSusVersiones`]
- **CA-10.5.** Las exportaciones incluyen las versiones anteriores. [`laExportacionIncluyeElTextoOriginalDeLasEditadas`]

## HU-11. Papelera (v1.6)

Como sanitario, quiero poder recuperar lo que borro por error, porque en una intervención es fácil equivocarse de botón.

- **CA-11.1.** Dado una transcripción, cuando la borro, entonces desaparece de su carpeta y aparece en la papelera con la carpeta de la que salió y la fecha de borrado.
- **CA-11.2.** Dado una transcripción en la papelera, cuando la restauro, entonces vuelve a su carpeta con su texto, su fecha y su historial intactos.
- **CA-11.3.** Dado que su carpeta ya no existe, cuando la restauro, entonces se vuelve a crear la carpeta.
- **CA-11.4.** Cuando borro todas las transcripciones de una carpeta o elimino la carpeta, sus transcripciones van a la papelera.
- **CA-11.5.** Las transcripciones que llevan más de 30 días en la papelera se eliminan definitivamente.
- **CA-11.6.** Cuando vacío la papelera o elimino un elemento de forma definitiva, ya no se puede recuperar.
- **CA-11.7.** Justo después de borrar, puedo deshacer el borrado con un solo toque.
- **CA-11.8.** Enviar a la papelera, restaurar y eliminar definitivamente quedan en el historial de cambios.

## HU-12. Cifrado de las transcripciones (v1.7)

Como sanitario, quiero que los datos clínicos guardados en el móvil no se puedan leer fuera de la aplicación, porque contienen datos de salud de pacientes.

- **CA-12.1.** Cuando se guarda una transcripción, el fichero en disco no contiene el texto en claro. [`elFicheroGuardadoNoContieneElTextoEnClaro`]
- **CA-12.2.** La aplicación lee las transcripciones cifradas con su texto, fecha, movimientos y versiones. [`seLeeLoCifradoConTodoSuHistorial`]
- **CA-12.3.** Dado unas transcripciones guardadas sin cifrar por una versión anterior, cuando se abre la aplicación, entonces se cifran sin perder nada. Repetirlo no cambia nada. [`lasTranscripcionesAntiguasSeCifranSinPerderNada`]
- **CA-12.4.** Lo que está en la papelera también se guarda cifrado y se puede restaurar. [`laPapeleraTambienSeCifra`]
- **CA-12.5.** Una transcripción modificada fuera de la aplicación o cifrada con otra clave no se muestra y no impide ver las demás. [`unFicheroManipuladoSeIgnora`, `unFicheroDeOtraClaveSeIgnora`]
- **CA-12.6.** La clave se genera en el almacén de claves del dispositivo (Android Keystore) y no sale de él.
- **CA-12.7.** Los ficheros exportados se generan en una carpeta temporal que se vacía al abrir la aplicación.

## HU-13. Bloqueo con huella o PIN (v1.7)

Como sanitario, quiero poder bloquear la aplicación para que nadie que coja el móvil vea los datos de los pacientes, pero sin que me estorbe durante una intervención.

- **CA-13.1.** Por defecto el bloqueo está desactivado y la aplicación se abre directamente. [`porDefectoNoSeBloquea`]
- **CA-13.2.** Con el bloqueo activado, al abrir la aplicación se pide la huella, la cara o el PIN del dispositivo antes de mostrar nada. [`alAbrirSePideDesbloquear`]
- **CA-13.3.** Si se vuelve a la aplicación tras más de 1 minuto fuera, se pide otra vez; si es menos, no. [`volverAntesDelMinutoNoBloquea`, `volverDespuesDelMinutoBloquea`]
- **CA-13.4.** Mientras se está grabando no se bloquea nunca. [`grabandoNoSeBloquea`]
- **CA-13.5.** Si se cancela el desbloqueo, la pantalla sigue bloqueada y no muestra datos, con un botón para intentarlo de nuevo.
- **CA-13.6.** Si el dispositivo no tiene bloqueo de pantalla configurado, no se puede activar la opción y se explica por qué.
- **CA-13.7.** Si se quita el bloqueo de pantalla del dispositivo con la opción activada, la aplicación se abre, desactiva la opción y avisa, para no dejar las transcripciones inaccesibles. [`sinBloqueoDePantallaEnElDispositivoNoSeBloquea`]
- **CA-13.8.** Con el bloqueo activado, el contenido de la aplicación no se ve en la vista de aplicaciones recientes ni en capturas o grabaciones de pantalla. (Prueba manual)
- **CA-13.9.** Mientras la aplicación está bloqueada, el micrófono está apagado y la palabra clave no inicia ninguna grabación. Al desbloquear, vuelve a escuchar sin tener que hacer nada más. (Prueba manual)

## HU-14. Interfaz para emergencias (v1.8)

Como profesional de emergencias, quiero una pantalla clara y con controles grandes para poder usarla deprisa, con guantes, en movimiento y con poca luz.

- **CA-14.1.** Los textos tienen un contraste mínimo de 4,5:1 en los modos claro y oscuro (WCAG 2.1, nivel AA). [`elTemaClaroTieneContrasteSuficiente`, `elTemaOscuroTieneContrasteSuficiente`]
- **CA-14.2.** Iniciar y detener la grabación se hace con un único botón de todo el ancho de la pantalla, situado en la parte inferior. Un doble toque no inicia y detiene la grabación a la vez. (Prueba manual)
- **CA-14.3.** Mientras se graba, el panel inferior cambia de color, muestra la palabra «GRABANDO» y el tiempo transcurrido. El estado no se indica solo con el color. [`laDuracionSeMuestraEnMinutosYSegundos`]
- **CA-14.4.** Las transcripciones se agrupan por día («Hoy», «Ayer» o la fecha). [`hoyYAyerSeNombranAsi`, `losDemasDiasLlevanLaFechaYElAnioSoloSiEsOtro`, `ayerFuncionaEnCambioDeAnio`, `cadaDiaLlevaUnaSolaCabeceraYNoSePierdeNinguna`]
- **CA-14.5.** Las acciones de borrar no están junto al botón de grabar y siempre piden confirmación. (Prueba manual)
- **CA-14.6.** La pantalla principal se puede usar con el texto del sistema al 200 % y con el móvil en horizontal. (Prueba manual)
