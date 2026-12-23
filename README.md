# CTH KALI NON-ROOT

Kali NetHunter গাইড অ্যাপ — নন-রুট (Rootless) ও রুট, দুই ফোনের জন্যই — MEHEBUB HASAN SHIMUL · CYBER TEAM HELP

## v1.9.0 — পেজ বাগ ফিক্স, Kali blue থিম, Flipper Hub, কানেক্টেড ডিভাইস
- 🐛 **Settings/AI/Network পেজ না খোলার মূল কারণ ফিক্স:** Control পেজের `</div>` বন্ধ ছিল না, তাই Network/AI/Settings পেজ তিনটা Control পেজের ভিতরে আটকে ছিল — Control বন্ধ থাকলেই ওগুলো অদৃশ্য থাকত। এখন সব পেজ আলাদা sibling, সব খোলে।
- 🐛 আরও ফিক্স: সরানো `voiceStep` element-এ unguarded কোড script থামিয়ে দিত; `wifiTimer/wifiData` declare করা ছিল না (WiFi মিটার বাটনে error); PAGE_NAMES-এ পুরনো `learn` নামের বদলে `ai`; native callback-গুলোতে null-guard; `appVersion` পুরনো 1.7.0 থেকে ঠিক করা।
- 🎨 **Kali blue + green dragon থিম:** গভীর নীল ব্যাকগ্রাউন্ড, Kali blue accent, সবুজ ড্রাগন accent — NetHunter-ধাঁচের পেশাদার লুক, নিজস্ব ডিজাইন (অফিসিয়াল অ্যাসেট কপি নয়)।
- 🐬 **Flipper Hub পেজ (নিজস্ব ডিজাইন, Flipper Zero-এর কপি নয়):** NFC অবস্থা + নিজের ট্যাগ পড়া (UID/NDEF, NfcAdapter reader mode), IR blaster যাচাই (ConsumerIrManager), BLE স্ক্যান ৮ সেকেন্ড (নিজের ডিভাইস, নাম/RSSI), USB/OTG ডিভাইস তালিকা (UsbManager, VID/PID), GPIO/125kHz RFID/Sub-GHz সৎ সীমা — ফোনে নেই, বাইরের হার্ডওয়্যার লাগবে। অন্যের কার্ড ক্লোন/BadUSB আক্রমণ নেই।
- 🔗 **কানেক্টেড ডিভাইস (Network পেজ):** WiFi নেটওয়ার্ক, Bluetooth paired তালিকা, USB/OTG, NFC/IR অবস্থা এক জায়গায়।
- 🛡️ **সিকিউরিটি স্কোর /100 (আসল যাচাই):** PIN লক, বায়োমেট্রিক, WiFi WPA2/WPA3, Bluetooth, Developer Options, অজানা ইনস্টল অনুমতি, সিকিউরিটি প্যাচ, root অবস্থা। পোর্ট/DNS/WHOIS/নেটওয়ার্ক স্ক্যান/অ্যাপ স্ক্যান আগের মতোই।
- ✅ টেস্ট: headless Chromium 412px-এ ৮ পেজের screenshot, mock native bridge দিয়ে ২৫২ বাটন ক্লিক — 0 JS exception; ব্রাউজার fallback-এ ২৫০ বাটন — 0 exception। আসল ফোনে NFC/IR/BLE হার্ডওয়্যার টেস্ট বাকি (ফোনে থাকলে তবেই চলবে)।

## v1.8.0 — সবুজ neon dragon theme, SVG icons, Local AI

- Dark green + neon green dragon/shield/hacker logo ও theme, নীল accent; adaptive icon একই রঙে।
- Learn/course/quiz/voice-guide পেজ ও লেখা সরানো — শুধু working tools।
- সব emoji সরিয়ে inline SVG future icons; টুলে letter-mark আইকন।
- নতুন AI পেজ: অফলাইন লোকাল সহকারী (কমান্ড/টুল/সমস্যা), কপি ও Termux-এ চালাও বাটন; ঐচ্ছিক Termux Ollama ছোট মডেল।
- সরাসরি Termux RUN_COMMAND, টার্মিনাল, ফোন কন্ট্রোল, নেটওয়ার্ক, সেটিংস, ইন-অ্যাপ আপডেট আগের মতোই।

