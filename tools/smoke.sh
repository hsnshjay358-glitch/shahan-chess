#!/usr/bin/env bash
# Emulator smoke test: install, play a few moves (tap and drag), history, undo, kill + continue.
# Writes screenshots, logcat and smoke-report.txt into ./smoke-out
set -u
APK="$1"; PKG=ir.shahanchess.game; OUT=smoke-out; mkdir -p "$OUT"; REP="$OUT/smoke-report.txt"; : > "$REP"
UI="python3 tools/ui.py"
shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
ok()   { echo "PASS  $1" | tee -a "$REP"; }
bad()  { echo "FAIL  $1" | tee -a "$REP"; }
check(){ if "$@" >/dev/null 2>&1; then ok "$DESC"; else bad "$DESC"; fi; }
step() { DESC="$1"; shift; if "$@" >/dev/null 2>&1; then ok "$DESC"; else bad "$DESC"; fi; }

adb logcat -c
adb install -r "$APK" >/dev/null 2>&1 && ok "install" || { bad "install"; exit 0; }
adb shell am start -n $PKG/com.royalchess.app.MainActivity >/dev/null; sleep 4; shot 01_menu
step "main menu shows 'بازی جدید'" $UI has "بازی جدید"
$UI tap "بازی جدید"; sleep 2; shot 02_new_game
step "new game screen shows 'شروع بازی'" $UI has "شروع بازی"
$UI tap "شروع بازی"; sleep 3; shot 03_game
step "game screen shows the board" $UI board
step "game screen says it is the player's turn" $UI has "نوبت شماست"
step "move e2-e4 by two taps" bash -c "$UI cell 4 2 && sleep 0.5 && $UI cell 4 4"
sleep 1; shot 04_after_my_move
sleep 5; shot 05_after_computer_reply
step "turn returns to the player after the computer move" $UI has "نوبت شماست"
step "drag d2-d4" $UI drag 3 2 3 4
sleep 6; shot 06_after_drag
step "turn returns to the player after the second computer move" $UI has "نوبت شماست"
$UI tap "تاریخچه"; sleep 1; shot 07_history
step "history dialog opens with a move list" $UI has "پیاده"
$UI tap "بستن"; sleep 1
$UI tap "برگشت"; sleep 2; shot 08_after_undo
step "still playable after undo" $UI has "نوبت شماست"
$UI tap "منو"; sleep 1; shot 09_menu_dialog
step "in-game menu opens" $UI has "بازگشت به منوی اصلی"
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell am force-stop $PKG; sleep 1
adb shell am start -n $PKG/com.royalchess.app.MainActivity >/dev/null; sleep 3; shot 10_menu_after_kill
step "'ادامه بازی' is offered after the app was killed" $UI has "ادامه بازی"
$UI tap "ادامه بازی"; sleep 3; shot 11_continued
step "continued game shows the board" $UI board
step "game still shows the player's turn after continue" $UI has "نوبت شماست"
adb shell input keyevent KEYCODE_HOME; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 2; shot 12_resumed

adb logcat -d > "$OUT/logcat.txt"
if grep -E "FATAL EXCEPTION|AndroidRuntime.*$PKG|Process: $PKG" "$OUT/logcat.txt" >/dev/null; then bad "no crash in logcat"; grep -A12 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -40 | tee -a "$REP"; else ok "no crash in logcat"; fi
echo "---"; cat "$REP"
