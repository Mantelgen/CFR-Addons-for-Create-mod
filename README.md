<p align="center">
  <img src="src/main/resources/cfrsignals_logo.png" alt="CFR Addons for Create logo: a Romanian level crossing signal" width="256">
</p>

# CFR Addons for Create

CFR Addons for Create is a NeoForge mod for Minecraft 1.21.1. Build Romanian
railway signals, level crossings, overhead wiring, and station equipment around
your Create trains.

![A train passes a level crossing with the barriers down](docs/images/crossing-day.jpg)

## What you can build

- **Signals** that follow Create's own track signals: two-light, three-light, shunting, repeater, TMV, emergency diamond and legacy dwarf entry heads, plus a mechanical semaphore with a moving arm.
- **Level crossings** with synchronized barriers, lights-only posts, and passive crossbucks.
- **Catenary masts and gantries** with decorative CFR wires and optional Create: Electro Energetics integration.
- **Trackside signs**: kilometre and hectometre markers, gradient boards, speed boards, and halt and station nameboards you can write on.
- **Road signs** for the approach to a crossing.
- **Station equipment** with mountable PERON/LINIA plaques and linked speakers that play chimes on train arrivals, departures, or a redstone pulse.
- **A live rail map** for tracks, moving trains, signal aspects, crossings, stations, and halts.

Find the equipment in the **CFR Addons for Create** creative tab or craft it in
survival. [Survival recipes](docs/survival-recipes.md)

| ![A station at dusk](docs/images/station-dusk.jpg) | ![A mechanical semaphore at clear](docs/images/semaphore-day.jpg) |
| :---: | :---: |
| A station at dusk | A mechanical semaphore at clear |

![The station from above, with catenary, signals and gantries](docs/images/overview.jpg)

The overhead wires and pantographs in these pictures come from Create: Electro Energetics.

## Installation

- Minecraft 1.21.1
- NeoForge 21.1.250 or newer
- Create 6.0.10
- Create: Electro Energetics is optional and enables powered overhead wires.

Put the CFR Addons JAR in the profile's `mods` folder. For multiplayer, install
the mod on the server and each connecting client. Hover over a supported item
and hold **W** to open its in-game tutorial. The tutorials cover signal
placement, linked crossings, catenary wiring, signs, speakers, and platform
boards. [Ponder tutorial guide](docs/ponder-integration.md)

## Rail map

Press **M** to open the CFR Rail Map for your current dimension. Drag to pan,
scroll to zoom and use **Fit** to see the entire network. **Refresh**
loads changes to the rail layout. Zoom in to see both rails and individual cars.
The map uses Create's live train positions to animate the locomotive and
carriages along the route.

Use **Center** to return to your position and **Labels** or **Legend** to adjust
the view. The **Stops** control switches between Create train stations, CFR
station and halt nameboards, or both. It defaults to Create stations and saves
your choice locally.

Open **Browse** to search by name or equipment type, or use the layer selector to isolate trains,
stations and halts, signals or active crossings. Create stations and physical
CFR station nameboards have separate markers. Freestanding halt boards carry
their saved name and HALTA or P.O. type. Select a signal to see its head type,
identification plate text, last reported aspect, coordinates and track target.
The map lights the lamps from the reported signal aspect. It discovers existing
boards, signals and crossings as their chunks load and
keeps their last known state when those chunks unload.

## Signals

![The eight signal types](docs/images/signal-types.jpg)

Hold **W** over a CFR Signal Head, Base or Pole for the Ponder walkthrough on
building a signal and linking it to Create track. Face the direction trains
will travel and right-click the track with the signal head, then mount that
head on its support.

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
that they warn together across several tracks. Linked posts on opposite sides
of a road can watch the parallel tracks between them, including the middle
tracks. Crossing posts can also follow straight diagonal track.

Open **Coverage** in the wrench menu to see linked posts in green, monitored
track in blue, and the points where warnings begin in amber. The lights and
bell start first. Lowered barriers block players and mobs like a fence.
Hold **W** over a post for the placement and group-linking tutorials.
[Level crossing guide](docs/level-crossings.md)

| ![The crossing menu](docs/images/menu-crossing.jpg) | ![Coverage view: linked posts, watched track and warning points](docs/images/crossing-coverage.jpg) |
| :---: | :---: |
| The crossing menu | Coverage view: linked posts, watched track and warning points |

For a small crossing without lights, use the **CFR Crossing Crossbuck**.
Sneak-right-click it with an empty hand to add or remove its STOP plate.

![A small crossing with a crossbuck and STOP plate](docs/images/passive-crossing.jpg)

## Catenary masts

![A freight train under the overhead wires](docs/images/freight-catenary.jpg)

Hold **W** over a cantilever or gantry part for its construction walkthrough
and the Electro Energetics wiring lesson.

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

