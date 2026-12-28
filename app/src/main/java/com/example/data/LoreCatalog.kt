package com.example.data

import androidx.annotation.DrawableRes
import com.example.R

data class LoreChapter(
    val id: Int,
    val chapterTag: String,
    val actLabel: String,
    val title: String,
    val planetName: String,
    val paragraphs: List<String>,
    val transmissionQuote: String,
    val ctaLabel: String,
    @DrawableRes val imageRes: Int,
    val accentHex: Long,
    val isFinale: Boolean = false
)

/**
 * Complete 20-Planet Procedural Sci-Fi Narrative Campaign ("Le Cronache del Seme Genesi"):
 *  - Chapter 0: Prologue before Planet #1
 *  - Chapters 1..19: Parallax-illustrated Interludes across Acts I..V (Bosses at Planets 4, 8, 12, 16, 20)
 *  - Chapter 20: Grand Finale Epilogue after conquering all 20 planets (unlocks Infinite Sector Ω)
 *
 * Planet names dynamically reflect the current run's procedural worlds!
 */
object LoreCatalog {

    const val CAMPAIGN_PLANET_COUNT = 20

    private data class ChapterTemplate(
        val chapterTag: String,
        val actLabel: String,
        val title: String,
        val paragraphs: List<String>,
        val quote: String,
        @DrawableRes val imageRes: Int,
        val accentHex: Long,
        val isFinale: Boolean = false
    )

