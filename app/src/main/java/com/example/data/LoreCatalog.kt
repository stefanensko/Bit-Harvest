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
 * Complete 9-Planet Sci-Fi Narrative Campaign ("Le Cronache del Seme Genesi"):
 *  - Chapter 0: Prologue before Viridia Prime (Planet #1)
 *  - Chapters 1..8: Illustrated Interludes between Planets 1->2 through 8->9
 *  - Chapter 9: Grand Finale Epilogue after defeating Titan Hyperion on Planet #9 (unlocks Infinite Sector Ω)
 */
object LoreCatalog {

    const val CAMPAIGN_PLANET_COUNT = 9

    val chapters: List<LoreChapter> = listOf(
        // 0. PROLOGO — Inizio su Viridia Prime (Pianeta 1)
        LoreChapter(
            id = 0,
            chapterTag = "PROLOGO",
            actLabel = "ATTO I • LE FRONTIERE",
            title = "Il Risveglio della Nave-Seme",
            planetName = "Pianeta 1 • Viridia Prime",
            paragraphs = listOf(
                "Anno 2149. La Terra si sta spegnendo, ma un'antica trasmissione crittografica ha guidato la tua Nave-Seme fino a una catena di 9 pianeti dimenticati.",
                "Secoli fa, il misterioso Protocollo Satoshi seminò questi mondi con Carote-Bit: radici bio-quantiche capaci di condensare luce stellare ed energia pura sotto la crosta.",
                "Hai a disposizione un laser orbitale a fascio stretto di precisione e il tuo primo Rover autonomo. Raccogli il primo raccolto, potenzia la tua flotta e riaccendi la galassia."
            ),
            transmissionQuote = "«Ogni singola radice estratta è un frammento di futuro. Inizia da Viridia Prime.» — Diario di Bordo #001",
            ctaLabel = "SCENDI SU VIRIDIA PRIME",
            imageRes = R.drawable.img_lore_prologue_1798396060446,
            accentHex = 0xFF2CE68B
        ),

        // 1. INTERMEZZO P1 -> P2 (Aurelia Dune)
        LoreChapter(
            id = 1,
            chapterTag = "INTERMEZZO I",
            actLabel = "ATTO I • LE FRONTIERE",
            title = "Vene d'Oro sotto la Crosta",
            planetName = "Pianeta 2 • Aurelia Dune",
            paragraphs = listOf(
                "Con Viridia Prime completamente bonificato, gli scanner orbitali rivelano la verità: le carote non crescono a caso, ma seguono reti energetiche artificiali scavate nel mantello.",
                "Il segnale ora pulsa con più forza dal secondo mondo della catena: Aurelia Dune, un pianeta di altopiani d'ossidiana squarciati da fiumi di lava incandescente.",
                "Qui il calore estremo ha forgiato varianti più resistenti e preziose. Allarga il raggio laser e schiera più Rover: la frontiera si fa ardente."
            ),
            transmissionQuote = "«Il suolo brucia, eppure le radici splendono d'oro vivo. Qui la raccolta diventa una vera impresa.» — Diario #014",
            ctaLabel = "ATTERRA SU AURELIA DUNE",
            imageRes = R.drawable.img_lore_lava_frontier_1798396059839,
            accentHex = 0xFFFF9838
        ),

        // 2. INTERMEZZO P2 -> P3 (Glacies-IX • BOSS 1)
        LoreChapter(
            id = 2,
            chapterTag = "INTERMEZZO II • ALLERTA BOSS",
            actLabel = "ATTO I • LE FRONTIERE",
            title = "L'Eco nel Ghiaccio",
            planetName = "Pianeta 3 • Glacies-IX",
            paragraphs = listOf(
                "Oltre i deserti di magma si apre la distesa gelida di Glacies-IX, illuminata da aurore ciano e ricoperta di Carote Criogeniche capaci di congelare e indebolire le radici vicine.",
                "Ma i sensori lanciano un allarme rosso: in orbita bassa attende il primo guardiano dell'antico Protocollo — Criolito Alfa, protetto da tre scudi energetici rotanti.",
                "Libera la superficie del pianeta per costringere il Boss allo scoperto e spezza il primo sigillo della catena."
            ),
            transmissionQuote = "«Nessun invasore aveva mai raggiunto il terzo anello. Preparate i colpi critici: Criolito si è svegliato.» — Allarme Orbitale",
            ctaLabel = "AFFRONTA GLACIES-IX",
            imageRes = R.drawable.img_lore_glacies_boss_1798396060548,
            accentHex = 0xFF33E6FF
        ),

        // 3. INTERMEZZO P3 -> P4 (Pyroclast-IV)
        LoreChapter(
            id = 3,
            chapterTag = "INTERMEZZO III",
            actLabel = "ATTO II • LA CROSTA PROFONDA",
            title = "Il Primo Sigillo Spezzato",
            planetName = "Pianeta 4 • Pyroclast-IV",
            paragraphs = listOf(
                "Criolito Alfa è caduto in mille frammenti di cristallo! Dal suo nucleo decifri le coordinate dell'Atto II: i tre mondi interni, le vere fucine energetiche della catena.",
                "La prima tappa è Pyroclast-IV, un mondo più vasto e irrequieto dove placche basaltiche galleggiano su mari di magma vivo.",
                "Se la resistenza diventa feroce, ricorda il Protocollo Prestigio: riavviare la spedizione con i Punti Prestigio moltiplica permanentemente l'intera potenza del tuo sciame."
            ),
            transmissionQuote = "«Il sigillo di ghiaccio proteggeva le fucine interne. Ora la galassia sa che siamo tornati.» — Diario #042",
            ctaLabel = "ROTTA SU PYROCLAST-IV",
            imageRes = R.drawable.img_lore_lava_frontier_1798396059839,
            accentHex = 0xFFFF5E36
        ),

        // 4. INTERMEZZO P4 -> P5 (Ametista-V)
        LoreChapter(
            id = 4,
            chapterTag = "INTERMEZZO IV",
            actLabel = "ATTO II • LA CROSTA PROFONDA",
            title = "Cristalli di Memoria",
            planetName = "Pianeta 5 • Ametista-V",
            paragraphs = listOf(
                "Sotto la cenere vulcanica di Pyroclast-IV i Rover hanno recuperato frammenti di codice intatti: i 9 pianeti non erano una semplice fattoria, ma una banca genetica planetaria.",
                "Davanti alla prua si dispiega Ametista-V, un mondo indaco percorso da faglie violacee dove le rare Carote del Vuoto piegano la gravità e risucchiano le radici circostanti.",
                "Ogni specie registrata nel tuo Codex amplifica permanentemente il rendimento della nave. Osserva bene ciò che sradichi."
            ),
            transmissionQuote = "«Le vene viola cantano alla stessa frequenza dei nostri motori quantici. Ci stiamo avvicinando al cuore.» — Diario #068",
            ctaLabel = "SCENDI SU AMETISTA-V",
            imageRes = R.drawable.img_lore_crystal_matrix_1798396062135,
            accentHex = 0xFFB87BFF
        ),

        // 5. INTERMEZZO P5 -> P6 (Satoshi Core • BOSS 2)
        LoreChapter(
            id = 5,
            chapterTag = "INTERMEZZO V • ALLERTA BOSS",
            actLabel = "ATTO II • LA CROSTA PROFONDA",
            title = "La Matrice Genesi",
            planetName = "Pianeta 6 • Satoshi Core",
            paragraphs = listOf(
                "Ecco il sesto pianeta, il cervello crittografico dell'intera spedizione: Satoshi Core. La sua crosta è un immenso circuito smeraldo solcato da anelli d'oro.",
                "A guardia del Blocco Genesi originale veglia il Custode Satoshi, un'entità orbitale antica progettata per mettere alla prova chiunque osi reclamare l'eredità dei costruttori.",
                "Solo una flotta di Avamposti 3D ben coordinata e un laser calibrato al massimo potranno piegare le sue difese."
            ),
            transmissionQuote = "«Solo chi dimostra padronanza sul raccolto e sullo sciame è degno di aprire l'Atto Finale.» — Custode Satoshi",
            ctaLabel = "SFIDA SATOSHI CORE",
            imageRes = R.drawable.img_lore_crystal_matrix_1798396062135,
            accentHex = 0xFFFFD147
        ),

        // 6. INTERMEZZO P6 -> P7 (Nebula-VII)
        LoreChapter(
            id = 6,
            chapterTag = "INTERMEZZO VI",
            actLabel = "ATTO III • LA CORONA STELLARE",
            title = "Oltre il Muro Crittografico",
            planetName = "Pianeta 7 • Nebula-VII",
            paragraphs = listOf(
                "Sconfitto il Custode Satoshi, l'archivio del Blocco Genesi si spalanca finalmente davanti ai tuoi occhi. L'obiettivo dei costruttori ora è limpido.",
                "I 9 pianeti formano una costellazione-motore: raccogliendo l'energia di tutti e nove, un'onda di rinascita potrà raggiungere la Terra e ridarle vita.",
                "Entri nell'Atto Finale varcando il rift bicromatico di Nebula-VII. Mancano solo tre mondi al compimento della missione."
            ),
            transmissionQuote = "«Non stiamo solo raccogliendo risorse: stiamo riaccendendo il battito di un'intera galassia.» — Diario #089",
            ctaLabel = "ENTRA IN NEBULA-VII",
            imageRes = R.drawable.img_hero_bitharvest_1798340433739,
            accentHex = 0xFFE866B8
        ),

        // 7. INTERMEZZO P7 -> P8 (Aether-VIII)
        LoreChapter(
            id = 7,
            chapterTag = "INTERMEZZO VII",
            actLabel = "ATTO III • LA CORONA STELLARE",
            title = "L'Ultimo Ponte di Plasma",
            planetName = "Pianeta 8 • Aether-VIII",
            paragraphs = listOf(
                "La scia della tua Nave-Seme ora brilla attraverso sette orbite liberate. I tuoi Rover lavorano all'unisono come una sinfonia meccanica perfetta.",
                "L'ottavo mondo, Aether-VIII, è un immenso arcipelago sospeso su oceani di plasma smeraldo: l'ultimo avamposto prima della corona solare finale.",
                "Accumula ogni potenziamento possibile su queste isole. Oltre Aether-VIII ti attende il guardiano supremo."
            ),
            transmissionQuote = "«Le stelle davanti a noi stanno cambiando colore. Hyperion-IX è visibile a occhio nudo dal ponte.» — Diario #097",
            ctaLabel = "CONQUISTA AETHER-VIII",
            imageRes = R.drawable.img_start_planet_1798371322706,
            accentHex = 0xFF32E6B8
        ),

        // 8. INTERMEZZO P8 -> P9 (Hyperion-IX • BOSS FINALE)
        LoreChapter(
            id = 8,
            chapterTag = "ATTO FINALE • BOSS SUPREMO",
            actLabel = "ATTO III • LA CORONA STELLARE",
            title = "La Corona del Titano",
            planetName = "Pianeta 9 • Hyperion-IX",
            paragraphs = listOf(
                "Sei giunto al nono e ultimo pianeta della catena: Hyperion-IX, un colosso incandescente che orbita sul bordo di una tempesta cosmica.",
                "Sopra i suoi continenti d'oro e magma si è risvegliato il Titano Hyperion, il Divoratore di Stelle, ultimo guardiano del Seme Genesi.",
                "Disbosca il suo immenso mantello di oltre 12.000 radici, scatena la tua flotta al completo e abbatti il Titano per completare il destino di BitHarvest."
            ),
            transmissionQuote = "«Tutto ciò che hai costruito da Viridia Prime conduce a questo istante. Accendi il laser al massimo!» — Ponte di Comando",
            ctaLabel = "ASSALTO A HYPERION-IX",
            imageRes = R.drawable.img_lore_cosmic_storm_1798396061404,
            accentHex = 0xFFFF7A26
        ),

        // 9. EPILOGO FINALE — Vittoria su Hyperion-IX!
        LoreChapter(
            id = 9,
            chapterTag = "EPILOGO • MISSIONE COMPIUTA",
            actLabel = "FINALE • L'ALBA DEL QUADRILIONE",
            title = "La Costellazione Rinata",
            planetName = "Tutti i 9 Pianeti Liberati!",
            paragraphs = listOf(
                "Con un boato silenzioso nel vuoto dello spazio, il Titano Hyperion si dissolve in polvere d'oro puro. Il nono sigillo si infrange e la catena si chiude!",
                "Da Viridia Prime fino a Hyperion-IX, nove scie dorate si connettono attraverso la galassia risvegliando il Seme Genesi: un'onda vitale raggiunge la Terra, che torna a fiorire di smeraldo.",
                "La tua campagna principale è completata e il tuo nome è inciso negli annali galattici — ma l'universo non finisce qui. Le rotte del Settore Ω Infinito sono ora aperte per spingere il tuo impero verso il Quadrilione!"
            ),
            transmissionQuote = "«Nove mondi risvegliati, una galassia salva. Ora il Settore Ω Infinito appartiene al tuo sciame.» — Fine della Cronaca",
            ctaLabel = "ENTRA NEL SETTORE Ω INFINITO",
            imageRes = R.drawable.img_lore_finale_1798396064938,
            accentHex = 0xFFFFD147,
            isFinale = true
        )
    )

    fun chapterForPlanetArrival(planetIndex: Int): LoreChapter? {
        return chapters.getOrNull(planetIndex)
    }

    fun unlockedChapterCount(maxPlanetIndex: Int, planetsConquered: Int): Int {
        val fromIndex = (maxPlanetIndex + 1).coerceIn(1, chapters.size)
        val fromConquered = (planetsConquered + 1).coerceIn(1, chapters.size)
        return maxOf(fromIndex, fromConquered).coerceIn(1, chapters.size)
    }
}
