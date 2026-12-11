# Rapport de tests — notif

Appareil : émulateur sdk_gphone64_x86_64, Android 15 (API 35)
Build : google/sdk_gphone64_x86_64/emu64xa:15/AE3A.240806.043/12960925:userdebug/dev-keys
Commit : 24a602e0301d2c740871ec7ba2232a323cca73f7

**Ce n'est pas un Samsung** : ces tests valident Android 15 « pur » (AOSP), pas One UI 7.

## Résultats

Valeur initiale sur l'émulateur : ``

- ✅ Sans autorisation : l'app refuse proprement et ne change rien
- ✅ Commande adb d'autorisation acceptée
- ✅ Autorisation vue par l'app
- ✅ 1. Lecture du paramètre
- ✅ 2-3. OFF écrit et relit 'confirmed'
- ✅ 4. ON restaure un réglage d'origine absent
- ✅ 4. ON restaure exactement une valeur d'origine
- ✅ ON fonctionne même si l'origine était déjà 'confirmed'
- ✅ Valeur d'origine conservée après relance de l'app
- ✅ Receiver de démarrage : remet OFF si le réglage est perdu
- ✅ Receiver de démarrage : ne touche pas au choix ON
- ✅ Message à l'écran : visible en ON, absent en OFF
- ✅ 5. Préparation : choix OFF
Après redémarrage normal : `confirmed`
- ✅ 5. Après redémarrage, le réglage OFF est conservé
- ✅ 5. Choix toujours enregistré dans l'app après redémarrage
- ✅ 5. Après redémarrage, plein écran sans message
Réglage effacé exprès avant le 2e redémarrage : `null`
- ✅ 5. Réglage perdu : remis à OFF par l'app ~30 s après la fin du démarrage

## notif shell (appairage sans fil, sans ordinateur)

Wi-Fi : Wifi is enabled
- ✅ Appairage avec le code des Paramètres, connexion, pm grant pour notif, vérification
- ✅ notif a bien l'autorisation après notif shell
```
adb_wifi_enabled = 0
Fenêtre d'autorisation : « Allow »
Débogage sans fil activé (adb_wifi_enabled = 1)
Débogage sans fil actif sur 10.0.2.16:37733
Fenêtre d'appairage : code à 6 chiffres, port 38039
Appairage sur 127.0.0.1:38039…
Appairage réussi en 353 ms
Connexion sur 127.0.0.1:37733…
Exécution : id
adb shell id -> uid=2000(shell) gid=2000(shell) groups=2000(shell),1004(input),1007(log),1011(adb),1015(sdcard_rw),1028(sdcard_r),1078(ext_data_rw),1079(ext_obb_rw),3001(net_bt_admin),3002(net_bt),3003(inet),3006(net_bw_stats),3009(readproc),3011(uhid),3012(readtracefs) context=u:r:shell:s0 (code 0)
Exécution : ls /dossier-inexistant
commande en erreur -> code 1
Exécution : pm revoke com.notif.app android.permission.WRITE_SECURE_SETTINGS
Exécution : pm grant com.notif.app android.permission.WRITE_SECURE_SETTINGS
pm grant WRITE_SECURE_SETTINGS pour notif : accordée et vérifiée
Connexion automatique (mDNS)…
Exécution : echo mdns-ok
Connexion automatique (mDNS) : mdns-ok
```

## Observations détaillées

```
Démarrage : choix=null autorisation=false valeur= -> inchangé
sans autorisation : valeur inchangée (null)
lecture OK
OFF -> confirmed
ON (origine absente) -> null
ON (origine com.exemple.video) -> com.exemple.video
Démarrage : choix=false autorisation=true valeur=null -> remis à OFF
Démarrage : choix=true autorisation=true valeur=confirmed -> inchangé
écran de test absent (essai 1), nouvel essai
ON  (valeur=null) : message visible = true
OFF (valeur=confirmed) : message visible = false
Démarrage : choix=false autorisation=true valeur=null -> remis à OFF
après redémarrage : valeur = confirmed, choix = false
écran de test absent (essai 1), nouvel essai
après redémarrage, OFF (valeur=confirmed) : message visible = false
```

## Non testé ici

- Samsung Galaxy A56 / One UI 7 : aucun appareil Samsung disponible dans la CI.
- Une vraie vidéo (YouTube, lecteur) : remplacée par une activité qui passe en plein écran de la même façon.