## v1.7.0 — লকড সাইজ, সরাসরি Termux রান, ফোন কন্ট্রোল, কানেক্টেড হাব
- 📐 **সাইজ লক:** viewport `maximum-scale=1, user-scalable=no`, WebView zoom বন্ধ, pinch/double-tap জুম বন্ধ, ফন্ট/ডেনসিটি সাইজ বদলের অপশন সরানো — লেআউট ছোট/বড় হবে না, পুরো ফোনের প্রস্থ জুড়ে থাকবে।
- 🗑️ Tools পেজ থেকে পাসওয়ার্ড শক্তি/জেনারেটর, হ্যাশ, AES ও ফাইল-হ্যাশ টুল সরানো হয়েছে।
- ▶️ **সরাসরি Termux রান:** টুল ক্যাটালগ, কমান্ড লাইব্রেরি, ইনস্টল ধাপ ও টুল ইনস্টলারে "Termux-এ চালাও" বাটন (RUN_COMMAND intent; একবার `allow-external-apps=true` সেটআপ লাগে, না হলে কমান্ড কপি fallback)।
- 📱 **ফোন কন্ট্রোল পেজ (শুধু নিজের ফোন, চোখের সামনে, অনুমতিতে):** ইনস্টল করা অ্যাপের তালিকা/সার্চ/খোলা, WiFi/Bluetooth/Airplane/DND/Battery/Storage/App Manager/Brightness/Sound/Location সেটিংস প্যানেল, ভলিউম বাড়ানো/কমানো/mute, ফ্ল্যাশলাইট অন/অফ। Reboot/Power Off শুধু রুট থাকলে (Magisk অনুমতি), রুট না থাকলে সৎভাবে জানায়।
- 🔗 **কানেক্টেড অ্যাপস হাব:** Termux, NetHunter KeX, NetHunter, Magisk, Shizuku, Bugjaeger — ইনস্টল অবস্থা চেক, ইনস্টল থাকলে সরাসরি খোলা, না থাকলে অফিসিয়াল ডাউনলোড পেজ।

## v1.6.1 — সাইজ ফিক্স
- 📐 WebView wide viewport চালু + CSS full-width: কন্টেন্ট বাম দিকে চেপে থাকবে না, পুরো ফোনের প্রস্থ জুড়ে থাকবে।

## v1.6.0 — Fullscreen অ্যাপ, টার্মিনাল+, ফোন টুলস
- 📱 Fullscreen immersive (system bar লুকানো, swipe-এ দেখা যায়), portrait lock, splash screen — ওয়েবসাইটের মতো নয়, পুরো মোবাইল অ্যাপের মতো।
- ⌨️ টার্মিনাল উন্নত: Tab completion + সাজেশন চিপ, alias (ll/cls/ports/myip/batt), env/PS1, কমান্ড চিপ, বাংলা error hint, root su টগল, Termux/nethunter ও bootkali পথ।
- 📱 পুরো ডিভাইস তথ্য (CPU/RAM/storage/display/sensors/camera/battery), 🌐 Local/Public IP, Gateway/DNS, 🚀 স্পিড টেস্ট।
- 🔓 গোপন সেটিংস: Developer Options/About/Battery Optimization/Autostart (MIUI)/Security/Accessibility সরাসরি খোলা, গোপন কোড কপি+ডায়ালার, Engineer Mode ও Super Permission (Magisk/Shizuku/ADB) গাইড — শুধু নিজের ফোন, সতর্কতাসহ।
- ⚡ ফোন ফাস্ট: নিজের অ্যাপ ক্যাশ পরিষ্কার, স্টোরেজ বিশ্লেষণ, RAM অবস্থা — ভুয়া booster দাবি নেই; আসল মেথড (animation scale, autostart, debloat সতর্কতা) গাইড।
- 🛡️ ভাইরাস/সন্দেহজনক অ্যাপ স্ক্যান: ইনস্টল করা অ্যাপের অনুমতি ও ইনস্টল উৎস যাচাই — ভাইরাস নিশ্চিত/মোছার ভুয়া দাবি নেই, Play Protect গাইড।
- ✨ অ্যানিমেশন সবসময় অটো চলবে (অন/অফ বাটন সরানো হয়েছে)।
- 🔄 **ইন-অ্যাপ আপডেট:** GitHub রিলিজ চেক → নতুন সংস্করণ থাকলে অ্যাপের ভিতরেই APK ডাউনলোড (progress %) → ইনস্টলার খোলে। প্রথমবার 'Install unknown apps' অনুমতি লাগবে (সেটিংস পেজ সরাসরি খোলে)। শুধু অফিসিয়াল রিলিজ APK।

