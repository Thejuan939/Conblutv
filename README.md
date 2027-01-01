# BT TV Remote

Mando de navegación básica para Android TV / Google TV mediante **Bluetooth HID**.
El teléfono se comporta como un mando físico (teclado + teclas multimedia), sin Wi-Fi
y sin tocar ajustes de red.

## Requisitos

- **Teléfono-mando:** Android 9 (API 28) o superior. La API `BluetoothHidDevice`
  no existe antes de Android 9. (Tu Android 10 sirve.)
- **TV:** cualquier Android TV / Google TV que acepte un mando Bluetooth.
- Android Studio (Hedgehog o posterior) para compilar.

## Botones incluidos

- D-pad: arriba, abajo, izquierda, derecha — **pulsación mantenida** (auto-repeat
  mientras mantienes el dedo)
- OK (Enter)
- Atrás, Inicio
- Volumen +/−, Mute — volumen también con **pulsación mantenida**
- Play / Pausa

El auto-repeat espera 400 ms tras la primera pulsación y luego repite cada 120 ms.
Esos valores están en `HidController` (`REPEAT_DELAY_MS`, `REPEAT_INTERVAL_MS`).

## Cómo compilar e instalar

1. Abre la carpeta `bttvremote` en Android Studio.
2. Si falta el Gradle wrapper (`gradle/wrapper/gradle-wrapper.jar`), Android Studio
   lo regenera al sincronizar. Si no, ejecuta en terminal: `gradle wrapper`.
3. Deja que sincronice las dependencias.
4. Conecta tu teléfono Android 10 por USB con depuración activada.
5. Pulsa **Run** (o `Shift+F10`). Se instalará la app.

## Cómo usar

1. **Empareja primero** tu teléfono con la TV:
   - En la TV: Ajustes → Mandos y accesorios → Añadir accesorio (ponla en modo
     emparejamiento).
   - En el teléfono: abre la app y pulsa **Emparejar (ajustes Bluetooth)**, o ve a
     Ajustes → Bluetooth y empareja con la TV.
   - El emparejamiento se hace una sola vez.
2. Abre la app y pulsa **Conectar**. Concede el permiso Bluetooth si lo pide.
3. Elige tu TV en la lista de dispositivos emparejados.
4. Cuando el estado diga "Conectado", usa los botones.

## Notas importantes

- **Solo navegación.** Bluetooth HID envía pulsaciones de teclas, no lanza apps ni
  contenido. Es intencional, según el alcance acordado.
- **Dirección del emparejamiento.** Algunas TV solo aceptan mandos que ellas inician.
  Si la TV no deja seleccionar el teléfono, inicia el modo de emparejamiento desde la
  TV y vuelve a intentar desde la app.
- **Volumen / Home / Back** van como "Consumer Control". Si en tu TV concreta alguna
  de estas teclas no responde, suele ser porque ese modelo mapea esa función de otra
  forma; el resto de navegación (D-pad + OK) es lo más universal.

## Estructura

```
app/src/main/java/com/example/bttvremote/
  HidConstants.kt    # Descriptor HID + códigos de tecla
  HidController.kt    # Registro del perfil, conexión y envío de reportes
  MainActivity.kt     # Permisos, selección de TV y botones
app/src/main/res/
  layout/activity_main.xml
  values/…
```
