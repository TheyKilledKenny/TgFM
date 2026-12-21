# TgFM | Knowledge base per lo sviluppo

## Stato del progetto

Il repository è `TheyKilledKenny/TgFM`. La release pubblicata è **v1.5.9**, con `applicationId` `it.tgfm` e `versionCode` 18. Il tag identifica i sorgenti rilasciati su `main`. `develop` è il ramo di integrazione e `develop-apk` ospita i pacchetti di test e il materiale per allegare gli APK alle release. Per il prossimo incarico controlla sempre branch e versione nel checkout. [Configurazione Android](app/build.gradle.kts) · [Release](https://github.com/TheyKilledKenny/TgFM/releases)

## Dove intervenire

I percorsi nella tabella partono dal [package Kotlin dell’app](app/src/main/java/it/tgfm).

| Area | Punti di ingresso |
|---|---|
| Interfaccia e operazioni | `ui/TgfmScreen.kt` invia i comandi Compose a `ui/AppViewModel.kt`. Il ViewModel espone `UiState` tramite `StateFlow`. `MainActivity.kt` gestisce selettore di cartelle, permessi e intent. |
| Sessione e cronologia | `telegram/TelegramClient.kt` gestisce la sessione TDLib. `telegram/TelegramReader.kt` pagina la cronologia e `telegram/AttachmentMapper.kt` ricava gli allegati dai messaggi. |
| Preferiti e regole | `data/Preferences.kt` conserva profili e regole in DataStore. Vedi `core/FilterEngine.kt` per la classificazione, `core/FilterEditing.kt` per i nomi e `core/PreviousMessageCovers.kt` per le copertine. |
| Periodi e cache | `core/PostPeriod.kt`, `core/HistoryRange.kt`, `data/AttachmentCache.kt`. Nel ViewModel, seguire `loadPreview` per il cambio canale o periodo e `readPeriod` per Leggi e Aggiorna da Telegram. |
| File e condivisione | `data/WorkFolder.kt` e `data/Storage.kt` per cartella e indice. `data/ShareIntents.kt`, `data/WorkFileProvider.kt` e `data/ArchiveProvider.kt` per gli URI Android. |
| FTP e archivi | `data/FtpUploader.kt`, `core/GrowingFileReader.kt`, `core/ArchiveNames.kt` e `data/ArchiveReader.kt`. Nel ViewModel, seguire `uploadFtp` e `archiveTransfer` per scelta dei file, avanzamento e cancellazione locale. |

## Sessione e ciclo di vita Android

- Il modulo `app` usa Kotlin e Jetpack Compose. L’accesso a Telegram usa un account personale tramite TDLib/JSONJava. La build ricava `TGFM_API_ID` e `TGFM_API_HASH` dall’ambiente o da `local.properties` e li include nell’APK. TDLib usa sempre questa coppia. `data/CredentialVault.kt` protegge la chiave locale del database TDLib e le impostazioni FTP con AES-GCM e Android Keystore. Il database di sessione si trova nello spazio privato dell’app.
- La schermata **Selezione** richiede una sessione autorizzata e permette di scegliere il canale nella stessa sezione. Una riconnessione temporanea consente di continuare a consultare la lista disponibile. Per questo comportamento verificare `core/Navigation.kt` e `AppViewModel.onForeground` al rientro nell’app.
- TDLib richiede un percorso locale reale. Il selettore di cartelle accetta il provider dello storage esterno e `WorkFolder` convalida la sottocartella sul volume. Da Android 11 serve l’accesso a tutti i file. Su Android 8–10 serve il permesso di scrittura. Al rientro dalle impostazioni `MainActivity` ricontrolla l’accesso tramite il ViewModel. Cambiare cartella riapre TDLib e lascia i file nella cartella precedente.
- I trasferimenti sono coroutine del ViewModel. Durante un trasferimento `TransferService.kt` avvia un servizio in primo piano di tipo `dataSync`. Toccare la notifica apre l’app per seguire o annullare l’operazione. Da Android 13, se manca il permesso per le notifiche, `MainActivity` lo richiede e avvia comunque l’operazione. Il servizio usa `START_NOT_STICKY`. La ripresa pagina per pagina riguarda la lettura dei metadati. [Manifest](app/src/main/AndroidManifest.xml)

## Tre insiemi di dati con vite diverse

| Dati | Dove e come vengono usati |
|---|---|
| Elenco degli allegati | Database SQLite privato distinto per **account Telegram e ID chat**. Contiene metadati, intervalli letti e avanzamento. La selezione manuale delle righe è temporanea. |
| File temporanei dei trasferimenti | TDLib scrive in `.tgfm-cache/tdlib` nella cartella di lavoro. **Svuota cache temporanea** agisce su questi dati. |
| File completi dell’utente | Cartella di lavoro configurabile, predefinita `Download/TgFM`. Download elenca i file regolari visibili anche se aggiunti dall’utente. L’indice privato conserva i metadati conosciuti da TgFM. |

L’utente può modificare, eliminare o sostituire i file della cartella di lavoro. Lo svuotamento esplicito deve comprendere tutti i file dell’elenco, qualunque sia l’origine. In Download questo si ottiene selezionando tutti i file e confermando l’eliminazione. La pulizia automatica agisce sui Temporanei prima del trasferimento. In Download si può agire su Salvati o Temporanei.

Per condividere si usano i normali URI Android con permesso di lettura. È accettato che l’utente sostituisca un file tra download e condivisione o invio FTP. Hash del contenuto, inode e tracciamento dell’identità locale sono fuori ambito. I provider concedono accesso in lettura al file locale o alla voce di archivio richiesta. Per la condivisione multipla, `ShareIntents` include gli URI in `EXTRA_STREAM` e `ClipData`.

## Lettura, cache e filtri

- **Memorizza elenco allegati** è disattivato per impostazione iniziale. A opzione spenta, Leggi interroga Telegram per il periodo scelto e conserva la copertura già memorizzata. L’ultimo periodo letto è registrato separatamente dalla copertura SQLite e può cambiare anche a opzione spenta. La riattivazione riutilizza la cache.
- A cache attiva, tornando a un preferito si ripristina l’ultimo periodo letto se disponibile. Cambiare canale o periodo mostra i risultati locali prima di premere **Leggi**. Leggi mantiene la lista visibile e completa i soli intervalli mancanti. Per un periodo che include oggi controlla anche i post successivi all’ultima lettura, nel fuso del dispositivo.
- Ogni pagina salva in una transazione messaggi e intervallo esaminato, anche quando è priva di allegati. Gli estremi sono coppie ordinate di data e ID messaggio, con inizio incluso e fine esclusa. Due messaggi nello stesso secondo possono cadere su pagine diverse. Intervalli separati lasciano una porzione da leggere.
- **Aggiorna da Telegram** rilegge il periodo scelto per recepire post modificati o eliminati. In caso di interruzione si conservano le porzioni ancora da verificare. **Svuota cache** nel profilo e la rimozione del preferito eliminano i dati di quel preferito per quell’account. La pulizia è disponibile anche a opzione spenta quando esistono dati da eliminare. Rimuovere un preferito elimina anche le sue regole, con una conferma se presenti. I file scaricati restano disponibili.
- I metadati precedono l’applicazione di filtri, copertine e raggruppamento dei volumi. Una foto, uno sticker, un’animazione o un documento GIF/WebP con anteprima può fare da copertina solo se precede immediatamente nel periodo scelto un documento, un audio o un video idoneo. Anche un post di testo interrompe la consecutività. Per trasferire un allegato in cache, `withAttachment` prova prima a riusare il download locale, quando consentito. Se serve il file Telegram, `TelegramClient.resolveCached` rilegge chat e messaggio e identifica l’allegato tramite ID remoto univoco oppure posizione e metadati. Usa il file ID TDLib della sessione corrente. Le cancellazioni permanenti ricevute da TDLib aggiornano la cache attiva del preferito. Se la verifica per un trasferimento riconosce un messaggio mancante o un allegato sostituito, corregge la riga in cache e rimuove il vecchio allegato da «Riprova».
- Per gli intervalli che comprendono oggi il punto di ripresa distingue anche messaggi pubblicati nello stesso secondo. Un periodo passato interamente coperto è consultabile offline, anche se verificato senza allegati. Una lettura parziale resta distinta da quel risultato vuoto.
- Le regole appartengono al preferito. Si preselezionano le corrispondenze certe. Ricerca e vista filtrano le righe mostrate e conservano le scelte manuali sugli allegati nascosti. Preservare la compatibilità delle regole salvate, i punti interni ai nomi e le date numeriche con punti nel segnaposto `{data}`.

## Trasferimenti e collisioni

- `ParallelDownloads` limita a quattro i lavori simultanei. Il salvataggio riserva la destinazione e sposta il file completo dalla cache TDLib con `ATOMIC_MOVE` sullo stesso filesystem. I download completati passano in Temporanei. Salva sposta i file in Salvati, scegliendo nomi disponibili. Gli archivi hanno una gestione separata delle collisioni.
- Il download misura l’assenza di avanzamento. Un trasferimento che continua ad avanzare può durare oltre 30 minuti. Nello streaming, se TDLib indica byte disponibili prima di fornire un percorso locale, il lettore deve richiedere nuovamente lo stato e rispettare il prefisso leggibile.
- Un annullamento ricevuto prima dell’avvio della coroutine deve liberare `busy` senza avviare trasferimenti o pulizie. Il normale aggiornamento di Download interseca le selezioni con i percorsi ancora presenti. Il completamento di un salvataggio aggiunge il relativo percorso. Inizializzazione e cambio effettivo di cartella possono selezionare tutto.
- **Salva su FTP** richiede una destinazione configurata. Prima di `STOR`, anche per le voci di ZIP/RAR/7z, `remoteExists` prova `SIZE`, `MLST`, `NLST` e, se necessario, `LIST`. Un `550` da solo è ambiguo. Se il nome esiste si chiede **Sovrascrivi** o **Annulla**. Se la presenza resta indeterminata, l’operazione si ferma.
- FTP usa modalità passiva e binaria. FTPS usa TLS esplicito, controlla certificato e hostname e protegge il canale dati. Il test di connessione verifica login e accesso alla cartella. Il permesso di scrittura si verifica con l’upload.
- Dopo una sovrascrittura autorizzata, il vecchio contenuto remoto è sacrificabile e un errore può lasciare un file incompleto. Niente backup, versioning o rinomina automatica sul server. Per eliminare la copia locale occorrono il successo dell’operazione pertinente e la scelta dell’utente. Il completamento FTP richiede la risposta finale e, se disponibile, la verifica della dimensione.
- Una famiglia multivolume è elaborata una volta per operazione, anche se sono selezionate più parti. Per gli archivi locali il controllo di collisione usa il **nome effettivo normalizzato**. Se identifica un archivio diverso, si chiede un nuovo nome preservando estensione e numerazione. Un suffisso numerico fuori intervallo rende il nome inidoneo come volume. Il caso distinto dei due allegati Telegram omonimi nella stessa selezione resta fuori dall’ambito delle correzioni approvate per gli archivi.
- Per inviare i volumi originali si leggono i file. Per inviare il contenuto si leggono le singole voci in streaming, con Zip4j per ZIP e libarchive per gli altri formati supportati. Se fallisce un invio gestito da `archiveTransfer`, il ViewModel può proporre la cancellazione dei nomi remoti già toccati. Serve conferma e la cancellazione non ripristina il contenuto precedente. Rifiutare la sovrascrittura interrompe l’operazione senza proporre questa pulizia.

## Verifiche pratiche e distribuzione

- **Cache:** leggere un canale A, passare a B e tornare ad A. Verificare che gli allegati ricompaiano prima di premere Leggi sia con Oggi sia con Ultimi 7 giorni. Provare anche con l’opzione TDLib `my_id` inizialmente vuota. Per modifiche all’avanzamento, coprire giorni separati, annullamento e messaggi con lo stesso orario.
- **FTP e archivi:** per modifiche alle collisioni, distinguere directory vuota con `NLST 550`, destinazione presente, solo altri nomi e listing non interpretabile. Per il raggruppamento bastano casi mirati come `kit.part1.rar`, `kit.part2.rar` e `z.txt` nella stessa selezione. Per i nomi locali usare `edizione?.zip` con `edizione_.zip` già presente.
- Nel checkout sorgente non è versionata una suite in `app/src/test` o `app/src/androidTest`. Le riproduzioni sopra indicano risultati da controllare e vanno scelte in base alla modifica. Una build riuscita verifica la compilazione.
- Il progetto usa il wrapper Gradle 8.13, JDK 21 consigliato e bytecode JVM 17. SDK minimo 26, target 35, compilazione 36. Il modulo Android include la libreria TDLib per ARM64. Le build usuali sono `./gradlew :app:assembleDebug` e `./gradlew :app:assembleRelease`. Requisiti SDK, NDK e variabili di firma sono descritti nella [guida alla compilazione](README_IT.md#compilazione-dai-sorgenti).
- Gli APK pubblici e i rispettivi checksum sono allegati a GitHub Releases. Gli aggiornamenti Android devono mantenere una firma compatibile. La 1.5.9 pubblicata è una build **release**, firmata con lo stesso certificato dell’APK di test per consentire l’aggiornamento delle copie di test. La build release legge `TGFM_KEYSTORE`, `TGFM_STORE_PASSWORD`, `TGFM_KEY_ALIAS` e `TGFM_KEY_PASSWORD`. Con tutte assenti produce un APK senza firma, con configurazione parziale interrompe la build. Conservare keystore e credenziali fuori da Git. Per le autorizzazioni di pubblicazione seguire [AGENTS.md](AGENTS.md).
