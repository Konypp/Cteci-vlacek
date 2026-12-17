# Čtecí vláček

Android aplikace na procvičování čtení v češtině pro děti: skládání slov ze slabik na vagonech,
obrázky, věty, krátké příběhy, garáž s vláčky a odznaky. Funguje úplně offline.

## Instalace do telefonu

1. V telefonu otevři **[poslední verzi APK](https://github.com/Konypp/Cteci-vlacek/releases/latest/download/CteciVlacek.apk)**.
2. Android se zeptá, jestli povolit instalaci z prohlížeče. Povol to (jen jednou).
3. Nainstaluj. Aplikace se objeví jako **Čtecí vláček** s ikonou lokomotivy.

## Aktualizace

Po spuštění se aplikace podívá na poslední Release. Když je novější, nabídne ji, stáhne a otevře instalaci.
Poprvé je potřeba v Androidu povolit „Instalovat neznámé aplikace“ pro Čtecí vláček, potom stačí potvrdit Instalovat.

## Jak je to postavené

- Celá hra je jedna webová stránka: `app/src/main/assets/www/index.html`.
  Písma (Andika, Baloo 2, licence OFL) jsou přibalená v `www/fonts/`, takže není potřeba internet.
- `MainActivity.java` ji zobrazí ve WebView přes `WebViewAssetLoader`, aby fungoval `localStorage`.
- GitHub Actions (`.github/workflows/android.yml`) při každém pushi sestaví `CteciVlacek.apk`.
  Z větve `main` ho rovnou vydá jako novou Release.

## Podpis a aktualizace

Aby šla nová verze nainstalovat přes starou (a zůstal pokrok), musí být každá APK podepsaná stejným klíčem.
Ten se nastaví v *Settings → Secrets and variables → Actions* jako čtyři secrets:
`SIGNING_KEYSTORE_B64` (keystore v base64), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.
Bez nich se APK podepíše ladicím klíčem, který se při každém sestavení liší.

## Úprava hry

Uprav `app/src/main/assets/www/index.html` a pushni do `main`. Za pár minut je nová APK v Releases.
Odkaz na Google Fonts v souboru nahraď `fonts/fonts.css`.

## Hlas

Zadání pro předškoláka jsou předem nahraná v `www/zvuk/` (model XTTS-v2, hlas „Daisy Studious“, licence Coqui CPML jen pro nekomerční použití). Když nahrávka chybí, použije se hlas telefonu.