Use the **CFR Decorative Wire Spool** to connect cantilevers directly.
Click A, B, C in order to make two spans. The spool keeps the last arm selected.
Click a block away from the arms to finish the line.
Right-click each arm to span the gap with a contact wire, messenger wire and
droppers. Click the side you want on a double cantilever. Click the short
upper arms directly or hold Shift on both clicks to run a single wire. Repeat the same
pair to remove the span. Click the first mast again to cancel a selection.
The spool works without Electro Energetics and creates purely visual spans.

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

On single and double cantilevers, sneak-right-click the cantilever with a
**Catenary Holder** to fit a separate holder to the short upper arm.
Sneak-right-click two cantilevers with the **Copper Wire Spool** to connect
their upper holders with a single wire. The upper holder turns with the mast.

Sneak-right-click a mast section with an empty hand to hang the counterweights
at that height. Select a different section to move them, or repeat the click
on the same section to remove them. With a full catenary span attached, the upper
pulley connects to the messenger wire and the lower pulley to the contact wire.

## Trackside signs

| ![A halt with its nameboard](docs/images/halt.jpg) | ![Kilometre, hectometre, gradient and speed signs](docs/images/trackside-signs.jpg) |
| :---: | :---: |
| A halt with its nameboard | Kilometre, hectometre, gradient and speed signs |

The creative tab contains kilometre and hectometre markers, gradient boards,
permanent speed boards, halt nameboards, and two station plates. Mount a station
plate on the side of a solid wall. The other signs can stand on the ground or
mount to a wall or CFR mast. Use Create's wrench to turn a freestanding sign by
45°.

Freestanding halt, gradient and speed boards carry their panels around or above
the top of a two-block player. The freestanding halt board uses
yellow lettering with `HALTA` or `P.O.` above the stop name on both sides. Choose the heading in the editor
and type the name with your preferred capitalization. On a wall, the same item makes a wide
blue fascia with a CFR badge and tricolour. Station plates come in two navy
styles with white lettering. The slim enamel plate carries the station name,
and the taller board adds the CFR badge and tricolour. [CFR Regulation 004, figure 178](https://www.fstf.ro/wp-content/uploads/2013/06/Regulamentul-004.pdf#page=117)

Right-click the centre of a halt board, a post or a mounted board with an empty hand to edit
the sign. Hectometre markings have a
kilometre number above and a hectometre below. Gradients use signed numbers in
‰ and a length in metres. A speed board takes a distance of 0 at the start of
a limit or `VS` where normal line speed resumes. Speed boards display the
restriction for the player while Create handles railway movement. Hover over
any trackside sign item and hold **W** to open its Ponder scene.

The gradient, speed and distance markers follow Articles 140–141 and 145–146 of
[Romanian Railway Signalling Regulation 004](https://sigurantaferoviara.ro/legislatie_nationala/Ordin%20nr.%201482%20din%202006%20-%20include%20anexele.pdf#page=95).

## Platform boards and announcements

Mount a **CFR Platform Board** on the side of a fence, wall, or solid block.
Right-click with an empty hand to edit the **PERON** and **LINIA** numbers.
Set the track number to `0` to show only **PERON**.

Right-click a **CFR Station Speaker** with an empty hand to choose a chime.
Sneak-right-click to preview it, or send a redstone pulse to play it once.
Right-click with a Create Clipboard to select a nearby track-bound station and
trigger the chime on arrivals, departures, or both.

Choose **Link speakers** in the clipboard menu, then right-click another speaker
with the same clipboard to extend coverage. Each player hears the closest
loaded speaker in the group. Chimes queue when trains arrive together or
announcements overlap. Use a Create display board for train information.
Hold **W** over the speaker or platform board to see both in Ponder.
[Station audio setup](docs/station-audio.md)

## Road signs for level crossings

![A warning triangle and countdown boards before a crossing](docs/images/road-approach.jpg)

The creative tab has warning triangles for crossings with or without barriers,
and a striped countdown board. The triangles carry barrier and locomotive
symbols modelled after Romanian road signs.
[Romanian crossing signs](https://attotrafic.ro/ro_RO/taxons/treceri-la-nivel-si-tramvai)

Right-click a triangle with an empty hand to add a striped panel. The same
control cycles the stripes on a standalone board or on a triangle. Place three,
two and one stripe in that order as the road approaches the rails. Use Create's
wrench to turn the signs in 45° steps. The signs are scenery. Hold **W** over any
of the three items for the road approach Ponder scene.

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

The built mod JAR is in `build/libs/`.

The inspected Create railway integration points are documented in [`docs/create-signal-api-1.21.1.md`](docs/create-signal-api-1.21.1.md).

The model coordinate conventions, module boundaries, and Blockbench import/export procedure are documented in [`docs/blockbench-workflow.md`](docs/blockbench-workflow.md).

See the [development history](docs/development-history.md).
