# Immersif OK

Petite app Android (Java, sans dépendance) qui fait l'équivalent de :

    settings put secure immersive_mode_confirmations confirmed

→ supprime la bulle « Balayez depuis le haut pour quitter le plein écran ».
Elle applique le réglage à l'ouverture et au redémarrage du téléphone.

## Compiler

- **GitHub** : pousse ce dossier dans un dépôt, l'onglet *Actions* compile et
  l'APK se télécharge dans l'artefact `ImmersifOK-apk`.
- **En local** (Android Studio ou SDK installé) : `gradlew assembleDebug`
  → `app/build/outputs/apk/debug/app-debug.apk`

## Permission (une seule fois)

Android ne laisse aucune app écrire dans `Settings.Secure` sans cette
permission, qui ne s'accorde que par adb :

    adb install app-debug.apk
    adb shell pm grant be.remi.immersifok android.permission.WRITE_SECURE_SETTINGS

Ensuite, ouvre l'app : le réglage est appliqué. La permission reste
accordée tant que l'app n'est pas désinstallée.
