package com.isycat.compose.window

/**
 * The drawings of every start page and grid of presets: one set, 2 px round lines on a field of 96 by 72, solid things all from
 * the same side, with the part that matters in the accent. A new one is drawn from what these are drawn of.
 */
public object Diagrams {
    public val Page: Diagram by drawn { line("M31 6h34a3 3 0 0 1 3 3v54a3 3 0 0 1 -3 3h-34a3 3 0 0 1 -3 -3v-54a3 3 0 0 1 3 -3z"); part("M36 12h24a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-24a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2z"); line("M34 38H62M34 46H62M34 54H52") }
    public val Booklet: Diagram by drawn { line("M48 16V62M48 16C40 10 26 10 14 13V59C26 56 40 56 48 62C56 56 70 56 82 59V13C70 10 56 10 48 16Z"); part("M58 22h14a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z"); line("M22 24H38M22 32H38M22 40H34") }
    public val Leaflet: Diagram by drawn { line("M14 18L36 10V56L14 64ZM36 10L60 18V64L36 56"); part("M60 18L82 10V56L60 64Z") }
    public val Custom: Diagram by drawn { part("M29 10h30a3 3 0 0 1 3 3v42a3 3 0 0 1 -3 3h-30a3 3 0 0 1 -3 -3v-42a3 3 0 0 1 3 -3z", folds = true); line("M26 66H62M26 63V69M62 63V69M72 10V58M69 10H75M69 58H75") }
    public val Poster: Diagram by drawn { line("M27 4h42a3 3 0 0 1 3 3v58a3 3 0 0 1 -3 3h-42a3 3 0 0 1 -3 -3v-58a3 3 0 0 1 3 -3z"); line("M40 4V68M56 4V68M24 25H72M24 47H72", folds = true); part("M40 25h16v22h-16v-22z") }
    public val Photos: Diagram by drawn { part("M26 6h18a2 2 0 0 1 2 2v13a2 2 0 0 1 -2 2h-18a2 2 0 0 1 -2 -2v-13a2 2 0 0 1 2 -2z"); line("M52 6h18a2 2 0 0 1 2 2v13a2 2 0 0 1 -2 2h-18a2 2 0 0 1 -2 -2v-13a2 2 0 0 1 2 -2zM26 27h18a2 2 0 0 1 2 2v13a2 2 0 0 1 -2 2h-18a2 2 0 0 1 -2 -2v-13a2 2 0 0 1 2 -2zM52 27h18a2 2 0 0 1 2 2v13a2 2 0 0 1 -2 2h-18a2 2 0 0 1 -2 -2v-13a2 2 0 0 1 2 -2zM26 48h18a2 2 0 0 1 2 2v13a2 2 0 0 1 -2 2h-18a2 2 0 0 1 -2 -2v-13a2 2 0 0 1 2 -2zM52 48h18a2 2 0 0 1 2 2v13a2 2 0 0 1 -2 2h-18a2 2 0 0 1 -2 -2v-13a2 2 0 0 1 2 -2z") }
    public val Labels: Diagram by drawn { part("M20 8h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2z"); line("M41 8h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2zM62 8h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2zM20 20h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2zM41 20h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2zM62 20h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2zM20 32h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2zM41 32h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2zM62 32h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2zM20 44h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2zM41 44h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2zM62 44h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2zM20 56h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2zM41 56h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2zM62 56h13a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2z") }
    public val Stickers: Diagram by drawn { part("M20 22a12 12 0 1 1 24 0a12 12 0 1 1 -24 0z"); line("M62 10h8a8 8 0 0 1 8 8v8a8 8 0 0 1 -8 8h-8a8 8 0 0 1 -8 -8v-8a8 8 0 0 1 8 -8zM32 44L36 54L46 54L38 60L41 69L32 63L23 69L26 60L18 54L28 54ZM54 54a12 12 0 1 1 24 0a12 12 0 1 1 -24 0z") }
    public val Cards: Diagram by drawn { line("M25 4h9a3 3 0 0 1 3 3v13a3 3 0 0 1 -3 3h-9a3 3 0 0 1 -3 -3v-13a3 3 0 0 1 3 -3zM43 4h9a3 3 0 0 1 3 3v13a3 3 0 0 1 -3 3h-9a3 3 0 0 1 -3 -3v-13a3 3 0 0 1 3 -3zM61 4h9a3 3 0 0 1 3 3v13a3 3 0 0 1 -3 3h-9a3 3 0 0 1 -3 -3v-13a3 3 0 0 1 3 -3zM25 26h9a3 3 0 0 1 3 3v13a3 3 0 0 1 -3 3h-9a3 3 0 0 1 -3 -3v-13a3 3 0 0 1 3 -3z"); part("M43 26h9a3 3 0 0 1 3 3v13a3 3 0 0 1 -3 3h-9a3 3 0 0 1 -3 -3v-13a3 3 0 0 1 3 -3z"); line("M61 26h9a3 3 0 0 1 3 3v13a3 3 0 0 1 -3 3h-9a3 3 0 0 1 -3 -3v-13a3 3 0 0 1 3 -3zM25 48h9a3 3 0 0 1 3 3v13a3 3 0 0 1 -3 3h-9a3 3 0 0 1 -3 -3v-13a3 3 0 0 1 3 -3zM43 48h9a3 3 0 0 1 3 3v13a3 3 0 0 1 -3 3h-9a3 3 0 0 1 -3 -3v-13a3 3 0 0 1 3 -3zM61 48h9a3 3 0 0 1 3 3v13a3 3 0 0 1 -3 3h-9a3 3 0 0 1 -3 -3v-13a3 3 0 0 1 3 -3z") }
    public val Tarot: Diagram by drawn { part("M31 4h12a3 3 0 0 1 3 3v24a3 3 0 0 1 -3 3h-12a3 3 0 0 1 -3 -3v-24a3 3 0 0 1 3 -3z"); line("M53 4h12a3 3 0 0 1 3 3v24a3 3 0 0 1 -3 3h-12a3 3 0 0 1 -3 -3v-24a3 3 0 0 1 3 -3zM31 38h12a3 3 0 0 1 3 3v24a3 3 0 0 1 -3 3h-12a3 3 0 0 1 -3 -3v-24a3 3 0 0 1 3 -3zM53 38h12a3 3 0 0 1 3 3v24a3 3 0 0 1 -3 3h-12a3 3 0 0 1 -3 -3v-24a3 3 0 0 1 3 -3z") }
    public val Business: Diagram by drawn { line("M16 20h38a4 4 0 0 1 4 4v22a4 4 0 0 1 -4 4h-38a4 4 0 0 1 -4 -4v-22a4 4 0 0 1 4 -4z"); part("M40 28h38a4 4 0 0 1 4 4v22a4 4 0 0 1 -4 4h-38a4 4 0 0 1 -4 -4v-22a4 4 0 0 1 4 -4z"); line("M44 38H62M44 46H56") }
    public val SheetToCards: Diagram by drawn { line("M11 14h38a3 3 0 0 1 3 3v38a3 3 0 0 1 -3 3h-38a3 3 0 0 1 -3 -3v-38a3 3 0 0 1 3 -3zM8 25H52M8 36H52M8 47H52M23 14V58"); accent("M58 36H64M62 33L65 36L62 39"); part("M73 20h12a3 3 0 0 1 3 3v26a3 3 0 0 1 -3 3h-12a3 3 0 0 1 -3 -3v-26a3 3 0 0 1 3 -3z") }
    public val Tuck: Diagram by drawn { line("M30 24L52 30V68L30 60ZM52 30L68 24V60L52 68M30 24L46 18L68 24L52 30Z"); part("M52 30L68 24L72 8L56 12Z") }
    public val DeckBox: Diagram by drawn { line("M28 34L50 40V68L28 61ZM50 40L68 34V61L50 68"); part("M28 26L50 32V18L28 12ZM50 32L68 26V12L50 18ZM28 12L46 6L68 12L50 18Z") }
    public val Mailer: Diagram by drawn { line("M18 42L46 52V66L18 56ZM46 52L78 42V55L46 66M18 42L48 33L78 42"); part("M48 33L78 42L82 14L54 6Z") }
    public val Slotted: Diagram by drawn { line("M24 32L48 40V66L24 57ZM48 40L72 32V57L48 66M24 32L48 25L72 32"); part("M24 32L48 40L38 48L12 40Z"); line("M72 32L48 40L60 48L84 39ZM24 32L34 18L58 12L48 25") }
    public val Tray: Diagram by drawn { line("M16 34L46 46V60L16 47ZM46 46L80 34V47L46 60M16 34L50 23L80 34"); part("M26 35L50 27L70 34L46 42Z") }
    public val Dividers: Diagram by drawn { line("M23 24h34a3 3 0 0 1 3 3v38a3 3 0 0 1 -3 3h-34a3 3 0 0 1 -3 -3v-38a3 3 0 0 1 3 -3zM20 24V18H34V24M28 20V10H42L42 16H68V60H60M44 16V6H58V16") }
    public val Straight: Diagram by drawn { line("M34 22L50 27V68L34 62ZM50 27L64 22V62L50 68M34 22L48 17L64 22L50 27"); part("M34 22L48 17L46 5L32 9Z") }
    public val Reverse: Diagram by drawn { line("M34 18L50 23V60L34 54ZM50 23L64 18V54L50 60"); part("M50 23L64 18L68 5L54 9Z"); part("M34 54L50 60L46 70L30 64Z") }
    public val Snap: Diagram by drawn { line("M26 14L70 14V44H26ZM26 44L34 62H46L48 54L50 62H62L70 44"); accent("M34 62L30 44M62 62L66 44", folds = true) }
    public val Crash: Diagram by drawn { line("M26 14L70 14V44H26ZM26 44L48 64L70 44"); part("M37 54L48 44L59 54") }
    public val Sleeve: Diagram by drawn { line("M22 22L48 30V62L22 54ZM48 30L76 22V54L48 62M22 22L50 14L76 22"); part("M30 22L50 17L68 22L48 27Z") }
    public val Hang: Diagram by drawn { line("M35 26h26a3 3 0 0 1 3 3v36a3 3 0 0 1 -3 3h-26a3 3 0 0 1 -3 -3v-36a3 3 0 0 1 3 -3z"); part("M32 26V8H64V26"); accent("M42 17H54") }
    public val Overlap: Diagram by drawn { line("M22 30L48 38V66L22 57ZM48 38L74 30V57L48 66"); part("M22 30L50 21L74 30L48 38Z") }
    public val LidAndBase: Diagram by drawn { line("M24 40L48 48V67L24 59ZM48 48L72 40V59L48 67"); part("M20 24L48 33V45L20 36ZM48 33L76 24V36L48 45M20 24L48 15L76 24") }
    public val Envelope: Diagram by drawn { line("M17 16h62a3 3 0 0 1 3 3v38a3 3 0 0 1 -3 3h-62a3 3 0 0 1 -3 -3v-38a3 3 0 0 1 3 -3z"); part("M14 18L48 42L82 18") }
    public val Half: Diagram by drawn { line("M48 12V60M48 12L22 18V66L48 60"); part("M48 12L74 18V66L48 60Z") }
    public val ZFold: Diagram by drawn { line("M14 14L36 22V66L14 58ZM36 22L58 14V58L36 66"); part("M58 14L80 22V66L58 58Z") }
    public val Tent: Diagram by drawn { line("M20 60L34 18H76L62 60ZM76 18L86 54L62 60"); accent("M34 48H56M38 38H60") }
    public val Wallet: Diagram by drawn { line("M16 14L48 20L80 14V56L48 62L16 56ZM48 20V62"); part("M16 40L48 46L80 40V56L48 62L16 56Z") }
    public val BlankFold: Diagram by drawn { line("M30 8H66V20H84V52H66V64H30V52H12V20H30Z"); part("M30 20H66V52H30Z", folds = true) }
    public val All: Diagram by drawn { part("M29 12h10a5 5 0 0 1 5 5v10a5 5 0 0 1 -5 5h-10a5 5 0 0 1 -5 -5v-10a5 5 0 0 1 5 -5z"); line("M57 12h10a5 5 0 0 1 5 5v10a5 5 0 0 1 -5 5h-10a5 5 0 0 1 -5 -5v-10a5 5 0 0 1 5 -5zM29 40h10a5 5 0 0 1 5 5v10a5 5 0 0 1 -5 5h-10a5 5 0 0 1 -5 -5v-10a5 5 0 0 1 5 -5zM57 40h10a5 5 0 0 1 5 5v10a5 5 0 0 1 -5 5h-10a5 5 0 0 1 -5 -5v-10a5 5 0 0 1 5 -5z") }
    public val Import: Diagram by drawn { line("M23 8h34a3 3 0 0 1 3 3v50a3 3 0 0 1 -3 3h-34a3 3 0 0 1 -3 -3v-50a3 3 0 0 1 3 -3zM30 22H50M30 30H44"); accent("M78 36H52M60 28L52 36L60 44") }
    public val CardGame: Diagram by drawn { line("M35 6h26a5 5 0 0 1 5 5v50a5 5 0 0 1 -5 5h-26a5 5 0 0 1 -5 -5v-50a5 5 0 0 1 5 -5z"); part("M38 12h20a2 2 0 0 1 2 2v20a2 2 0 0 1 -2 2h-20a2 2 0 0 1 -2 -2v-20a2 2 0 0 1 2 -2z"); line("M36 44H60M36 52H60M36 58H50") }
    public val Cube: Diagram by drawn { line("M48 8L74 22V50L48 64L22 50V22Z"); part("M22 22L48 36L74 22L48 8Z"); line("M48 36V64") }
    public val Sphere: Diagram by drawn { line("M21 36a27 27 0 1 1 54 0a27 27 0 1 1 -54 0z"); accent("M21 36C30 46 66 46 75 36M48 9C38 20 38 52 48 63") }
    public val Head: Diagram by drawn { line("M36 64V54C26 50 24 36 28 26C32 12 52 6 64 14C74 21 72 32 70 38L74 46L69 48V56H58V64"); part("M52 32a4 4 0 1 1 8 0a4 4 0 1 1 -8 0z") }
    public val Figure: Diagram by drawn { part("M40 14a8 8 0 1 1 16 0a8 8 0 1 1 -16 0z"); line("M48 22V44M48 28L30 38M48 28L66 38M48 44L38 66M48 44L58 66") }
    public val Scan: Diagram by drawn { line("M20 20V10H32M64 10H76V20M76 52V62H64M32 62H20V52"); accent("M48 20L64 28V46L48 54L32 46V28ZM32 28L48 36L64 28M48 36V54") }
    public val Gear: Diagram by drawn { part("M38 36a10 10 0 1 1 20 0a10 10 0 1 1 -20 0z"); line("M28 36a20 20 0 1 1 40 0a20 20 0 1 1 -40 0z"); line("M68 36L75 36M28 36L21 36M48 56L48 63M48 16L48 9M62 50L67 55M34 50L29 55M62 22L67 17M34 22L29 17", wide = 5f) }
    public val Bracket: Diagram by drawn { line("M20 58V50H62V12H76V44L66 58Z"); accent("M34.5 54a1.5 1.5 0 1 1 3 0a1.5 1.5 0 1 1 -3 0zM62 50L76 44"); line("M20 50L32 42H62") }
    public val Terrain: Diagram by drawn { line("M10 56L30 26L42 42L58 16L86 56Z"); part("M50 28L58 16L66 28"); line("M10 64H86", folds = true) }
    public val Level: Diagram by drawn { line("M48 14L84 34L48 54L12 34Z"); part("M36 34L48 27L60 34V46L48 52L36 46Z"); accent("M36 34L48 41L60 34M48 41V52") }
    public val Project: Diagram by drawn { line("M20 12h56a4 4 0 0 1 4 4v40a4 4 0 0 1 -4 4h-56a4 4 0 0 1 -4 -4v-40a4 4 0 0 1 4 -4zM16 24H80M32 24V60"); accent("M42 34H68M42 42H60M42 50H64") }
    public val Tee: Diagram by drawn { part("M36 14L18 24L24 38L32 34V62H64V34L72 38L78 24L60 14C56 22 40 22 36 14Z"); line("M32 34V24M64 34V24", folds = true) }
    public val Dress: Diagram by drawn { part("M38 10L36 22L42 34L28 64C40 68 56 68 68 64L54 34L60 22L58 10C54 18 42 18 38 10Z"); line("M42 34H54", folds = true) }
    public val Skirt: Diagram by drawn { part("M36 14H60L74 60C58 66 38 66 22 60Z"); line("M36 14V22H60V14M44 22L38 62M52 22L58 62") }
    public val Trousers: Diagram by drawn { part("M34 10H62L68 64H54L48 32L42 64H28Z"); line("M34 18H62M48 18V32") }
    public val Hoodie: Diagram by drawn { line("M34 24L18 34L22 62H30L32 44V64H64V44L66 62H74L78 34L62 24"); part("M34 24C32 6 64 6 62 24C58 32 38 32 34 24Z"); line("M40 48H56L60 58H36Z") }
    public val Cape: Diagram by drawn { part("M40 14C26 28 18 46 14 62C36 70 60 70 82 62C78 46 70 28 56 14Z"); line("M40 14C44 20 52 20 56 14M48 20V67") }
    public val Cushion: Diagram by drawn { part("M20 16C40 20 56 20 76 16C72 32 72 42 76 58C56 54 40 54 20 58C24 42 24 32 20 16Z"); line("M40 32L56 42M56 32L40 42") }
    public val Ink: Diagram by drawn { accent("M20 56C30 20 40 66 50 34S68 24 76 16"); line("M16 8h64a4 4 0 0 1 4 4v48a4 4 0 0 1 -4 4h-64a4 4 0 0 1 -4 -4v-48a4 4 0 0 1 4 -4z") }
}

private fun drawn(draw: Diagram.Pen.() -> Unit): Lazy<Diagram> = lazy { Diagram(draw) }
