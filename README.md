# Bulle plein écran

Petite app Android (Java, sans dépendance) avec un interrupteur pour afficher
ou masquer la bulle « Balayez depuis le haut pour quitter le plein écran ».

- Interrupteur **désactivé** → `settings put secure immersive_mode_confirmations confirmed`
- Interrupteur **activé** → le réglage est effacé (comportement d'origine d'Android)

Le choix est mémorisé et réappliqué au redémarrage si la ROM l'a perdu.
L'app ne change rien tant que tu n'as pas touché l'interrupteur.

## Récupérer l'APK

Onglet *Actions* du dépôt → dernière compilation → artefact `ImmersifOK-apk`.
En local : `gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`

## Autorisation (une seule fois)

Android ne laisse aucune app modifier ce réglage sans l'autorisation
`WRITE_SECURE_SETTINGS`, qui ne s'accorde que par adb :

    adb install app-debug.apk
    adb shell pm grant be.remi.immersifok android.permission.WRITE_SECURE_SETTINGS

L'autorisation reste valable tant que l'app n'est pas désinstallée.
