#!/usr/bin/env bash
# Tests sur émulateur Android 15, y compris un vrai redémarrage.
# Produit report/RAPPORT-TESTS.md et report/logs/.
set -u
PKG=com.notif.app
RUNNER=$PKG.test/androidx.test.runner.AndroidJUnitRunner
PERM=android.permission.WRITE_SECURE_SETTINGS
OUT=report; mkdir -p $OUT/logs
R=$OUT/RAPPORT-TESTS.md
FAILED=0

ok()   { echo "- ✅ $1" >> $R; }
ko()   { echo "- ❌ $1" >> $R; FAILED=1; }
skip() { echo "- ⚠️ $1" >> $R; }
sh_()  { adb shell "$@" | tr -d '\r'; }

wait_boot() {
  adb wait-for-device
  for _ in $(seq 1 120); do
    [ "$(sh_ getprop sys.boot_completed)" = "1" ] && break; sleep 3
  done
  sleep 20   # laisse SystemUI et les receivers BOOT_COMPLETED finir
  sh_ svc power stayon true >/dev/null 2>&1
  sh_ settings put system screen_off_timeout 2147483647 >/dev/null 2>&1
  awake
}

awake() {
  sh_ input keyevent KEYCODE_WAKEUP >/dev/null 2>&1
  sh_ input keyevent 82 >/dev/null 2>&1   # déverrouille (pas de code sur l'émulateur)
  sh_ wm dismiss-keyguard >/dev/null 2>&1
  sleep 1
}

# $1 = Classe#méthode, $2 = description
run_test() {
  local log=$OUT/logs/$(echo "$1" | tr '#' '_').txt
  timeout 300 adb shell am instrument -w -e class "$PKG.$1" $RUNNER > "$log" 2>&1
  tr -d '\r' < "$log" > "$log.tmp" && mv "$log.tmp" "$log"
  if grep -q "^OK (" "$log"; then
    if adb logcat -d -s NotifTest:I 2>/dev/null | grep -q "IGNORÉ ${1%%#*}"; then skip "$2 — ignoré (voir journal)"; else ok "$2"; fi
  else
    ko "$2 — voir logs/$(basename "$log")"
    local shot=$(basename "$log" .txt).png
    sh_ screencap -p /sdcard/echec.png; adb pull /sdcard/echec.png "$OUT/logs/$shot" >/dev/null 2>&1
  fi
}

dump_logcat() { adb logcat -d -s NotifTest:I notif:I > "$OUT/logs/logcat-$1.txt" 2>&1; }

wait_boot
{
  echo "# Rapport de tests — notif"
  echo
  echo "Appareil : émulateur $(sh_ getprop ro.product.model), Android $(sh_ getprop ro.build.version.release) (API $(sh_ getprop ro.build.version.sdk))"
  echo "Build : $(sh_ getprop ro.build.fingerprint)"
  echo "Commit : ${GITHUB_SHA:-local}"
  echo
  echo "**Ce n'est pas un Samsung** : ces tests valident Android 15 « pur » (AOSP), pas One UI 7."
  echo
  echo "## Résultats"
  echo
} > $R

adb install -r out/notif-debug.apk > $OUT/logs/install.txt 2>&1 || ko "Installation de l'APK debug"
adb install -r out/notif-tests.apk >> $OUT/logs/install.txt 2>&1 || ko "Installation de l'APK de test"
adb logcat -c
echo "Valeur initiale sur l'émulateur : \`$(sh_ settings get secure immersive_mode_confirmations)\`" >> $R
echo >> $R

# 0. Sans autorisation (révoquer tue le processus de l'app : on le fait ici, hors test)
sh_ pm revoke $PKG $PERM >/dev/null 2>&1
run_test "NoPermissionTest" "Sans autorisation : l'app refuse proprement et ne change rien"

# Autorisation unique, comme sur le téléphone
sh_ pm grant $PKG $PERM
if sh_ dumpsys package $PKG | grep -q "$PERM: granted=true"; then ok "Commande adb d'autorisation acceptée"; else ko "Commande adb d'autorisation"; fi

# 1-4 + persistance
for t in permissionAccordee:"Autorisation vue par l'app" \
         lectureDuParametre:"1. Lecture du paramètre" \
         offEcritConfirmed:"2-3. OFF écrit et relit 'confirmed'" \
         onRestaureValeurAbsente:"4. ON restaure un réglage d'origine absent" \
         onRestaureValeurExacte:"4. ON restaure exactement une valeur d'origine" \
         origineDejaConfirmedDonneVraimentOn:"ON fonctionne même si l'origine était déjà 'confirmed'" \
         valeurOriginaleConserveeEntreDeuxLancements:"Valeur d'origine conservée après relance de l'app" \
         receiverDemarrageRemetOff:"Receiver de démarrage : remet OFF si le réglage est perdu" \
         receiverDemarrageNeForcePasOn:"Receiver de démarrage : ne touche pas au choix ON"; do
  run_test "ImmersiveSettingTest#${t%%:*}" "${t#*:}"
done

# Test visuel : le message apparaît-il vraiment ?
awake
run_test "BubbleTest#leMessageSuitLInterrupteur" "Message à l'écran : visible en ON, absent en OFF"
dump_logcat avant-redemarrage

