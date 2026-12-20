# Sanivox

Aplicación Android que transcribe la voz a texto sin conexión a internet. Está pensada para emergencias médicas extrahospitalarias: el profesional sanitario registra las intervenciones hablando, sin dejar de atender al paciente.

Es el Trabajo Fin de Grado de Mateo Rodríguez Santander en el Grado en Ingeniería del Software de la ETSISI (Universidad Politécnica de Madrid).

> Sanivox es un proyecto académico. No se ha validado con pacientes ni en un servicio de emergencias real.

## Funciones

- **Grabación manos libres.** Se inicia y se detiene con una palabra clave o con un botón.
- **Carpetas.** Cada transcripción se guarda con su fecha y hora, y se puede mover de una carpeta a otra.
- **Búsqueda** por texto, por día y por hora.
- **Corrección del texto** sin perder lo que se dictó, con historial de cambios.
- **Papelera** que conserva lo borrado durante 30 días.
- **Exportación** a PDF, JSON y XML.
- **Cifrado** de las transcripciones en el dispositivo y bloqueo opcional con huella o PIN.
- **Modo oscuro** y colores pensados para personas con daltonismo.

El reconocimiento se hace en el propio teléfono. El único permiso que pide la aplicación es el del micrófono.

## Requisitos

- Android Studio compatible con el plugin de Android para Gradle 8.8 y JDK 17 o superior.
- Un dispositivo o emulador de 64 bits con Android 7.0 (API 24) o superior.
- Un modelo de voz de Vosk en español.

| Modelo | Descarga | Memoria y espacio | WER en las pruebas del TFG |
|---|---|---|---|
| [`vosk-model-es-0.42`](https://alphacephei.com/vosk/models/vosk-model-es-0.42.zip) (completo) | 1,4 GB, 2,2 GB descomprimido | 8 GB de RAM y 5 GB libres | 2,17 % |
| [`vosk-model-small-es-0.42`](https://alphacephei.com/vosk/models/vosk-model-small-es-0.42.zip) (ligero) | 39 MB | Mucho menores | 23,37 % |

El completo es el recomendado. El ligero sirve para probar la aplicación en un dispositivo con poca memoria. Ambos se publican en la [página oficial de Vosk](https://alphacephei.com/vosk/models) con licencia Apache 2.0.

## Instalación

Los modelos no están en el repositorio por su tamaño, así que hay que añadir uno a mano.

### 1. Descargar el proyecto

```
git clone https://github.com/Mattymathius/sanivox.git
```

Después se abre la carpeta en Android Studio y se espera a que termine la sincronización de Gradle.

### 2. Añadir el modelo

Hay dos formas. En las dos se descarga el modelo y se descomprime sin cambiar el nombre de la carpeta.

**Modelo ligero, dentro de la aplicación.** Se copia la carpeta en `app/src/main/assets/`, de modo que quede así:

```
app/src/main/assets/vosk-model-small-es-0.42/
├── am/
├── conf/
├── graph/
└── ivector/
```

Al ejecutar la aplicación, el modelo se copia al almacenamiento interno la primera vez.

**Modelo completo, con adb.** Así no se genera un APK de más de 2 GB. Primero se instala la aplicación desde Android Studio y se abre una vez; avisará de que falta el modelo. Después, desde la carpeta que contiene `vosk-model-es-0.42`, se ejecutan estos comandos:

```
adb push vosk-model-es-0.42 /data/local/tmp/
adb shell run-as com.example.sanivox cp -r /data/local/tmp/vosk-model-es-0.42 files/
adb shell run-as com.example.sanivox touch files/vosk-model-es-0.42/.copia_completa
adb shell rm -r /data/local/tmp/vosk-model-es-0.42
```

Durante la copia hace falta el doble de espacio. Al terminar se pulsa **Reintentar** en la aplicación. Esta forma solo funciona con la versión de depuración, que es la que instala Android Studio por defecto.

Si están los dos modelos, se usa el completo. Al desinstalar la aplicación se borran tanto el modelo como las transcripciones.

### 3. Ejecutar

Se pulsa **Run** en Android Studio y se concede el permiso del micrófono.

## Uso

1. Al abrir la aplicación se carga el modelo. Con el completo tarda unos segundos (7 en un OnePlus 15).
2. Para empezar a grabar se dice **«dakota»** o se pulsa **Iniciar**.
3. Se dicta con normalidad. El texto aparece en pantalla y el panel cambia de color mientras se graba.
4. Para terminar se dice **«tango»** o se pulsa **Detener**. La transcripción se guarda en la carpeta abierta.

Al seleccionar transcripciones se pueden mover, compartir o borrar. La papelera y el historial de cambios están en el menú **Más opciones**.

En **Ajustes** se cambian las palabras clave, se activa el modo oscuro y se configura el bloqueo. Cada palabra clave debe ser una sola palabra, de al menos 3 letras, que conozca el modelo.

Los archivos exportados no van cifrados, para poder compartirlos.

## Pruebas

```
./gradlew testDebugUnitTest
```

En Windows se usa `gradlew.bat`. Son pruebas unitarias y no necesitan emulador ni modelo de voz. El proyecto se ha desarrollado con ATDD y TDD; los criterios de las últimas funciones están en [`docs/criterios-aceptacion.md`](docs/criterios-aceptacion.md).

## Tecnologías

Kotlin, Jetpack Compose, Material 3, Kotlin Coroutines y Vosk. Las transcripciones se cifran con AES-256 en modo GCM y la clave se guarda en Android Keystore.