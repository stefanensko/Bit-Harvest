# 🥕 Bit-Harvest

[![Version](https://img.shields.io/badge/version-1.2.4-1EE882?style=for-the-badge)](https://raw.githubusercontent.com/stefanensko/Bit-Harvest/apk-builds/version.json)
[![Platform](https://img.shields.io/badge/Android-API%2024%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://raw.githubusercontent.com/stefanensko/Bit-Harvest/apk-builds/BitHarvest-debug.apk)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose%20%2B%20OpenGL%20ES%202.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](#architettura-e-stack-tecnologico)

**Bit-Harvest** è un gioco incrementale sci-fi 3D per Android con **pianeti procedurali**, raccolta esplosiva a reazioni a catena, alberi di evoluzione a costellazione, boss planetari, eventi orbitali, ibridazione genetica e sistema di Prestigio con collasso gravitazionale.

> 📲 **Scarica l'ultima APK (`v1.2.4`)**: [BitHarvest-debug.apk](https://raw.githubusercontent.com/stefanensko/Bit-Harvest/apk-builds/BitHarvest-debug.apk)  
> 🔄 **Auto-Updater In-App**: una volta installata, l'app controlla automaticamente `version.json` all'avvio e scarica/installa gli aggiornamenti successivi mantenendo tutti i salvataggi e i progressi intatti.

---

## 🎮 Come si gioca (Core Loop)

1. **Ruota il pianeta in 3D** trascinando con **2 dita** e pizzica per fare zoom.
2. **Tieni premuto con 1 dito** sul terreno per sparare il laser estrattore: ogni carota mostra la propria **barretta HP individuale** e viene strappata fisicamente dal suolo con animazione di estrazione e zolle di terra 3D.
3. **Innesca Reazioni a Catena**: le carote speciali scatenano onde d'urto, fulmini 3D, crateri di magma, spore tossiche, raggi prismatici e supernove sulle carote vicine.
4. **Conquista ogni Spicchio al 100%**: la superficie del pianeta è divisa in settori (spicchi) con effetto olografico permanente al completamento del 100% e bonus immediati.
5. **Fai esplodere il pianeta**: una volta ripulito l'intero pianeta (e sconfitto l'eventuale Boss), il mondo esplode a schermo intero e puoi saltare sul pianeta successivo della campagna.
6. **Scala gli Alberi di Evoluzione & Prestigio**: investi Crediti, Bit-Shard (`💎`) e Punti Prestigio (`⚡`) nella costellazione da 36 nodi, completa Contratti, fondi specie nel Lab Ibridi e attiva il **Prestigio Cosmico** per risucchiare il sistema solare in un buco nero e rigenerare mondi completamente nuovi con moltiplicatori permanenti.

---

## 🪐 I Pianeti nel Dettaglio

Bit-Harvest separa in modo netto ciò che è **procedurale** (estetica e carattere del mondo) da ciò che è **strutturato per la progressione incrementale** (quantità di carote, dimensioni e curva economica):

- **Sempre casuale per ogni seed / Prestigio** (`worldSeed`): nome del pianeta, archetipo di bioma, palette di terreno/oceani/vene luminose, geologia 3D, livello degli oceani, presenza di anelli orbitali (55% di probabilità), atmosfera, colonna sonora e anomalia planetaria.
- **Scala matematicamente col livello del pianeta**: raggio della sfera, griglia di spicchi, numero totale di carote, HP delle carote, valore in crediti, ricompense Prestigio e Boss.

### 1. I 7 Archetipi di Bioma Procedurale

Ogni pianeta viene generato con uno dei 7 archetipi visivi, ognuno con palette HSV dedicata, conformazione oceanica/terrestre e atmosfera unica:

| Archetipo | Aspetto del Terreno | Oceani / Superficie Liquida | Caratteristiche Distintive |
| :--- | :--- | :--- | :--- |
| **🌿 Biosfera** (`LUSH`) | Verdi smeraldo e foreste aliene | Mari turchesi e ciano brillanti | Equilibrio classico tra continenti ricchi di vegetazione e oceani profondi. |
| **🏜️ Dune** (`DESERT`) | Sabbie dorate, ocra e canyon | Bacini acquamarina rari | Livello oceanico molto basso (`-0.30..-0.22`), enormi distese aride di raccolta. |
| **❄️ Ghiacciaio** (`FROZEN`) | Crosta ghiacciata azzurro-bianca | Mari artici blu notte | Bassa saturazione glaciale, riflessi freddi e forte contrasto con il laser. |
| **🌋 Magma** (`VOLCANIC`) | Roccia basaltica bruciata | Fiumi e oceani di lava incandescente | Oceani ad altissima luminosità arancio-rossa che illuminano le coste. |
| **🔮 Cristallo** (`CRYSTAL`) | Minerali viola, ametista e indaco | Laghi luminosi verde-acqua | Vene bioluminescenti intense e atmosfera aliena vibrante. |
| **☣️ Tossico** (`TOXIC`) | Suolo acido giallo-verde neon | Bacini viola-magenta radioattivi | Contrasto bio-punk estremo tra terra acida e liquidi violacei. |
| **🏝️ Arcipelago** (`ARCHIPELAGO`) | Isole smeraldo-menta frastagliate | Vasti oceani ciano-blu | Livello oceanico più alto (`-0.17..-0.10`), raccolta concentrata su catene di isole. |

In aggiunta, ogni pianeta può generare **Anelli Orbitali 3D inclinati** (con doppio gradiente di colore e inclinazione casuale tra `-35°` e `+35°`) e una **scala atmosferica** variabile (`1.08×..1.20×`).

### 2. Le 6 Anomalie Planetarie

Ogni mondo rolla un'anomalia deterministica che cambia il ritmo di gioco su quel pianeta:

| Anomalia | Badge HUD | Effetto sul Pianeta |
| :--- | :--- | :--- |
| **Gravità Bassa** | `GRAVITÀ -40%` | Rover **+35%** più veloci e carote estirpate che volano molto più in alto in orbita (`×1.45` arco). |
| **Tempesta Magnetica** | `TEMPESTA ⚡` | Carote Fulmine **×2.5** più frequenti e carica Fever **×1.25**. |
| **Vena d'Oro** | `ORO ×1.75` | Crediti **+75%** su tutto il pianeta, ma radici più dure (**+25% HP**). |
| **Tempesta Solare** | `FEVER ×1.8` | La barra Fever & Hyper-Overdrive si carica **1.8×** più velocemente. |
| **Nucleo Cristallino** | `CRIT +15%` | **+15%** probabilità di Colpo Critico su ogni singolo tocco. |
| **Fioritura Esotica** | `RARE +45%` | **+45%** probabilità di generare carote speciali & rare e **+15%** Crediti. |

### 3. Curva della Campagna (20 Pianeti + Settore Ω Infinito)

La campagna principale comprende **20 pianeti** (accompagnati da **21 capitoli di Lore** con sfondi in parallasse: *"Le Cronache del Seme Genesi"*), seguiti dal **Settore Ω Infinito** (`Pianeta #21+`) con scaling illimitato:

- **Raggio del pianeta**: cresce fluidamente da `0.60×` (Pianeta #1) fino a `1.58×` (Pianeta #20+).
- **Griglia di Spicchi**: da `8×4` (32 settori) fino a `16×8` (128 settori).
- **Quantità di Carote**: scala di **×1.22** per pianeta (`5.000` sul Pianeta #1 → `~220.000` sul Pianeta #20 → infinito).
- **HP Base delle Carote**: scala di **×2.45** per pianeta (creando veri muri incrementali superabili con Albero Evoluzione, Lab Ibridi e Prestigio).
- **Valore Base in Crediti**: scala di **×2.70** per pianeta.
- **Punti Prestigio**: scala di **×1.95** per ogni percentuale completata + bonus enorme al 100%.

| Fascia Pianeti | Ruolo & Progressione | Griglia | Carote Totali (circa) | Nuove Carote Sbloccate | Boss |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Pianeta #1** | **Tutorial interattivo** guidato dal Prof. Radice 3D | `8×4` | `5.000` | Classica, Gemella | — |
| **Pianeta #2** | Prime reazioni elementali | `8×4` | `6.100` | Criogenica, Fulmine | — |
| **Pianeta #3** | Esplosioni ad area & lava | `10×4` | `7.440` | Plasma, Magmatica | — |
| **Pianeta #4** | **Primo Pianeta Boss** | `10×4` | `9.080` | Vuoto, Spore Tossiche | **Criolito Alfa** |
| **Pianeta #5** | Risorse rare & rifrazioni | `12×5` | `11.080` | Solare Orbitale, Prismatica | — |
| **Pianeta #6 – #7** | Ricchezza reale & consolidamento | `12×5` | `13.5K – 16.5K` | Reale d'Oro (#6) | — |
| **Pianeta #8** | **Secondo Pianeta Boss** + Tier Cosmico | `14×5` | `20.1K` | Supernova (#8) | **Titano Magma** |
| **Pianeta #9 – #11** | Espansione flotta rover & droni | `16×6` | `24.5K – 36.5K` | Tutte le 12 specie attive | — |
| **Pianeta #12** | **Terzo Pianeta Boss** | `16×6` | `44.6K` | Tutte le 12 specie attive | **Arconte del Vuoto** |
| **Pianeta #13 – #15** | Mid-late game & Ibridi | `16×7` | `54.4K – 81.0K` | Tutte le 12 specie attive | — |
| **Pianeta #16** | **Quarto Pianeta Boss** | `16×7` | `98.8K` | Tutte le 12 specie attive | **Colosso Prismatico** |
| **Pianeta #17 – #19** | Endgame della campagna | `16×8` | `120K – 179K` | Tutte le 12 specie attive | — |
| **Pianeta #20** | **Boss Finale della Campagna** | `16×8` | `219K` | Tutte le 12 specie attive | **Imperatore Hyperion** |
| **Pianeta #21+** | **Settore Ω Infinito** | `16×8` | `267K → ∞` | Tutte le 12 specie attive | **Guardiani Ω-N** (ogni 4) |

### 4. I Boss Planetari

Ogni 4 pianeti (`#4, #8, #12, #16, #20, #24...`) appare un **Boss Planetario** con nodi scudo orbitali da distruggere entro **65 secondi** (`115×` HP base del pianeta, ricompensa in crediti e `×2` bonus Prestigio):

1. **Criolito Alfa** *(Pianeta #4)* — *Guardiano del Primo Sigillo*
2. **Titano Magma** *(Pianeta #8)* — *Signore delle Fucine Profonde*
3. **Arconte del Vuoto** *(Pianeta #12)* — *Divoratore di Gravità*
4. **Colosso Prismatico** *(Pianeta #16)* — *Custode della Matrice*
5. **Imperatore Hyperion** *(Pianeta #20)* — *Divoratore di Stelle*
6. **Guardiani Ω-N** *(Pianeta #24+)* — *Entità del Settore Profondo*

---

## 🧬 Codex Botanico: Le 12 Varianti di Carote

Ogni variante ha il proprio sprite ad alta definizione nell'atlas 1024×1024, i propri HP, valore in crediti, effetto audio dedicato e un **potere speciale** che si ripercuote sulle carote vicine:

| Specie | Rarità | Sblocco | HP | Valore | Potere Speciale |
| :--- | :--- | :--- | :---: | :---: | :--- |
| **Carota Classica** | Comune | Pianeta #1 | `1.0×` | `1.0×` | *Radice Solida*: raccolta rapida, stabilizza la carica del Fever Laser. |
| **Carota Gemella** | Non Comune | Pianeta #1 | `1.8×` | `1.8×` | *Doppia Raccolta*: conta `×2` in combo e colpisce subito una carota adiacente. |
| **Carota Fulmine** | Folgore | Pianeta #2 | `2.6×` | `2.8×` | *Tempesta a Catena*: fulmini 3D a catena su **5 carote** vicine (`185%` Danno). |
| **Carota Criogenica** | Rara | Pianeta #2 | `3.2×` | `3.2×` | *Onda Criogenica*: congela fino a **6 carote**, `-25% HP` e `+50%` danno subito. |
| **Carota Magmatica** | Vulcanica | Pianeta #3 | `4.5×` | `4.4×` | *Eruzione Vulcanica*: cratere lavico su **7 carote** vicine (`155%` Danno). |
| **Carota al Plasma** | Epica | Pianeta #3 | `5.8×` | `5.5×` | *Supernova Plasma*: onda d'urto viola su **5 carote** (`170%` Danno). |
| **Carota Spore Tossiche** | Bio-Tossica | Pianeta #4 | `7.2×` | `6.8×` | *Nube di Spore*: dissolve istantaneamente il **32% degli HP max** a **8 carote**. |
| **Carota del Vuoto** | Leggendaria | Pianeta #4 | `10.0×` | `9.0×` | *Implosione Gravitazionale*: vortice che danneggia e solleva fino a **9 carote**. |
| **Carota Prismatica** | Prismatica | Pianeta #5 | `12.8×` | `11.5×` | *Rifrazione Arcobaleno*: **6 raggi prismatici** (`210%` Danno) + bonus crediti. |
| **Carota Solare Orbitale** | Mitica | Pianeta #5 | `15.5×` | `14.0×` | *Anello Solare*: `+25%` Fever, brucia **6 carote** e dona **+1 Bit-Shard**. |
| **Carota Reale d'Oro** | Reale | Pianeta #6 | `22.0×` | `22.0×` | *Decreto del Re*: tesoro extra, `+35%` Fever, **+1 Bit-Shard** e chance Reliquia. |
| **Carota Supernova** | Cosmica | Pianeta #8 | `32.0×` | `30.0×` | *Collasso Stellare*: doppia onda d'urto su **12 carote** (`280%` Danno), `+45%` Fever, **+2 Bit-Shard**. |

---

## 🌳 Alberi di Evoluzione, Prestigio & Prof. Radice 3D

- **Costellazione Interattiva (36 Nodi)**: mappa navigabile con drag & pinch-to-zoom divisa in due schede:
  - **Albero Evoluzione**: 4 rami radiali (*Laser*, *Flotta Rover/Trivelle/Droni*, *Economia*, *Mutazioni a Bit-Shard*) con nodi chiave a diamante che sbloccano i rami successivi.
  - **Albero Prestigio**: potenziamenti permanenti acquistabili con Punti Prestigio (`⚡`) che sopravvivono a ogni reset.
- **Collasso Gravitazionale (Buco Nero)**: attivando il Prestigio, un buco nero animato risucchia l'intero sistema solare, rigenera tutti i pianeti con un nuovo `worldSeed` procedurale e fa riapparire il **Prof. Radice 3D** con un cameo ironico e irriverente.
- **Tutorial Interattivo sul Pianeta #1**: guidato passo-passo dal Prof. Radice in 3D senza cornice che punta fisicamente con la sua bacchetta laser neon gli elementi da usare (rotazione a 2 dita → prima estrazione → primi crediti → primo nodo dell'Albero Evoluzione).

---

## 🌠 Eventi Orbitali, Contratti e Lab Ibridi

### 5 Eventi Orbitali Casuali
Ogni ~90–135 secondi un fenomeno cosmico investe il pianeta:
1. **Eclissi Quantica** (`16s`) — Carote classiche `×2.5` crediti e poteri speciali `+50%` danno.
2. **Sciame di Meteore** (`18s`) — Pioggia di capsule dorate ad alto jackpot sul pianeta.
3. **Tempesta Ionica** (`15s`) — Fulmini orbitali colpiscono il suolo ogni secondo + `+25%` Critico.
4. **Gravità Zero** (`16s`) — Rover `+80%` velocità e `+60%` crediti globali.
5. **Furia del Nucleo** (`14s`) — Barra Fever carica `×3` più veloce e `+40%` Danno globale.

### Contratti Dinamici del Pianeta
Accessibili dal pulsante **Lab & Contratti** in alto a destra nell'HUD (con badge verde quando un contratto è completato):
- Sempre **3 contratti impegnativi** tarati sul pianeta attuale (estirpazione massiva, carote speciali, spicchi al 100%, reazioni a catena, Hyper-Overdrive).
- Riscuotendone uno ottieni **Crediti + Bit-Shard (`💎`) + Prestigio (`⚡`)** e si genera immediatamente un nuovo contratto di difficoltà superiore.

### Lab Ibridi del Prof. Radice
Fondi 2 specie già scoperte nel Codex spendendo Bit-Shard (`💎`) per applicare un effetto genetico sull'intero pianeta corrente:
- **Tempesta Vulcanica** *(Magmatica + Fulmine, 3 💎)* — Le esplosioni Magma scagliano anche fulmini su 3 carote vicine (`+30%` AOE).
- **Gelo Corrosivo** *(Criogenica + Spore Tossiche, 3 💎)* — Le carote congelate subiscono `×2.2` danno e `+25%` danno da spore.
- **Singolarità al Plasma** *(Plasma + Vuoto, 4 💎)* — `+40%` potenza a tutti i poteri speciali ad area.
- **Pioggia Aurea** *(Solare Orbitale + Reale d'Oro, 4 💎)* — `+40%` crediti dalle carote speciali e Fever `+25%` più veloce.
- **Fissione Stellare** *(Prismatica + Supernova, 5 💎)* — `+1` rimbalzo extra alle Reazioni a Catena e `+20%` probabilità Bit-Shard.

---

## 🏆 Sfida Giornaliera, Medaglie, Reliquie e Lore

- **Sfida Giornaliera (1 tentativo al giorno)**: pianeta speciale calibrato sul tuo DPS reale; raggiungi il **65%** in **90 secondi** per vincere **+5 Bit-Shard**, **+35+ Prestigio** e il buff **Campione del Giorno (24h)**.
- **12 Medaglie Permanenti** *(Bronzo, Argento, Oro, Platino)*: consultabili nella scheda **Medaglie** dei Trofei, forniscono bonus passivi permanenti a Danno, Crediti e Critico (*Prima Radice*, *Mietitore Galattico*, *Leggenda del Raccolto*, *Esploratore Stellare*, *Conquistatore di Mondi*, *Imperatore dei 20 Mondi*, *Cacciatore di Boss*, *Flagello dei Titani*, *Botanico Cosmico*, *Enciclopedia Vivente*, *Rinascita Quantica*, *Campione del Giorno*).
- **Abilità Attive, Dottrine & Skin Laser**: 3 abilità tattiche (*Impulso Orbitale*, *Overclock Sciame*, *Magnete Solare*), 3 Dottrine di spedizione, Reliquie Bitcoin perdute e skin laser sbloccabili.
- **Diario Lore in Parallasse (21 Capitoli)**: accompagna l'intera campagna dei 20 pianeti + epilogo nel Settore Ω.

---

## 🛠️ Architettura e Stack Tecnologico

- **Linguaggio & UI**: Kotlin + Jetpack Compose (Material 3, tema OLED Dark Bio-Punk).
- **Motore 3D**: OpenGL ES 2.0 custom ([`PlanetGLRenderer.kt`](app/src/main/java/com/example/gl/PlanetGLRenderer.kt)) con rendering sferico procedurale, anelli orbitali, barretta HP per carota, fasci laser, fulmini 3D, onde d'urto, animazione di estrazione dal terreno, glow permanente sugli spicchi al 100% e atlas sprite 1024×1024 power-of-two.
- **Audio**: motore stereo 44.1 kHz con riverbero + 27 effetti sonori OGG riprodotti via `SoundPool` ([`CarrotSoundBank.kt`](app/src/main/java/com/example/audio/CarrotSoundBank.kt)).
- **Salvataggi & Cloud**: supporto modalità Ospite locale + sincronizzazione Firebase Auth & Cloud Firestore con bit-packing compatto per mantenere la mappa `upgrades` leggera.
- **Auto-Updater In-App**: [`AppUpdater.kt`](app/src/main/java/com/example/update/AppUpdater.kt) tramite `FileProvider` + `REQUEST_INSTALL_PACKAGES` collegato al branch `apk-builds`.

### Compilare in locale

```bash
./gradlew assembleDebug
```

L'APK generato si trova in `app/build/outputs/apk/debug/app-debug.apk`.
