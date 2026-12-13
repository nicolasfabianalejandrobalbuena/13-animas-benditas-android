# 13 Ánimas Benditas

Aplicación Android nativa en Kotlin y Jetpack Compose para leer la oración, escucharla y registrar el progreso de 13 días.

## Compilar

Se requiere JDK 17 y Android SDK Platform 35:

```sh
./gradlew assembleDebug
```

La APK se genera en `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions también compila el proyecto al hacer push a `main` y publica la APK como artefacto.

## Audio

Si existe `app/src/main/res/raw/oracion_13_animas.mp3` al compilar, la app lo reproduce. Si no está, ofrece lectura mediante una voz española instalada que funcione sin conexión. Para incorporar el MP3, crea `res/raw` si hace falta, coloca allí el archivo y vuelve a compilar.

El seguimiento de los 13 días se guarda en las preferencias privadas de la app con escritura inmediata.