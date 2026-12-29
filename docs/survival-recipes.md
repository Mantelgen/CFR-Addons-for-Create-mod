# Survival recipes

The crafting table recipes cover signal assemblies, crossings, catenary,
and signs. See the recipe files for the exact crafting grid layouts.
[Recipe files](../src/main/resources/data/cfrsignals/recipe)

## Signal base

The base uses smooth stone, iron ingots, and redstone. It contains the mandatory
electrical cabinet and forms the bottom of every valid signal.

## Signal pole

White concrete, red dye, and iron bars yield three pole blocks. Pole blocks
alternate red and white automatically when stacked and each includes a ladder
section.

## Signal head

The shaped recipe uses four iron sheets, two glass panes, one redstone torch,
and one Create electron tube. It yields one CFR signal head; its family,
alignment, indicator, and identification plate are selected after placement.

## Signal bridge beam

Two rows of three iron ingots around a middle row of three iron bars yield six
bridge-beam blocks. Place the first beam on a signal pole to form its post
connector, extend one side for an L-shaped cantilever or both sides for a
T-shaped bridge. Put luminous heads directly below the beam and mechanical
semaphores directly above it.

## Catenary mast

| Part | Ingredients | Yields |
| --- | --- | ---: |
| Base | 3 smooth stone, 3 iron sheets and 1 iron nugget | 3 |
| Mast section | 2 iron sheets and 1 iron bar | 6 |
| Cantilever | 1 iron sheet, 4 iron nuggets and 1 terracotta | 2 |
| Double cantilever | 2 single cantilevers, placed anywhere in the crafting grid | 1 |
| CFR Decorative Wire Spool | 1 stick, 1 copper sheet and 1 string in any order | 1 |
| Gantry beam | 3 iron sheets over 3 iron nuggets | 6 |
| Gantry hanger | Gantry beam, terracotta and iron nugget in a vertical column | 1 |

Place the base, stack mast sections and cap them with the cantilever. Create's
wrench rotates the assembled mast in 45° steps.
For a gantry, span two masts with beam sections and place a hanger above each track center.

## Level crossings

| Item | Ingredients | Yields |
| --- | --- | ---: |
| Crossing post | 2 redstone torches, 1 electron tube, 2 iron sheets, 1 bell and 1 CFR signal base | 2 |
| Passive crossbuck | 2 red dye, 1 white dye and 1 iron sheet | 2 |

## Trackside signs

Each recipe yields two signs. Ingredients can go in any position in the crafting grid.

| Item | Ingredients |
| --- | --- |
| Kilometre marker | White concrete, black dye and an iron nugget |
| Hectometre marker | White concrete, black dye and an iron bar |
| Gradient board | Iron sheet, iron nugget, white concrete and black dye |
| Permanent speed board | Iron sheet, iron nugget, white concrete and white dye |
| Halt nameboard | Iron sheet, iron nugget, blue dye and yellow dye |
| CFR Station Plate (Enamel) | Iron sheet, iron nugget, black dye and white dye |
| CFR Station Plate (Badge and Tricolour) | Iron sheet, iron nugget, blue dye and white dye |
| CFR Platform Board | Iron sheet, blue dye and a zinc nugget |

## Station speaker

Three iron sheets, a note block and a redstone torch yield one CFR Station
Speaker. Right-click it with an empty hand to choose a clip. A redstone
pulse plays the selected recording once.
Right-click with a Create Clipboard to link the speaker to a Create Train
Station for automatic platform announcements.

## Road crossing signs

Each recipe yields two signs. Start with an iron sheet, iron nugget, red dye
and white dye. Use those four ingredients for the countdown board.
Add a stick for the barrier triangle or charcoal for the locomotive triangle.

## Configuration wrench

Use Create's native wrench on a placed CFR signal head to open its configuration.
The old CFR wrench ID remains available to inventories from earlier versions.
