# Lavorare su TgFM

TgFM è un file manager Android per gli allegati di canali e gruppi Telegram. Privilegia modifiche locali, verificabili e proporzionate a un problema concreto.

## All’inizio di un incarico

1. Controlla repository, branch e modifiche locali con `git remote -v` e `git status -sb`. Usa il branch richiesto e conserva il lavoro già presente. Un nuovo workspace può avere un percorso diverso.
2. Leggi la [knowledge base](KNOWLEDGE_BASE.md) per le decisioni di progetto e i punti di ingresso nel codice. Le guide per gli utenti sono il [README italiano](README_IT.md) e il [README inglese](README.md). La [specifica funzionale](docs/SPECIFICATION.md) descrive i flussi di base. Per la cache per preferito, le chiavi degli allegati salvati e le collisioni FTP, la knowledge base rimanda ai comportamenti della versione corrente. Se trovi una divergenza, verifica il percorso eseguito dall’app e la decisione di prodotto prima di proporre modifiche.
3. Segui la richiesta corrente. In un audit distingui difetti riproducibili, rischi concreti e scelte intenzionali. Segui il flusso dal comando dell’utente al risultato. Per esempio, una prova della cache deve esercitare anche il cambio canale automatico. Distingui le prove su dispositivo da quelle simulate e dalle verifiche sul codice. Per modifiche soltanto documentali verifica comandi, riferimenti e link nel checkout.

## Modifiche e consegna

- **Per questo progetto l’utente richiede la propria autorizzazione esplicita prima di scrivere su GitHub.** In caso di dubbio, chiedi prima di push, merge remoto, apertura di una PR, eliminazione di branch o pubblicazione. Un permesso limitato all’APK autorizza solo la pubblicazione concordata. Se l’utente ha già autorizzato chiaramente operazione e destinazione nell’incarico corrente, procedi.
- Mantieni i commit entro l’ambito concordato. Quando l’utente chiede una revisione prima del commit, lascia le modifiche nel workspace. Specifica nella consegna quali file sono locali e quali modifiche sono state pubblicate.
- Mantieni allineate le stringhe inglesi e italiane, incluse quelle di accessibilità. Se cambia il comportamento documentato, aggiorna entrambe le guide nelle rispettive lingue. Le nuove note di versione vanno **in fondo** alle note esistenti. I README indirizzano alla pagina GitHub Releases.
- Quando cambia una decisione di progetto, sostituisci l’indicazione superata nella knowledge base. Conserva qui le istruzioni di lavoro e nella knowledge base i fatti tecnici utili alla prossima modifica.
