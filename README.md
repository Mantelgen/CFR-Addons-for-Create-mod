<p align="center">
  <img src="src/main/resources/cfrsignals_logo.png" alt="CFR Addons for Create logo: a Romanian level crossing signal" width="256">
</p>

# CFR Addons for Create

CFR Addons for Create is a NeoForge mod for Minecraft 1.21.1. It adds Romanian railway signals, level crossings, electrification supports, and trackside signs for Create railways.

![A train passes a level crossing with the barriers down](docs/images/crossing-day.jpg)

## What you can build

- **Signals** that follow Create's own track signals: two-light, three-light, shunting, repeater, TMV, emergency diamond and legacy dwarf entry heads, plus a mechanical semaphore with a moving arm.
- **Level crossings** with lights, a bell and half-barriers that react to Create trains.
- **Catenary masts and gantries** that carry overhead wires when Create: Electro Energetics is installed.
- **Trackside signs**: kilometre and hectometre markers, gradient boards, speed boards, and halt and station nameboards you can write on.
- **Road signs** for the approach to a crossing.

Everything is in the **CFR Addons for Create** creative tab, and there are [survival recipes](docs/survival-recipes.md).

| ![A station at dusk](docs/images/station-dusk.jpg) | ![A mechanical semaphore at clear](docs/images/semaphore-day.jpg) |
| :---: | :---: |
| A station at dusk | A mechanical semaphore at clear |

![The station from above, with catenary, signals and gantries](docs/images/overview.jpg)

The overhead wires and pantographs in these pictures come from Create: Electro Energetics.

## Requirements

- Minecraft 1.21.1
- NeoForge 21.1.250 or newer
- Create 6.0.10
- Create: Electro Energetics, only for the overhead wires

## Signals

![The eight signal types](docs/images/signal-types.jpg)

A signal is made of three block types. Build upward as `Signal Base -> one or more Signal Pole
blocks -> Signal Head`. The base includes the mandatory electrical cabinet and
each alternating red/white pole section includes its mandatory ladder. The head
owns the Create link, aspect, family, optional indicator, and identification
plate. Missing, over-height, or differently oriented supports force the head to
red and produce an in-game diagnostic. See `docs/signal-option-compatibility.md`.
Compatible electric heads may instead use the wall variant, which requires a
solid block directly behind the head and renders dedicated supports for both
the signal housing and identification plate.

Signal bridges use the same physical system. Put a bridge-beam block on top of
an aligned pole, then continue the beam sideways. Extend it on one side for an
L-shaped cantilever or on both sides for a T-shaped bridge. Place luminous
signal heads directly below a beam segment and mechanical semaphores directly
above one, then select **Signal bridge / cantilever** with Create's wrench. Mechanical
semaphores use a pedestal so the mechanism and moving arm remain above the
crossbeam. A head accepts a supporting pole and base up to eight connected
beam segments away, and every head keeps its own Create track link.

For an inline head partway up a mast, build to the desired height, place the
signal head directly on top of the pole, and select **Inline continuous pole**
with Create's wrench. Then continue placing pole blocks directly above the head. The
head renders the missing mast-and-ladder section behind its housing, creating an
unbroken column. More inline heads can be inserted higher on the same mast, and
each remains an independent Create-linked signal. The complete column must stay
aligned and terminate at a CFR signal base below.

Inline mechanical semaphores project their complete mechanism forward from the
continuous pole. Only the housing's rear mounting edge overlaps the mast, so the
pole remains visually continuous without passing through the mechanism.

