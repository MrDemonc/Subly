# Subly SMS

Aplicación de SMS libre, privada y sin conexión para Android, construida con
Jetpack Compose y Material 3 Expressive.

Subly usa directamente el historial de SMS del sistema: no hay cuentas, nube,
analítica ni publicidad. La app **no declara el permiso de internet**, por lo que
tus mensajes y contactos nunca salen del dispositivo.

## Funciones

- Lista de conversaciones con búsqueda, avatares y contador de no leídos.
- Chat con burbujas, separadores por día, estado de envío y contador de SMS.
- Envío de SMS (incluidos multiparte) y guardado en el historial del sistema.
- Recepción de SMS con notificaciones y respuesta rápida desde la notificación.
- Creación de mensajes nuevos con selector de contactos.
- Apertura desde enlaces `sms:`, `smsto:`, `mms:` y `mmsto:`.
- Tema claro, oscuro o del sistema, color dinámico (Android 12+) y tipografía
  Material 3 Expressive.
- Interfaz en español.

## Requisitos

- Android 8.0 (API 26) o superior.
- Para **enviar** SMS, Subly debe ser la app de SMS predeterminada del sistema.
  Sin ese rol se pueden leer las conversaciones, pero aparece un aviso y el
  envío queda deshabilitado.
- Permisos: `READ_SMS`, `SEND_SMS`, `RECEIVE_SMS`, `POST_NOTIFICATIONS`
  (Android 13+) y, opcionalmente, `READ_CONTACTS` para mostrar nombres.

## Compilar

Requisitos de compilación:

- JDK 21.
- Android SDK Platform 37 (`compileSdk = 37`).
- Gradle se descarga automáticamente mediante el wrapper.

```bash
./gradlew :app:assembleDebug
```

El APK de depuración se genera en:

```
app/build/outputs/apk/debug/app-debug.apk
```

Para una build de release (sin firma configurada):

```bash
./gradlew :app:assembleRelease
```

La build de release activa R8. Para distribuirla, firma el APK con tu propia
clave. No se incluye ninguna clave de firma en el repositorio.

## Privacidad

- Sin permiso `INTERNET`: la app no puede enviar datos a ningún servidor.
- Sin SDK de análisis, publicidad, crash reporting ni servicios de Google Play.
- Sin cuentas ni sincronización.
- Los SMS se leen y escriben directamente en el proveedor del sistema.
- Los nombres de contactos se resuelven localmente y solo si concedes el permiso.
- `allowBackup` está desactivado y se excluyen los datos de la app de las copias
  de seguridad.

## Limitaciones

- **Solo SMS.** Los MMS no se descargan ni se envían. Si llega un MMS, se muestra
  una notificación informativa.
- No hay soporte para RCS.
- El envío usa la suscripción de SMS predeterminada; todavía no hay selector de
  SIM por conversación.
- Las conversaciones se leen del historial del sistema, no de una base de datos
  propia. Borrar la conversación desde Subly también la borra del historial.

## Estructura

```
app/src/main/java/com/demonlab/subly/
├── data/        Repositorio de SMS, contactos y ajustes
├── sms/         Envío, recepción, notificaciones y servicios del rol SMS
├── ui/          Pantallas Compose, componentes y tema
└── util/        Permisos, formato de fechas y contador de SMS
```

## Licencia

Subly SMS se distribuye bajo la **GNU General Public License v3.0**. Consulta
[`LICENSE`](LICENSE) para el texto completo.

Las dependencias de AndroidX/Jetpack Compose y Kotlin se usan bajo sus propias
licencias de código abierto (Apache 2.0).
