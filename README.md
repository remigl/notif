# notif

App Android (Kotlin, Material 3) avec un interrupteur ON/OFF pour le message système
qui s'affiche quand une vidéo ou une app passe en plein écran
(« balayez depuis le bord pour quitter le plein écran »).

- **ON** : réglage d'origine, le message peut s'afficher.
- **OFF** : `immersive_mode_confirmations = confirmed`, le message ne s'affiche plus.

Pas de root, pas de compte, pas de publicité, pas d'accès Internet (aucune permission réseau).

## Télécharger l'APK

Les APK sont recompilées à chaque modification et publiées sur la branche
[`builds`](https://github.com/remigl/notif/tree/builds) :

- [notif-debug.apk](https://github.com/remigl/notif/raw/builds/notif-debug.apk)
- [notif-release.apk](https://github.com/remigl/notif/raw/builds/notif-release.apk) (optimisée, à préférer)

Le rapport des tests automatiques est dans
[`RAPPORT-TESTS.md`](https://github.com/remigl/notif/blob/builds/RAPPORT-TESTS.md).

## Installation

1. Sur le téléphone, ouvre le lien de l'APK et installe-la
   (autorise « Installer des applis inconnues » pour le navigateur si Android le demande).
2. **Une seule fois**, donne l'autorisation depuis un ordinateur (voir ci-dessous).
3. Ouvre **notif** et choisis ON ou OFF. Le changement est immédiat.

## Autorisation unique (obligatoire)

### Sans ordinateur : notif shell

La deuxième app du dépôt, **notif shell** (`com.notif.shell`, dossier `shell/`), remplace LADB :
elle utilise le *débogage sans fil* du téléphone (Android 11+, Wi-Fi requis) pour lancer
elle-même la commande adb.

1. Installe [notif-shell-release.apk](https://github.com/remigl/notif/raw/builds/notif-shell-release.apk).
2. Active les *Options de développement* puis *Débogage sans fil* (bouton dans l'app).
3. **Appairer** (une seule fois) : touche « Appairer », puis dans les Paramètres
   « Associer l'appareil avec un code d'association ». Une notification apparaît :
   déroule-la, « Saisir le code », tape les 6 chiffres. (Ou à la main en écran partagé : port + code.)
4. Touche **Autoriser notif**. L'app vérifie que l'autorisation est réellement accordée.
5. Coupe le débogage sans fil. Tu peux désinstaller notif shell : l'autorisation de notif reste.

notif shell contient aussi un petit terminal `adb shell` (sortie + code de sortie).
Tout se passe en local (127.0.0.1). Bibliothèque ADB : [libadb-android](https://github.com/MuntashirAkon/libadb-android).

### Avec un ordinateur

Le réglage est dans `Settings.Secure`. Android ne laisse **aucune** app ordinaire y écrire :
il faut la permission `WRITE_SECURE_SETTINGS`, que l'app ne peut pas obtenir seule ni
demander par une fenêtre. Elle s'accorde une fois par adb :

1. Sur le téléphone : *Paramètres → À propos du téléphone → Informations sur le logiciel*,
   touche 7 fois *Numéro de version* pour activer les *Options de développement*.
2. *Paramètres → Options de développement → Débogage USB* : activé.
3. Branche le téléphone à l'ordinateur ([outils adb](https://developer.android.com/tools/releases/platform-tools)) et lance :

   ```
   adb shell pm grant com.notif.app android.permission.WRITE_SECURE_SETTINGS
   ```

4. Rouvre notif : l'interrupteur devient actif.
5. Tu peux désactiver le débogage USB et les options de développement :
   l'autorisation reste acquise tant que l'app n'est pas désinstallée.

## Retirer l'autorisation

- Remets d'abord l'interrupteur sur **ON** si tu veux retrouver le réglage d'origine.
- Puis, au choix :
  - désinstaller notif (retire l'autorisation), ou
  - notif shell → « Retirer », ou
  - `adb shell pm revoke com.notif.app android.permission.WRITE_SECURE_SETTINGS`
- Pour remettre le réglage d'origine sans l'app : `adb shell settings delete secure immersive_mode_confirmations`

## Fonctionnement

- Avant de passer à OFF, la valeur d'origine est sauvegardée (stockage privé de l'app).
- ON restaure exactement cette valeur. Si elle était absente — ou déjà `confirmed` — le
  réglage est supprimé, sinon ON ne réautoriserait pas le message.
- Après chaque écriture, la valeur est relue : l'écran affiche toujours l'état réel,
  jamais l'état demandé. En cas d'échec, un message d'erreur s'affiche.
- Au redémarrage, si le choix était OFF et que le téléphone a perdu le réglage, l'app le remet.
- Si tu appuies sur « OK » dans le message système, Android écrit lui-même `confirmed` :
  l'app passe alors à OFF à l'écran, c'est normal.

## Samsung / One UI

Ce réglage vient d'Android (AOSP). Les tests automatiques tournent sur un émulateur
Android 15 standard, **pas sur un Samsung**. Si One UI 7 affiche ce message avec son propre
mécanisme, l'interrupteur changera bien la valeur mais le message pourrait rester.
Test sur le Galaxy A56 :

```
adb shell settings get secure immersive_mode_confirmations   # doit afficher confirmed en OFF
```

puis lance une vidéo en plein écran.

## Compiler

Android Studio, ou :

```
./gradlew assembleDebug assembleRelease
```

La CI (`.github/workflows/build.yml`) compile, lance les tests sur émulateur Android 15
(dont un vrai redémarrage) et publie les APK sur la branche `builds`.

La release est signée avec la clé du dépôt si les secrets `NOTIF_KEYSTORE_BASE64` et
`NOTIF_KEYSTORE_PASSWORD` existent ; sinon avec une clé de compilation temporaire. Dans ce
cas, chaque nouvelle version demande de désinstaller la précédente (et de refaire la
commande adb).