    private val templates: List<ChapterTemplate> = listOf(
        // 0 — P1
        ChapterTemplate(
            chapterTag = "PROLOGO",
            actLabel = "ATTO I • LE FRONTIERE",
            title = "Il Risveglio della Nave-Seme",
            paragraphs = listOf(
                "Anno 2149. La Terra si sta spegnendo, ma un'antica trasmissione crittografica ha guidato la tua Nave-Seme verso una catena procedurale di 20 mondi dimenticati.",
                "Secoli fa il Protocollo Satoshi seminò questi pianeti con Carote-Bit: radici bio-quantiche capaci di condensare energia stellare sotto la crosta.",
                "Il tuo laser parte a potenza minima: strappa le prime radici, sblocca i nodi dell'Albero di Evoluzione e risveglia la costellazione."
            ),
            quote = "«Ogni singola radice strappata al suolo è un battito di vita. Inizia la raccolta.» — Diario di Bordo #001",
            imageRes = R.drawable.img_lore_prologue_1798396060446,
            accentHex = 0xFF2CE68B
        ),
        // 1 — P2
        ChapterTemplate(
            chapterTag = "CAPITOLO II",
            actLabel = "ATTO I • LE FRONTIERE",
            title = "Scintille nella Crosta",
            paragraphs = listOf(
                "Il primo mondo è stato bonificato e il suo nucleo ha liberato le coordinate del salto successivo. Qui la vegetazione evolve: compaiono Carote Fulmine e Criogeniche.",
                "Ogni pianeta della catena genera anomalie fisiche uniche — gravità alterata, tempeste magnetiche o vene d'oro. Adatta i rami dell'Albero di Evoluzione alla sfida."
            ),
            quote = "«Le radici rispondono con scariche elettriche e gelo puro. Non siamo in una semplice fattoria.» — Diario #012",
            imageRes = R.drawable.img_lore_lava_frontier_1798396059839,
            accentHex = 0xFFFF9838
        ),
        // 2 — P3
        ChapterTemplate(
            chapterTag = "CAPITOLO III",
            actLabel = "ATTO I • LE FRONTIERE",
            title = "Fiumi di Magma e Plasma",
            paragraphs = listOf(
                "Più avanzi lungo la catena, più i mondi diventano vasti e densi. Sotto questa crosta ribollono Carote Magmatiche e al Plasma, pronte a detonare a catena sulle radici vicine.",
                "Costruisci Basi 3D e schiera Rover autonomi: da soli i colpi manuali non basteranno a lungo."
            ),
            quote = "«Una sola carota magmatica ha fatto saltare mezzo settore. Meraviglioso.» — Diario #024",
            imageRes = R.drawable.img_lore_lava_frontier_1798396059839,
            accentHex = 0xFFFF5E36
        ),
        // 3 — P4 (BOSS 1)
        ChapterTemplate(
            chapterTag = "CAPITOLO IV • ALLERTA BOSS",
            actLabel = "ATTO I • LE FRONTIERE",
            title = "Il Primo Guardiano: Criolito Alfa",
            paragraphs = listOf(
                "Allarme rosso in orbita bassa! Il quarto mondo ospita Criolito Alfa, il primo Guardiano dell'antico Protocollo, protetto da tre scudi energetici rotanti.",
                "Qui sbocciano anche le Carote Spore Tossiche e del Vuoto. Libera il pianeta per costringere il Boss allo scoperto e spezza il Primo Sigillo!"
            ),
            quote = "«Nessuna Nave-Seme aveva mai raggiunto il quarto anello. Preparate l'Overdrive!» — Allarme Orbitale",
            imageRes = R.drawable.img_lore_glacies_boss_1798396060548,
            accentHex = 0xFF33E6FF
        ),
        // 4 — P5
        ChapterTemplate(
            chapterTag = "CAPITOLO V",
            actLabel = "ATTO II • LE FUCINE PROFONDE",
            title = "Rifrazioni Prismatiche",
            paragraphs = listOf(
                "Criolito Alfa è crollato in polvere di cristallo! Le porte dell'Atto II si spalancano su mondi più grandi, dove sbocciano le rare Carote Prismatiche e Solari Orbitali.",
                "Ricorda: i Bit-Shard estratti dalle carote speciali alimentano le Mutazioni Permanenti nel ramo sud dell'Albero."
            ),
            quote = "«Raggi arcobaleno rimbalzano da una radice all'altra. La catena si alimenta da sola.» — Diario #048",
            imageRes = R.drawable.img_lore_crystal_matrix_1798396062135,
            accentHex = 0xFFFF7AE6
        ),
        // 5 — P6
        ChapterTemplate(
            chapterTag = "CAPITOLO VI",
            actLabel = "ATTO II • LE FUCINE PROFONDE",
            title = "Il Decreto d'Oro",
            paragraphs = listOf(
                "I sensori impazziscono: su questo pianeta compaiono le leggendarie Carote Reali d'Oro, custodi di tesori immensi, Bit-Shard e antiche Reliquie perdute.",
                "Se la resistenza delle radici rallenta la tua avanzata, attiva il Protocollo Prestigio per rinascere con un Albero Cosmico ancora più potente."
            ),
            quote = "«Ogni Prestigio riscrive la mappa stellare ma custodisce per sempre la nostra evoluzione.» — Diario #061",
            imageRes = R.drawable.img_lore_prologue_1798396060446,
            accentHex = 0xFFFFD23F
        ),
        // 6 — P7
        ChapterTemplate(
            chapterTag = "CAPITOLO VII",
            actLabel = "ATTO II • LE FUCINE PROFONDE",
            title = "L'Eco delle Fucine",
            paragraphs = listOf(
                "Le placche continentali di questo settore vibrano all'unisono: i tuoi Droni Orbitali e le Trivelle pesanti scavano senza sosta mentre il laser innesca reazioni a catena.",
                "Oltre questo mondo si intravede il bagliore rovente del secondo Guardiano."
            ),
            quote = "«Sette mondi, sette ecosistemi impossibili. Eppure il seme resiste ovunque.» — Diario #077",
            imageRes = R.drawable.img_lore_cosmic_storm_1798396061404,
            accentHex = 0xFFFF8C24
        ),
        // 7 — P8 (BOSS 2 + SUPERNOVA UNLOCK)
        ChapterTemplate(
            chapterTag = "CAPITOLO VIII • ALLERTA BOSS",
            actLabel = "ATTO II • LE FUCINE PROFONDE",
            title = "Titano Magma e la Supernova",
            paragraphs = listOf(
                "L'ottavo pianeta segna una svolta cosmica: per la prima volta germogliano le Carote Supernova, stelle in miniatura capaci di spazzare via 12 radici in un colpo solo!",
                "In orbita ti attende il Titano Magma, Signore delle Fucine Profonde. Infrangi i suoi scudi e reclama il Secondo Sigillo."
            ),
            quote = "«Quando una Supernova detona, persino gli scudi del Titano tremano.» — Allarme Orbitale",
            imageRes = R.drawable.img_lore_lava_frontier_1798396059839,
            accentHex = 0xFFFF4D2E
        ),
        // 8 — P9
        ChapterTemplate(
            chapterTag = "CAPITOLO IX",
            actLabel = "ATTO III • IL VELO QUANTICO",
            title = "Oltre il Velo",
            paragraphs = listOf(
                "Superato il Titano Magma, la Nave-Seme entra nell'Atto III: il Velo Quantico. I pianeti qui superano ogni scala conosciuta e richiedono una flotta pienamente evoluta.",
                "Spingi l'Albero Prestigio verso l'Hyper-Overdrive: la frenesia al 100% Combo sarà la tua arma decisiva."
            ),
            quote = "«Il cielo qui non ha stelle: solo scie di luce che collegano i settori.» — Diario #095",
            imageRes = R.drawable.img_lore_crystal_matrix_1798396062135,
            accentHex = 0xFFB87BFF
        ),
        // 9 — P10
        ChapterTemplate(
            chapterTag = "CAPITOLO X",
            actLabel = "ATTO III • IL VELO QUANTICO",
            title = "Metà della Costellazione",
            paragraphs = listOf(
                "Dieci pianeti. Sei esattamente a metà del grande pellegrinaggio galattico. Le trasmissioni del Protocollo Satoshi diventano più nitide: non erano destinate a un singolo pilota, ma a uno sciame inarrestabile.",
                "Ogni spicchio illuminato al 100% risuona come un faro visibile dallo spazio profondo."
            ),
            quote = "«Dieci fari accesi nell'oscurità. La Terra riesce già a vederne il riflesso.» — Diario #110",
            imageRes = R.drawable.img_lore_cosmic_storm_1798396061404,
            accentHex = 0xFF2CD8FF
        ),
        // 10 — P11
        ChapterTemplate(
            chapterTag = "CAPITOLO XI",
            actLabel = "ATTO III • IL VELO QUANTICO",
            title = "Radici di Gravità",
            paragraphs = listOf(
                "Su questo mondo colossale le radici affondano fino al mantello. Le Carote del Vuoto e Prismatiche formano reti sotterranee che moltiplicano il valore di ogni estrazione.",
                "Potenzia le Catene Esplosive: vedere tre esplosioni consecutive attraversare il globo è puro spettacolo."
            ),
            quote = "«La gravità stessa sembra piegarsi al ritmo del nostro laser.» — Diario #124",
            imageRes = R.drawable.img_lore_crystal_matrix_1798396062135,
            accentHex = 0xFF9E6BFF
        ),
        // 11 — P12 (BOSS 3)
        ChapterTemplate(
            chapterTag = "CAPITOLO XII • ALLERTA BOSS",
            actLabel = "ATTO III • IL VELO QUANTICO",
            title = "L'Arconte del Vuoto",
            paragraphs = listOf(
                "Il Terzo Sigillo è sorvegliato dall'Arconte del Vuoto, un'entità gravitazionale nata dal collasso di antichi satelliti.",
                "Sfrutta l'Overclock dello Sciame e i colpi critici potenziati dall'Albero per mandare in frantumi la sua barriera!"
            ),
            quote = "«Il vuoto vuole inghiottire il raccolto. Rispondi con la luce dell'Overdrive!» — Allarme Orbitale",
            imageRes = R.drawable.img_lore_glacies_boss_1798396060548,
            accentHex = 0xFFB56CFF
        ),
        // 12 — P13
        ChapterTemplate(
            chapterTag = "CAPITOLO XIII",
            actLabel = "ATTO IV • LA CORONA STELLARE",
            title = "L'Alba della Corona",
            paragraphs = listOf(
                "Con l'Arconte sconfitto entri nell'Atto IV: la Corona Stellare. Qui i mondi sono giganti avvolti da anelli luminosi e tempeste di energia pura.",
                "Le tue Reliquie e il Codex quasi completo trasformano ogni tocco in una cascata di crediti."
            ),
            quote = "«Siamo entrati nella Corona. Qui i numeri diventano leggenda.» — Diario #142",
            imageRes = R.drawable.img_lore_cosmic_storm_1798396061404,
            accentHex = 0xFFFFB732
        ),
        // 13 — P14
        ChapterTemplate(
            chapterTag = "CAPITOLO XIV",
            actLabel = "ATTO IV • LA CORONA STELLARE",
            title = "Sinfonia di Cristallo",
            paragraphs = listOf(
                "Quattordici mondi nella scia della Nave-Seme. I rover lavorano come un'orchestra perfetta, illuminando spicchio dopo spicchio la superficie planetaria.",
                "Sblocca l'Ascensione Genesi nell'Albero Prestigio per raddoppiare ogni singolo aspetto della tua potenza."
            ),
            quote = "«Ogni spicchio completato brilla di smeraldo e oro. La galassia torna a respirare.» — Diario #156",
            imageRes = R.drawable.img_lore_crystal_matrix_1798396062135,
            accentHex = 0xFF1EE882
        ),
        // 14 — P15
        ChapterTemplate(
            chapterTag = "CAPITOLO XV",
            actLabel = "ATTO IV • LA CORONA STELLARE",
            title = "Tempeste di Supernove",
            paragraphs = listOf(
                "Su questo mondo le Carote Supernova e Reali d'Oro fioriscono fitte lungo gli altopiani. Ogni esplosione genera ondate di Bit-Shard e ricarica istantaneamente la Frenesia.",
                "Preparati: il Quarto Guardiano osserva già la tua traiettoria."
            ),
            quote = "«Non stiamo più solo raccogliendo: stiamo scatenando stelle in miniatura.» — Diario #169",
            imageRes = R.drawable.img_lore_lava_frontier_1798396059839,
            accentHex = 0xFFFF6B35
        ),
        // 15 — P16 (BOSS 4)
        ChapterTemplate(
            chapterTag = "CAPITOLO XVI • ALLERTA BOSS",
            actLabel = "ATTO IV • LA CORONA STELLARE",
            title = "Il Colosso Prismatico",
            paragraphs = listOf(
                "Davanti al Quarto Sigillo si erge il Colosso Prismatico, custode della Matrice Genetica Galattica. I suoi scudi riflettono la luce di mille mondi.",
                "Concentra tutta la flotta di Trivelle, Droni e Laser: oltre questo scontro ti aspetta l'ultimo Atto!"
            ),
            quote = "«Quattro sigilli su cinque. Il cuore della Genesi è quasi a portata di mano.» — Allarme Orbitale",
            imageRes = R.drawable.img_lore_glacies_boss_1798396060548,
            accentHex = 0xFFFF7AE6
        ),
        // 16 — P17
        ChapterTemplate(
            chapterTag = "CAPITOLO XVII",
            actLabel = "ATTO V • IL CUORE DELLA GENESI",
            title = "Le Porte dell'Eternità",
            paragraphs = listOf(
                "Benvenuto nell'Atto V: gli ultimi quattro giganti prima del risveglio definitivo del Seme Genesi. Le dimensioni di questi mondi sfidano l'immaginazione.",
                "Solo una padronanza totale dell'Albero di Evoluzione e dell'Albero Prestigio ti permetterà di domarli."
            ),
            quote = "«L'aria stessa nello spazio profondo sembra vibrare di energia dorata.» — Diario #181",
            imageRes = R.drawable.img_lore_cosmic_storm_1798396061404,
            accentHex = 0xFFFFD23F
        ),
        // 17 — P18
        ChapterTemplate(
            chapterTag = "CAPITOLO XVIII",
            actLabel = "ATTO V • IL CUORE DELLA GENESI",
            title = "L'Archivio Vivente",
            paragraphs = listOf(
                "Diciottesimo mondo. Qui il Protocollo Satoshi ha conservato le radici più antiche e preziose dell'universo. Ogni estrazione sprigiona scie luminose visibili a milioni di chilometri.",
                "Mancano solo due passi al culmine della spedizione."
            ),
            quote = "«La memoria di un'intera civiltà è custodita dentro queste radici.» — Diario #190",
            imageRes = R.drawable.img_lore_crystal_matrix_1798396062135,
            accentHex = 0xFF2CD8FF
        ),
        // 18 — P19
        ChapterTemplate(
            chapterTag = "CAPITOLO XIX",
            actLabel = "ATTO V • IL CUORE DELLA GENESI",
            title = "La Vigilia del Trono",
            paragraphs = listOf(
                "Il diciannovesimo mondo brucia come una fucina celeste. Oltre il suo orizzonte risplende il ventesimo pianeta, sede dell'Imperatore Hyperion.",
                "Affila ogni singolo nodo del tuo albero e preparati all'assalto finale!"
            ),
            quote = "«Un ultimo respiro prima del trono delle stelle.» — Diario #198",
            imageRes = R.drawable.img_lore_lava_frontier_1798396059839,
            accentHex = 0xFFFF7A26
        ),
        // 19 — P20 (FINAL BOSS 5)
        ChapterTemplate(
            chapterTag = "CAPITOLO XX • SCONTRO FINALE",
            actLabel = "ATTO V • IL CUORE DELLA GENESI",
            title = "L'Imperatore Hyperion",
            paragraphs = listOf(
                "Sei arrivato al ventesimo e ultimo pianeta della Campagna! Qui attende l'Imperatore Hyperion, Divoratore di Stelle, ultimo guardiano del Seme Genesi.",
                "Conquista questo colosso, scatena l'esplosione del suo nucleo e spezza il Quinto Sigillo per salvare la Terra!"
            ),
            quote = "«Venti mondi ti hanno forgiato per questo momento. Libera la galassia!» — Comando Nave-Seme",
            imageRes = R.drawable.img_lore_cosmic_storm_1798396061404,
            accentHex = 0xFFFFD147
        ),
        // 20 — EPILOGUE (After P20)
        ChapterTemplate(
            chapterTag = "EPILOGO • MISSIONE COMPIUTA",
            actLabel = "FINALE • L'ALBA DEL QUADRILIONE",
            title = "La Costellazione Rinata",
            paragraphs = listOf(
                "Con un boato luminoso nel vuoto cosmico, l'Imperatore Hyperion si dissolve in polvere d'oro puro. Tutti e 20 i sigilli si infrangono e la catena si chiude!",
                "Venti scie dorate si connettono attraverso la galassia risvegliando il Seme Genesi: un'onda vitale raggiunge finalmente la Terra, che torna a fiorire di smeraldo.",
                "La campagna principale di 20 pianeti è completata — ma l'universo è infinito! Le rotte del Settore Ω Infinito sono ora aperte per spingere il tuo impero oltre ogni limite."
            ),
            quote = "«Venti mondi risvegliati, una galassia salva. Ora il Settore Ω Infinito appartiene al tuo sciame.» — Fine della Cronaca",
            imageRes = R.drawable.img_lore_finale_1798396064938,
            accentHex = 0xFFFFD147,
            isFinale = true
        )
    )

