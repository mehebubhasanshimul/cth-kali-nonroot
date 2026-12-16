# CTH KALI NON-ROOT

Kali NetHunter গাইড অ্যাপ — নন-রুট (Rootless) ও রুট, দুই ফোনের জন্যই — MEHEBUB HASAN SHIMUL · CYBER TEAM HELP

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
- কমান্ড লাইব্রেরি সার্চ/কপি, প্র্যাকটিস টার্মিনাল সিমুলেটর (আসল কমান্ড চলে না)
- অফলাইন পাসওয়ার্ড শক্তি + SHA হ্যাশ টুল
- সমস্যা সমাধান, সৎ সীমা, আইনি সতর্কতা
- বাংলা/English টগল, মোবাইল-ফার্স্ট

## সৎ সীমা
রুট/বিশেষ কার্নেল ছাড়া WiFi monitor mode, packet injection, BadUSB চলবে না। বাইরের WiFi অ্যাডাপ্টারেও মনিটর মোড হবে না ফোনে।

## চালানো
`index.html` ব্রাউজারে খুললেই চলবে (এক ফাইল, অফলাইন UI)।

## পরের ধাপ (Mehebub-এর কাজ)
GitHub-এ নতুন রিপো বানাও: **cth-kali-nonroot** — তারপর পুশ + Vercel লাইভ + Android APK workflow যোগ করা যাবে।

## Android APK
`android/`-এ Kotlin অ্যাপ আছে। GitHub রিপো `cth-kali-nonroot` তৈরি হলে সব পুশ হবে।
APK বিল্ডের জন্য: রিপোতে `.github/workflows/build.yml` ফাইল বানিয়ে `docs/github-actions-build.yml`-এর লেখা পেস্ট করো → Actions নিজে APK বানিয়ে Release দেবে।