# 5. Redémarrage réel
run_test "RebootScenario#avantRedemarrage" "5. Préparation : choix OFF"
diag() {
  {
    echo "### $1"
    echo "settings = $(sh_ settings get secure immersive_mode_confirmations)"
    echo "--- shared_prefs/notif.xml"
    sh_ run-as $PKG cat shared_prefs/notif.xml 2>&1
    echo "--- état du paquet"
    sh_ dumpsys package $PKG | grep -E "stopped=|WRITE_SECURE_SETTINGS|enabled=" | head
    echo
  } >> $OUT/logs/diagnostic.txt
}
diag "après préparation"
sh_ am start -W -n $PKG/.MainActivity >/dev/null 2>&1   # sort l'app de l'état « arrêté »
sleep 3
sh_ input keyevent 3

# 5a. Redémarrage normal : le réglage OFF doit simplement être conservé.
diag "avant redémarrage 1"
adb reboot
wait_boot
diag "après redémarrage 1"
V=$(sh_ settings get secure immersive_mode_confirmations)
echo "Après redémarrage normal : \`$V\`" >> $R
if [ "$V" = "confirmed" ]; then ok "5. Après redémarrage, le réglage OFF est conservé"; else ko "5. Après redémarrage, valeur = $V"; fi
run_test "RebootScenario#apresRedemarrage" "5. Choix toujours enregistré dans l'app après redémarrage"
awake
run_test "BubbleTest#apresRedemarragePasDeMessage" "5. Après redémarrage, plein écran sans message"
dump_logcat apres-redemarrage

# 5b. Réglage perdu (ex. remise à zéro par le système) : le receiver doit le remettre.
sh_ settings delete secure immersive_mode_confirmations
echo "Réglage effacé exprès avant le 2e redémarrage : \`$(sh_ settings get secure immersive_mode_confirmations)\`" >> $R
adb reboot
wait_boot
T=0; V=null
while [ $T -lt 180 ]; do
  V=$(sh_ settings get secure immersive_mode_confirmations)
  [ "$V" = "confirmed" ] && break
  sleep 5; T=$((T+5))
done
diag "après redémarrage 2"
adb logcat -d > $OUT/logs/logcat-complet-apres-boot2.txt 2>&1
adb logcat -d -s notif:I > $OUT/logs/logcat-boot.txt 2>&1
if [ "$V" = "confirmed" ]; then ok "5. Réglage perdu : remis à OFF par l'app ~$((T+20)) s après la fin du démarrage"
else ko "5. Réglage perdu : pas remis après 3 min (valeur = $V)"; fi


# ===== notif shell : appairage sans fil et autorisation sans ordinateur =====
echo >> $R
echo "## notif shell (appairage sans fil, sans ordinateur)" >> $R
echo >> $R
adb install -r out/notif-shell-debug.apk >> $OUT/logs/install.txt 2>&1 || ko "Installation de notif shell"
adb install -r out/notif-shell-tests.apk >> $OUT/logs/install.txt 2>&1 || ko "Installation des tests de notif shell"
sh_ pm revoke $PKG $PERM >/dev/null 2>&1
# Le débogage sans fil exige le Wi-Fi (comme sur un vrai téléphone).
sh_ svc wifi enable >/dev/null 2>&1
for _ in $(seq 1 30); do
  sh_ cmd wifi status 2>/dev/null | grep -qi "connected to" && break; sleep 2
done
echo "Wi-Fi : $(sh_ cmd wifi status 2>/dev/null | grep -i -m1 'connected\|disabled\|enabled')" >> $R
awake
LOG=$OUT/logs/shell_WirelessPairingTest.txt
timeout 300 adb shell am instrument -w -e class com.notif.shell.WirelessPairingTest \
  com.notif.shell.test/androidx.test.runner.AndroidJUnitRunner 2>&1 | tr -d '\r' > $LOG
if grep -q "^OK (" $LOG; then
  ok "Appairage avec le code des Paramètres, connexion, pm grant pour notif, vérification"
else
  ko "Parcours notif shell — voir logs/shell_WirelessPairingTest.txt et logs/shell-echec.png"
  sh_ screencap -p /sdcard/shell-echec.png; adb pull /sdcard/shell-echec.png $OUT/logs/ >/dev/null 2>&1
  sh_ uiautomator dump /sdcard/shell-echec.xml >/dev/null 2>&1; adb pull /sdcard/shell-echec.xml $OUT/logs/ >/dev/null 2>&1
fi
if sh_ dumpsys package $PKG | grep -q "$PERM: granted=true"; then ok "notif a bien l'autorisation après notif shell"; else ko "notif n'a pas l'autorisation après notif shell"; fi
adb logcat -d -s ShellTest:I notif-shell:I > $OUT/logs/logcat-shell.txt 2>&1
echo '```' >> $R
sed -E 's/^.*(ShellTest|notif-shell) *: //' $OUT/logs/logcat-shell.txt | grep -v "^-----" >> $R
echo '```' >> $R

{
  echo
  echo "## Observations détaillées"
  echo
  echo '```'
  cat $OUT/logs/logcat-avant-redemarrage.txt $OUT/logs/logcat-boot.txt $OUT/logs/logcat-apres-redemarrage.txt 2>/dev/null \
    | grep -E "NotifTest|notif" | sed -E 's/^.*(NotifTest|notif) *: //'
  echo '```'
  echo
  echo "## Non testé ici"
  echo
  echo "- Samsung Galaxy A56 / One UI 7 : aucun appareil Samsung disponible dans la CI."
  echo "- Une vraie vidéo (YouTube, lecteur) : remplacée par une activité qui passe en plein écran de la même façon."
} >> $R

cat $R
echo "===== Journaux des tests en échec ====="
grep -l -L "^OK (" $OUT/logs/*_*.txt 2>/dev/null | grep -v logcat | while read -r f; do echo "--- $f"; tail -60 "$f"; done
cat $OUT/logs/diagnostic.txt 2>/dev/null
exit $FAILED