## v1.5.0 — আসল টার্মিনাল, আলাদা পেজ, লক, NetHunter-ধাঁচের ডিজাইন
- ⌨️ **আসল ইন-অ্যাপ টার্মিনাল (Android):** persistent Android `sh` shell; রুটেড ফোনে টগল দিয়ে `su` shell। আউটপুট streaming, ইতিহাস (⬆️/⬇️), clear, copy, stop, `cd`/`pwd` অবস্থা ও exit code। ধ্বংসাত্মক কমান্ডে নিশ্চিতকরণ; পাসওয়ার্ড/কুকি/কীস্টোর/অ্যাকাউন্ট ডেটা পড়ার কমান্ড ব্লক।
- সৎ সীমা: Android shell সীমিত। Kali কমান্ডের জন্য Termux-এ NetHunter Rootless (`nethunter`) অথবা Full NetHunter থাকলে root shell-এ `bootkali` লাগবে। ব্রাউজারে আসল shell চলে না।
- 🧭 **আলাদা পেজ:** Home, Tools, Terminal, Network, Learn, Settings — উপরে ট্যাব বার ও নিচে bottom navigation; এক লম্বা পেজ নয়।
- 🔒 **অ্যাপ লক:** ৪–৮ সংখ্যার PIN set/change/remove, salt-সহ SHA-256 হ্যাশ (Android private storage), বায়োমেট্রিক আনলক (সাপোর্ট/সেটআপ থাকলে), ১/৫/১৫/৩০ মিনিট auto-lock।
- 🎨 নিজস্ব কালো-ক্রিমসন NetHunter-ধাঁচের পেশাদার ডিজাইন (অফিসিয়াল অ্যাসেট কপি নয়); থিম, নিজের accent রঙ, অ্যানিমেশন, ফন্ট ও density customize।
- 📶🔵 WiFi/Bluetooth আইকন স্ট্যাটাস কার্ড (Home ও Network), root/battery স্ট্যাটাস।
- 🐉 NetHunter ফিচার সেকশন: Rootless, Full/root, KeX, টুল ক্যাটাগরি ও wireless সীমা।
- 🎨 প্রফেশনাল লোগো: shield + ড্রাগন ডানা + হুডেড হ্যাকার + terminal prompt (Android adaptive vector + অ্যাপের ভিতরে অ্যানিমেটেড SVG)। হোমে live hacker cartoon: টাইপিং হ্যাকার, ল্যাপটপ কোড, Tux, ড্রাগন, ম্যাট্রিক্স, গ্লিচ ও লাইভ টার্মিনাল; পারফরম্যান্সের জন্য অ্যানিমেশন অন/অফ টগল।
- “100% powerful” দাবি করা হয়নি: monitor mode/injection/BadUSB উপযুক্ত root + NetHunter kernel ছাড়া হবে না।

## v1.4.0 — PREMIUM ফিচার
- 🛡️ সিকিউরিটি স্কোর /100 (চেকলিস্ট+কোর্স থেকে, অফলাইন হিসাব)
- 📶 WiFi সিগন্যাল মিটার লাইভ গ্রাফ (Android native dBm; ব্রাউজারে সৎভাবে অনুপলব্ধ)
- 🔳 QR বানানো (অনলাইন সার্ভিস, গোপন তথ্য নয়) + স্ক্যান গাইড/ফিশিং সতর্কতা
- 📁 ফাইল SHA-256 হ্যাশ যাচাই (অফিসিয়াল হ্যাশের সাথে মেলানো, আপলোড হয় না)
- 🎓 Linux কুইজ: ১২ প্রশ্ন, পয়েন্ট/লেভেল সেভ থাকে
- 📚 বাংলা সাইবার কোর্স: ৪ মডিউল + অগ্রগতি চেকলিস্ট
- 📴 অফলাইন: Android অ্যাপ পুরো অফলাইন; ওয়েবে PWA Service Worker ক্যাশ (`sw.js`/`manifest.json`)
- 🧩 হোম স্ক্রিন উইজেট (Android AppWidget: ব্যাটারি % + ট্যাপে অ্যাপ)
- ✨ প্রিমিয়াম ডিজাইন পলিশ (গ্র্যাডিয়েন্ট কার্ড/টাইটেল)

