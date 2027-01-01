# Mi Deuda al Día

Proyecto inicial Android nativo (Kotlin + Jetpack Compose).

## Incluye
- Saldo inicial editable desde preferencias internas (por ahora inicial $1.450.000).
- Meta mensual inicial $100.000.
- Registro de abonos diarios, cuota mensual y trabajos extra.
- Confirmación de movimiento antes de descontarlo del saldo.
- Calendario mensual con días que tienen abonos confirmados.
- Historial con confirmación/reversión y eliminación.
- Generación de informe PDF y menú nativo para compartirlo por WhatsApp u otra app.
- Respaldo JSON mediante el selector de documentos de Android; el usuario puede elegir Google Drive si está disponible en el selector.
- Restauración del respaldo JSON.

## Abrir y compilar
Abrir esta carpeta en Android Studio (JDK 17 recomendado) y dejar que Gradle sincronice. Luego ejecutar `app` o generar APK desde Build > Build Bundle(s) / APK(s) > Build APK(s).

## Importante
Este es un primer proyecto fuente, no una APK compilada. El respaldo a Drive usa el selector de documentos del sistema y requiere elegir manualmente una ubicación de Google Drive; todavía no implementa sincronización automática OAuth. La persistencia actual usa SharedPreferences y es adecuada para un prototipo; antes de uso definitivo conviene migrar a Room, añadir PIN y validar PDF multipágina y restauración.