    val chapters: List<LoreChapter>
        get() = templates.mapIndexed { idx, t -> buildChapter(idx, t) }

    private fun buildChapter(index: Int, t: ChapterTemplate): LoreChapter {
        if (t.isFinale) {
            return LoreChapter(
                id = index,
                chapterTag = t.chapterTag,
                actLabel = t.actLabel,
                title = t.title,
                planetName = "Tutti i $CAMPAIGN_PLANET_COUNT Pianeti Liberati!",
                paragraphs = t.paragraphs,
                transmissionQuote = t.quote,
                ctaLabel = "ENTRA NEL SETTORE Ω INFINITO",
                imageRes = t.imageRes,
                accentHex = t.accentHex,
                isFinale = true
            )
        }
        val spec = GameCatalog.planetAt(index)
        val pName = "Pianeta ${spec.planetNumber}/$CAMPAIGN_PLANET_COUNT • ${spec.name}"
        val cta = if (spec.hasBoss) "ASSALTA ${spec.name.uppercase()}" else "SCENDI SU ${spec.name.uppercase()}"
        return LoreChapter(
            id = index,
            chapterTag = t.chapterTag,
            actLabel = t.actLabel,
            title = t.title,
            planetName = pName,
            paragraphs = t.paragraphs,
            transmissionQuote = t.quote,
            ctaLabel = cta,
            imageRes = t.imageRes,
            accentHex = t.accentHex,
            isFinale = false
        )
    }

    fun chapterForPlanetArrival(planetIndex: Int): LoreChapter? {
        val t = templates.getOrNull(planetIndex) ?: return null
        return buildChapter(planetIndex, t)
    }

    fun unlockedChapterCount(maxPlanetIndex: Int, planetsConquered: Int): Int {
        val fromIndex = (maxPlanetIndex + 1).coerceIn(1, templates.size)
        val fromConquered = (planetsConquered + 1).coerceIn(1, templates.size)
        return maxOf(fromIndex, fromConquered).coerceIn(1, templates.size)
    }
}