## v1.3.0 — PRO ফিচার (সবগুলা)
- ⌨️ Termux সংযোগ: অ্যাপ থেকে RUN_COMMAND intent দিয়ে সরাসরি কমান্ড পাঠানো (একবার `allow-external-apps=true` সেটআপ, গাইড অ্যাপেই); না হলে কমান্ড কপি fallback
- 📦 Kali টুল ইনস্টলার: nmap/whois/dig/curl/openssl/python3/git/net-tools/traceroute/sqlmap/john/hashcat — এক ট্যাপে কপি বা Termux-এ চালাও
- 📡 নিজের WiFi স্ক্যান (Android native): ping sweep + hostname + ARP MAC (যদি পাওয়া যায়); নিজের নেটওয়ার্ক নিশ্চিতকরণ বাধ্যতামূলক
- 🔌 পোর্ট চেক (নিজের হোস্ট, socket), 🌐 DNS (native + ব্রাউজারে DoH), 🔎 WHOIS (port 43 socket, IANA refer অনুসরণ)
- 🔑 পাসওয়ার্ড জেনারেটর, 🧮 MD5/SHA-1/SHA-256/SHA-512, 🔐 AES-256-GCM এনক্রিপ্ট/ডিক্রিপ্ট (PBKDF2, অফলাইন), Base64/Hex
- 🖥️ KeX শর্টকাট: NetHunter KeX অ্যাপ খোলা + সার্ভার চালু/বন্ধ + localhost:5901 গাইড
- 🔊 বাংলা ভয়েস গাইড: ধাপে ধাপে speechSynthesis bn-BD (ফোনে বাংলা ভয়েস থাকলে)
- 🔄 আপডেট চেক: GitHub রিলিজের সাথে semver তুলনা, দিনে একবার অটো-চেক + নতুন থাকলে জানানো

## v1.2.0 — অ্যানিমেশন, সেটিংস, পাওয়ার, সাইবার সিকিউরিটি
- Linux অ্যানিমেটেড ব্যাকগ্রাউন্ড: টার্মিনাল বুট টেক্সট টাইপিং, ম্যাট্রিক্স/কোড রেইন, পেঙ্গুইন (Tux) ও ড্রাগন কার্টুন অ্যানিমেশন, গ্লিচ/নিয়ন টাইটেল। ট্যাব/অ্যাপ লুকালে নিজে থামে, reduced-motion সম্মান করে, ধীর ফোনে ঘনত্ব নিজে কম থাকে
- ⚙️ সেটিংস: থিম রঙ (৬টা), অ্যানিমেশন অন/অফ + ঘনত্ব, ভাষা বাংলা/English, ফন্ট সাইজ, বাটন ক্লিক শব্দ, অগ্রগতি/সেটিংস রিসেট — সব localStorage-এ সেভ
- 🔋 পাওয়ার তথ্য: Android অ্যাপে BatteryManager দিয়ে আসল চার্জ %, চার্জিং, তাপমাত্রা, ভোল্টেজ, ব্যাটারি হেলথ; ব্রাউজারে শুধু চার্জ %/চার্জিং (যদি সাপোর্ট থাকে), বাকিটা সৎভাবে "পাওয়া যায় না"
- 🛡️ সাইবার সিকিউরিটি (defensive): পাসওয়ার্ড, 2FA, ফিশিং, নিজের WiFi সুরক্ষা পাঠ + নিজের ডিভাইস চেকলিস্ট + বাংলাদেশে অফিসিয়াল রিপোর্ট চ্যানেল (CIRT, ৯৯৯, ৩৩৩, CID Cyber Police)
- 👨‍💻 ডেভেলপার অপশন: MEHEBUB HASAN SHIMUL · CYBER TEAM HELP, সংস্করণ v1.2.0, GitHub/Portfolio/BD Tools লিংক, GitHub রিলিজ দিয়ে আপডেট চেক (রিলিজ/ইন্টারনেট না থাকলে সৎভাবে জানায়)

## রুট ফিচার (v1.1.0, Android অ্যাপে)
- Root স্ট্যাটাস কার্ড: su/Magisk আছে কিনা চেক; রুট না থাকলে Root বাটন লক + ব্যাখ্যা, বাকি সব Non-Root মোডে চলে
- Root অনুমতি চাওয়া (`su -c id`, Magisk পপআপে Grant)
- Root shell bridge: শুধু নির্দিষ্ট allowlist ডায়াগনস্টিক কমান্ড — `id`, `getprop` (মডেল/ভার্সন), `ip addr`, `iw dev`/modes, `/data/local/nhsystem` chroot আছে কিনা, `magisk -v`, `uname -a`, `df`, `free`। ইচ্ছামতো কমান্ড চলে না, কোনো তথ্য কোথাও পাঠানো হয় না
- WiFi monitor capability check: `iw list`-এ monitor mode আছে কিনা সৎভাবে জানায়; কার্নেলে না থাকলে জোর করে চালু করে না
- NetHunter Full (রুট) বনাম Rootless তুলনা + chroot/KeX কমান্ড (`su -c bootkali`)

