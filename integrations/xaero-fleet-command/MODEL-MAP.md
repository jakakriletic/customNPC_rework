# Model (3D) view of Xaero's World Map — v0.1.16

The world map looks like a model on a table: seen from the south at 50°, towers and cliffs stand up, trees
throw shadows, water is clear. The look is ported from [Diorama](https://github.com/SunkenInTime/diorama) (MIT,
© 2026 Dara Adedeji; `LICENSE-DIORAMA.txt` in the jar). Diorama itself needs a modern Minecraft; this is a new
implementation for 1.12.2 inside Xaero's World Map 1.34.1 (hooks also tested against 1.37.8).

- **3D** button beside the map tabs, or **V**: switch between the model and Xaero's flat map. On by default; the choice is
  kept in `config/xaerofleetcommand-diorama.properties` (`enabled`, `threads`: 0 = automatic, at most 3).
- Client only. The server needs nothing new, and the network version did not change.
- Everything of Xaero's stays: waypoints, players, coordinates, right click. Waypoints, players and army flags stand at
  their own height; the cursor picks the block that is seen (a roof, a mountain side). Sea level is where the flat map has it.
- Shown at once for all land Xaero already knows. Xaero saves only the top block, so walls there are a guess (same
  block as the roof, earth under grass). Land the client has seen since is exact, with real walls, overhangs and bridges.
- In caves, in the Nether, and wherever a picture is not ready yet, Xaero's own map shows.

Data: `xaero-diorama/<world>/` in the game folder (`columns`: chunks seen, `tiles`: finished pictures; safe to delete, made
again when needed). Xaero's own files are only read. Drawing runs on low-priority threads, and only while the map is open.

Measured in the development client (RTX 3080, 12 threads, 1600x900): the whole known novadvantura map (69 regions) at
0.25x drawn in about 30 s the first time, later read from disk; noting a chunk 0.5 ms, less than 1 ms of work a tick.

Tests: `DioramaTest`, `DioramaTransformerTest`; `PictureTest` draws a real save or Xaero folder to a PNG
(`DIORAMA_REGIONS`, `DIORAMA_AT`, `DIORAMA_OUT`). Development client: `runClient -PminimapJar=<path>` adds waypoints,
`-PdioramaQaServer` reads Xaero's zips instead of the save.
