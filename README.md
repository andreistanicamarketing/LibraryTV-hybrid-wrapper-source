# Library TV — modalità ibrida

Questa variante mantiene il catalogo locale JSON/M3U e aggiunge una schermata iniziale con:
- **Apri sito web**: apre nella WebView l'indirizzo HTTPS configurato.
- **Apri libreria video**: apre il catalogo JSON/M3U già presente.
- **Configura indirizzo del sito**: salva l'indirizzo HTTPS nelle preferenze locali della Fire TV.

## WebView
- JavaScript e DOM storage abilitati per compatibilità con applicazioni web moderne.
- Cookie abilitati, inclusi cookie di terze parti per sessioni/player incorporati.
- Riproduzione media senza richiedere un ulteriore gesto, ove consentito dal sito e da WebView.
- Fullscreen gestito tramite WebChromeClient.
- Tasto Back: esce dal fullscreen, torna alla pagina precedente oppure chiude la schermata.
- Sono consentiti URL HTTP(S) nella navigazione interna; l'indirizzo iniziale deve essere HTTPS.
- Non è esposto alcun bridge JavaScript verso il codice nativo.

Usare la WebView soltanto con siti che si è autorizzati a incorporare e utilizzare. La compatibilità di player e codec dipende dalla versione Android System WebView installata sulla Fire TV e dal dispositivo.

## Catalogo nativo
La schermata catalogo esistente è stata spostata in `CatalogActivity.java`; parser JSON/M3U, ricerca, preferiti, video manuali e `PlayerActivity` sono mantenuti.

## Build
Aprire il progetto in Android Studio e attendere la sincronizzazione Gradle. Il progetto originale non includeva Gradle Wrapper (`gradlew`), quindi la build va eseguita tramite Android Studio o aggiungendo un wrapper compatibile con la versione Gradle del progetto.