## কী আছে
- ধাপে ধাপে Termux-এ Kali NetHunter Rootless ইনস্টল (কমান্ড কপি বাটন)
- স্টোরেজ/RAM চেকলিস্ট (localStorage-এ অগ্রগতি সেভ)
- KeX ডেস্কটপ চালু/বন্ধ/পাসওয়ার্ড কমান্ড
- টুল ক্যাটালগ: nmap (নিজের নেটওয়ার্ক), whois, dig, curl, openssl, hash — শুধু defensive/অনুমতিপ্রাপ্ত ব্যবহার
- কমান্ড লাইব্রেরি সার্চ/কপি, আসল Android টার্মিনাল + প্র্যাকটিস সিমুলেটর
- অফলাইন পাসওয়ার্ড শক্তি + SHA হ্যাশ টুল
- সমস্যা সমাধান, সৎ সীমা, আইনি সতর্কতা
- বাংলা/English টগল, মোবাইল-ফার্স্ট

## সৎ সীমা
রুট/বিশেষ কার্নেল ছাড়া WiFi monitor mode, packet injection, BadUSB চলবে না। বাইরের WiFi অ্যাডাপ্টারেও মনিটর মোড হবে না ফোনে।

## চালানো
`index.html` ব্রাউজারে খুললেই চলবে (এক ফাইল, অফলাইন UI)।

## পরের ধাপ (Mehebub-এর কাজ)
রিপো: https://github.com/mehebubhasanshimul/cth-kali-nonroot

## Android APK
`android/`-এ Kotlin অ্যাপ আছে। GitHub রিপো `cth-kali-nonroot` তৈরি হলে সব পুশ হবে।
APK বিল্ডের জন্য: রিপোতে `.github/workflows/build.yml` ফাইল বানিয়ে `docs/github-actions-build.yml`-এর লেখা পেস্ট করো → Actions নিজে APK বানিয়ে Release দেবে।


## v2.0.0
Stryker-style dark cards/blue accents (original CTH branding), hamburger drawer, Settings sections (Engine/WiFi/Local Network/Privacy/System), VM page with resources/auto-tune/benchmark/experiments (applies via Termux/QEMU command), About card, hide-MAC toggle, debug log viewer. Authorized own-network tools only; no deauth/WPS cracking/credential theft/exploitation.

## v2.1.0 Android Flashing Tool
- Dashboard tab ⚡ Flashing: USB Host API (OTG enumeration/permission), Shizuku API 13.1.5 (status/permission), adb/fastboot binary check + allowlisted execution with live console.
- Brand profiles: Xiaomi/Redmi/POCO, Realme, OPPO, Nothing, OnePlus, AOSP. ROM sideload, boot/init_boot root helper, GSI/vbmeta/format, Xiaomi ARB info, normal EDL reboot command, .sh/.bat script parser.
- Safety: own device + officially unlocked bootloader + backup + correct codename + type FLASH. No unlock/ARB/EDL/auth bypass.
- Structure: `android/app/src/main/java/com/cyberteamhelp/kalinonroot/FlashEngine.kt`, `MainActivity.kt` bridge, `assets/index.html` UI, `res/xml/usb_device_filter.xml`.
- Dependencies: Material 1.12.0, Shizuku api/provider 13.1.5. Manifest: usb.host feature, storage (legacy), Shizuku provider.
- Termux: `pkg install android-tools` for adb/fastboot; Android sandbox may block cross-app binary execution — command copy fallback included.


## v2.1.1 — আপডেট পপআপ + uninstall ছাড়া আপডেট

- নতুন রিলিজ থাকলেই অ্যাপ খুললে আপডেট পপআপ (সর্বশেষ সংস্করণে পপআপ আসবে না), ডাউনলোড progress সহ, FileProvider দিয়ে ইনস্টলার।
- Stable signing key (`android/app/debug.keystore.b64`) — প্রতি Actions বিল্ডে একই key, তাই v2.1.1 থেকে পরের আপডেট uninstall ছাড়াই ডেটা রেখে হবে।
- ⚠️ v2.1.0 বা আগের random-signed বিল্ড থেকে v2.1.1 লাগাতে একবার uninstall লাগতে পারে।
