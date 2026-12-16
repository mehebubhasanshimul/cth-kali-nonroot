# CTH Kali Non-Root — Android

Kotlin WebView app, bundled assets, native root/WiFi/Bluetooth/device/Termux bridge.
v1.1.0: rooted-user features — root status card, `su` permission request, allowlist-only
root diagnostic shell (id/getprop/ip addr/iw/nhsystem check/magisk -v/uname/df/free),
honest WiFi monitor capability check via `iw list`, NetHunter Full vs Rootless guide.
Non-root phones keep working; root buttons stay locked with explanation.
No arbitrary commands, no data exfiltration, app never roots the phone itself.
Build: GitHub Actions (docs/github-actions-build.yml paste to .github/workflows/build.yml) or Android Studio.
Honest limits: no monitor mode/injection/BadUSB without root+NetHunter kernel; NetHunter Rootless = proot container, not VM.
MEHEBUB HASAN SHIMUL · CYBER TEAM HELP