| ![Two signals on a signal bridge](docs/images/signal-bridge.jpg) | ![The signal menu, opened with Create's wrench](docs/images/menu-signal.jpg) |
| :---: | :---: |
| Two signals on a signal bridge | The signal menu, opened with Create's wrench |

## Level crossings

Place a **CFR Level Crossing** post on each approach, on the right side of the
road, while facing the rails. The post links itself to the nearest straight
Create track up to six blocks behind it. Right-click it with an empty hand to
check the link.

The white lamp flashes while the crossing is clear. When a train comes within
the approach range, the red lamps, the bell and a redstone output switch on and
the barriers start to lower one second later. They rise again after the last
carriage has left. The range is 48 blocks by default and goes from 8 to 128.

Right-click a post with Create's wrench to choose between half-barriers and
lights only, set the arm length from 2 to 10 blocks, and link up to 16 posts so
that they warn together across several tracks. Hold **W** over the item to open
its Ponder scenes. See [`docs/level-crossings.md`](docs/level-crossings.md) for
the details.

| ![The crossing menu](docs/images/menu-crossing.jpg) | ![Coverage view: linked posts, watched track and warning points](docs/images/crossing-coverage.jpg) |
| :---: | :---: |
| The crossing menu | Coverage view: linked posts, watched track and warning points |

For a small crossing without lights, use the **CFR Crossing Crossbuck**.
Sneak-right-click it with an empty hand to add or remove its STOP plate.

![A small crossing with a crossbuck and STOP plate](docs/images/passive-crossing.jpg)

## Catenary masts

![A freight train under the overhead wires](docs/images/freight-catenary.jpg)

Find the **CFR Catenary Base**, **CFR Catenary Mast**, **CFR Catenary Cantilever**
and **CFR Double Catenary Cantilever** in the CFR Addons for Create tab. Place the
concrete footing while facing the track, stack galvanized H-profile sections
to the desired height, and cap the mast with a cantilever. The top boom
carries the messenger wire clamp, and the lower steady arm positions the
contact wire clamp. A short auxiliary arm projects from the mast above the
boom. Leave two blocks of headroom above the cantilever block for the mast
extension and its cap.

Arms start at three track tiles. Right-click a cantilever with an empty hand
to lengthen it by half a tile, or sneak-right-click to shorten it. On a
double cantilever, click the side of the arm you want to adjust. The range
is one to five tiles on straight arms and half a tile to five tiles on
diagonal arms. A diagonal tile advances one block on each horizontal axis.

For two parallel tracks with five block columns between the track center
blocks, place the mast in the middle column and use the double cantilever.
That leaves three columns between the edges of tracks that each occupy three
columns. Each end lines up over one track center. Right-click any mast piece
with Create's wrench to turn the assembly in 45° steps.

For three or more tracks, join two existing **CFR Catenary Masts** with
**Gantry Beam** sections. Use the beam as the cap on each mast. Place a
**Gantry Hanger** section above the center of each track. Leave one block of
headroom above the truss blocks for the upper chord.
Right-click either end of a beam with an empty hand to add a panel. Hold
Shift and right-click to remove the outermost panel on that side. Each beam
supports up to four extra panels per side. Use more beams and hangers to
build longer spans.
The holder sits one block below the hanger block. Turn a hanger twice
with Create's wrench to move the bracket to the other side of the wire.

With **Create: Electro Energetics** installed, right-click a cantilever or
gantry hanger with its **Catenary Holder** to mount the holder at the wire
position. Right-click a cantilever with an empty hand to extend it by half a
block, or Shift-right-click to shorten it. The holder and connected spans
follow the arm, including on diagonals. Keep the destination socket clear and
both ends of each span loaded when adjusting a wired arm. Connect holders along
each track with the **Copper Wire Spool**. Click the holder itself or its
CFR arm or hanger. For three supports, connect A to B, then click B again
and connect it to C. On a double cantilever, click the arm over the track
you want to wire. New holders use the standard style, which renders the contact
wire, messenger wire and droppers. Existing low holders keep their single wire.
To upgrade an old span, replace its low holders through the CFR arms and
reconnect them with the spool. Electro Energetics pantographs can use the
resulting catenary.

## Trackside signs

| ![A halt with its nameboard](docs/images/halt.jpg) | ![Kilometre, hectometre, gradient and speed signs](docs/images/trackside-signs.jpg) |
| :---: | :---: |
| A halt with its nameboard | Kilometre, hectometre, gradient and speed signs |

The creative tab contains kilometre and hectometre markers, gradient boards,
permanent speed boards, halt nameboards, and station nameboards. Place one on
the ground for a freestanding version, or click the side of a solid wall or
CFR mast to mount it there. Use Create's wrench to turn a freestanding sign by
45°.

Freestanding halt, station, gradient and speed boards carry their panels
around or above the top of a two-block player. The freestanding halt board uses
yellow lettering and a `P.O.` heading. On a wall, the same item makes a wide
blue fascia with a CFR badge and tricolour. Station boards use a long, dark
plaque with white lettering.
Click a post or the centre of a mounted board to edit it.

Right-click with an empty hand to edit the sign. Hectometre markings have a
kilometre number above and a hectometre below. Gradients use signed numbers in
‰ and a length in metres. A speed board takes a distance of 0 at the start of
a limit or `VS` where normal line speed resumes. Speed boards display the
restriction for the player while Create handles railway movement. Hover over
any trackside sign item and hold **W** to open its Ponder scene.

The gradient, speed and distance markers follow Articles 140–141 and 145–146 of
[Romanian Railway Signalling Regulation 004](https://sigurantaferoviara.ro/legislatie_nationala/Ordin%20nr.%201482%20din%202006%20-%20include%20anexele.pdf#page=95).

## Road signs for level crossings

![A warning triangle and countdown boards before a crossing](docs/images/road-approach.jpg)

The creative tab has warning triangles for crossings with or without barriers,
a striped countdown board, and an **Atenție, cale ferată!** plaque. The triangles
carry barrier and locomotive symbols modelled after Romanian road signs.
[Romanian crossing signs](https://attotrafic.ro/ro_RO/taxons/treceri-la-nivel-si-tramvai)

Right-click a triangle with an empty hand to add a striped panel. The same
control cycles the stripes on a standalone board or on a triangle. Place three,
two and one stripe in that order as the road approaches the rails. Use Create's
wrench to turn the signs in 45° steps. The signs are scenery. Hold **W** over any
of the four items for the road approach Ponder scene.

## Development requirements

- Java 21
- Minecraft 1.21.1
- NeoForge 21.1.250
- Create 6.0.10

Build on Windows with:

```powershell
.\gradlew.bat build
```

On Linux or macOS:

```sh
sh gradlew build
```

The inspected Create railway integration points are documented in [`docs/create-signal-api-1.21.1.md`](docs/create-signal-api-1.21.1.md).

The model coordinate conventions, module boundaries, and Blockbench import/export procedure are documented in [`docs/blockbench-workflow.md`](docs/blockbench-workflow.md).

## Development history

These notes were written at each milestone and describe the mod as it was then. The level crossing, trackside sign and road sign Ponder scenes came later.

Milestone 13: the shared CFR signal controller supports modular two-light and three-light heads plus a polished CFR mechanical semaphore. Every default signal stands roughly six blocks tall. The mechanical semaphore also has a long white-striped arm with a stepped round end, a dark top mechanism, compact red/green lamps, and smoothly interpolated arm, counterweight, and linkage motion. Create remains authoritative for railway state, and each target transition produces one local mechanical clunk without animation packets.

Milestone 14 adds validated data-driven visual definitions under `data/<namespace>/cfr_signal_definitions`. These describe families, model identifiers, lamp arrangements, supported attachments, and defaults while leaving Create railway behavior and server authority in Java. See `docs/signal-definitions.md` for the schema and fallback behavior.

Milestone 15 adds initial survival recipes for the signal components. Signal configuration now uses Create's native wrench; the former CFR wrench remains registered only to preserve old-world inventories. Recipe details are documented in `docs/survival-recipes.md`.

Milestone 16 verified the bundled Ponder 1.0.82 API. Scene registration is intentionally deferred until CFR structure templates can be authored after the remaining visual passes; the exact API findings and required templates are recorded in `docs/ponder-integration.md`.

Milestone 17 adds fail-safe handling for removed or unavailable targeted track: linked signals now display RED and expose a `TRACK_MISSING` diagnostic until Create's target becomes valid again. The multiplayer/server review is recorded in `docs/multiplayer-stability.md`.

Milestone 18 adds persisted LEFT/CENTER/RIGHT head alignment. Modern signals now default to CENTER, side-mounted heads receive a visible mirrored bracket, and all placement offsets are centralized in `CFRSignalVisualLayout` without changing Create railway links.

Milestone 19 centers every lens at the housing's model center, reduces lens diameter, and replaces the prototype square bezel plates with open dark rings beneath the existing deep visors.

Milestone 20 gives the modern families separate CFR proportions: the three-light housing is taller with evenly spaced lamps, the mast/ladder/cabinet are slimmer, and the default assembly is roughly six blocks high after the requested two-block reduction. Exact scale choices are recorded in `docs/cfr-visual-proportions.md`.

Milestone 21 adds a real rear casing, continuous mounting spine, edge hardware, and stepped visor shoulders to both modern heads. The result has a readable front, side, and rear profile without runtime-generated or high-polygon geometry.

The modern head assembly is rendered at 1.2 scale and shifted forward by 3.5 model units. This makes the housing readable at normal gameplay distance and prevents it from occupying the pole volume; only the mounting spine and brackets meet the mast.

Milestone 22 gives the mechanical family one additional mast segment, scales its complete mechanism to 1.15, and extends the arm to a 2.3-block effective reach from the pivot. Dedicated CFR red, warm off-white, dark-steel, and blackened-housing textures keep the semaphore weathered but maintained without changing modern signal materials.

Milestones 23 and 24 finish the identification plate's visible face and dynamic lettering. The plate now has a framed warm off-white panel, dark centered text, and automatic scale-down for values up to the validated eight-character limit. See `docs/identification-plates.md`.

Milestone 25 adds validated HIGH/NORMAL/LOW plate positions. The configuration UI sends only the enum selection, and existing signals migrate to NORMAL.

Milestone 26 adds visible center-head saddles, cabinet clamp bands, and a mechanical housing saddle/gusset. The mounting audit is documented in `docs/component-mounting.md`.

Milestone 27 polishes the configuration screen with clear sections, contextual tooltips, persistent draft values across GUI rebuilds, keyboard submission, and family-aware controls. Mechanical semaphores disable the irrelevant modern-head alignment selector without altering saved server state.

The pre-Milestone-28 visual correction expands the block-entity render bounds for the complete rotating semaphore, enlarges the identification plate and separates its text from the face, and binds semaphore materials to the proven shared CFR block atlas paths to eliminate magenta fallback surfaces.

Milestone 28 completes a focused visual-performance pass. Static parts remain baked models in one block entity, all solid/cutout geometry shares one cached render type, and dynamic identification text is omitted beyond 48 blocks where it is no longer readable. See `docs/visual-performance.md` for the audit and large-yard test procedure.

Milestone 29 adds repeatable final visual-integrity tests for every CFR block model and texture. The suite rejects missing texture references, undecodable or non-power-of-two textures, fallback-magenta pixels, invalid model bounds, zero-size elements, directional cull faces, semaphore arm gaps, and detached or z-fighting identification plate placement. The remaining camera-angle and weather matrix is documented in `docs/final-visual-validation.md` for manual in-game confirmation.

Optional Milestone 30 adds final player-facing polish: localized controller/Create-wrench guidance and complete Romanian (`ro_ro`) language coverage with automated English-key parity. Existing local semaphore clunks and safe centered modern defaults are retained; unstable Ponder scenes and placeholder custom sounds are deliberately not added.
