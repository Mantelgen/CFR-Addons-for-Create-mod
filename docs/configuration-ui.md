# Configuration UI

Milestone 27 keeps the wrench workflow and server-authoritative apply packet while improving the client editor. Configuration is opened and authorized with Create's native wrench.

The Signal head tab lists all eight heads with individual pixel icons. The Settings tab contains mounting, finish, alignment, auxiliary and plate controls. Draft values survive tab changes and GUI rebuilds. Enter applies and Escape cancels.

Facing controls the rotation of the head and identification plate around the support. New signals start on Auto, which follows a linked diagonal rail in the direction closest to the support's front. Auto uses Straight for unlinked signals, curves and tracks without a single diagonal axis. Existing saves start on Straight. Choose 45° Left or 45° Right for manual rotation. Wall mounts stay straight.

Left-drag the preview to rotate the model in any direction. Right-drag to pan in screen space. Scroll to zoom between 40% and 250%. The reset button restores the starting view. The preview uses the world renderer and the current aspect. Use the arrows or scroll over a settings row to change its value.

Two-light and three-light mast heads expose LEFT, CENTER, and RIGHT alignment. Mechanical semaphores expose LEFT and RIGHT arm mounting; selecting LEFT performs a true lateral mirror around the pivot, keeping the complete arm, lamp, linkage, and counterweight assembly on the same front face. Fixed-position heads keep the selector inactive.

Disabling the identification plate also disables its text and predefined position controls. The values remain in the draft and are not discarded merely because the plate is temporarily hidden.

The client still submits one bounded payload only when Apply is used. The server continues to validate family, alignment, plate position, text length/content, target block, player distance, and ownership of Create's wrench before changing the block entity. No railway graph or Create link is modified by the editor.
