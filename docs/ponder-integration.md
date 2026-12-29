# Ponder tutorials

Hold **W** over a supported item to open its tutorial.

| Item | Scenes |
| --- | --- |
| CFR Signal Head, Base and Pole | Build and Link a CFR Signal |
| CFR Level Crossing | Automatic Level Crossings, Linking Crossing Groups |
| CFR Catenary Base, Mast and Cantilevers | Build and Adjust a Cantilever, Connect Overhead Wires |
| CFR Decorative Wire Spool | Connect Overhead Wires |
| CFR Catenary Gantry Beams and Hangers | Span Several Tracks with a Gantry |
| Trackside markers and boards | CFR Trackside Signs |
| Road crossing signs and crossbuck | Road Signs at a Level Crossing |
| CFR Station Speaker and Platform Board | Station Speakers and Platform Boards |

## Editing a scene

`CFRPonderPlugin` registers each storyboard and its item entries. The client
entry point adds the plugin to `PonderIndex`. A storyboard's scene method
receives a `SceneBuilder` and `SceneBuildingUtil`. Use the item registration to
share a scene across related items. [Ponder plugin source](../src/main/java/ro/cfrsignals/client/ponder/CFRPonderPlugin.java)

Keep the storyboard path aligned with the compressed structure template.
[Ponder templates](../src/main/resources/assets/cfrsignals/ponder)

Translations live in the mod's language files under
`cfrsignals.ponder.<scene-id>.header` and `cfrsignals.ponder.<scene-id>.text_N`.
When changing an overlay or adding a scene, update both `en_us` and `ro_ro`.
`CFRPonderNarration` waits for each caption or input prompt to fade before showing
the next one. Use its `controls` method for click and key prompts so they remain
readable even when the player rotates the scene. Open the relevant item in Ponder
to verify the structure, overlays and keyframes.
