# CTH Kali Non-Root — Android

Kotlin WebView app, bundled assets, native root/WiFi/Bluetooth/device/Termux bridge.
v1.5.0: separate Home/Tools/Terminal/Network/Learn/Settings pages; real persistent Android sh terminal with optional su shell, streaming output/history/cd-pwd/stop; PIN lock (salted SHA-256 in private storage), BiometricPrompt unlock, auto-lock; WiFi/Bluetooth status cards; customizable crimson design. Destructive terminal commands need confirmation; credential-data reads are blocked. Android shell is limited—Kali commands need Termux NetHunter Rootless (`nethunter`) or Full NetHunter (`bootkali`).
v1.1.0: rooted-user features — root status card, `su` permission request, allowlist-only
root diagnostic shell (id/getprop/ip addr/iw/nhsystem check/magisk -v/uname/df/free),
honest WiFi monitor capability check via `iw list`, NetHunter Full vs Rootless guide.
Non-root phones keep working; root buttons stay locked with explanation.
Root diagnostics remain allowlist-only; the user-controlled terminal runs only on their own device, with destructive-command confirmation and credential-read blocking. No data exfiltration; app never roots the phone itself.
Build: GitHub Actions (docs/github-actions-build.yml paste to .github/workflows/build.yml) or Android Studio.
Honest limits: no monitor mode/injection/BadUSB without root+NetHunter kernel; NetHunter Rootless = proot container, not VM.
MEHEBUB HASAN SHIMUL · CYBER TEAM HELP
