# Armies on Xaero's World Map — v0.1.20

Install the same `xaerofleetcommand-1.12.2-v0.1.20.jar` on client and server.

v0.1.20 (28. 12. 2026): **every click counts.** A right click, a dragged flag and a Ctrl+drag box were lost whenever a frame was drawn
between the release of the button and the next game tick: most of the time at 60 frames a second and more. The drawing no longer takes
back an order; only a release that never arrives (let go outside the window) is dropped, after two ticks. Client only, same wire version.

v0.1.19 (28. 12. 2026): **drag a flag with the left button** and let go: the army (or everything selected) marches there. While you
hold it the map shows the place of every soldier; the wheel turns the way they will face (the map does not zoom meanwhile), Shift adds the
place to the march, Esc or the right button leaves them where they are. A click without a drag selects, as before.

v0.1.17 (24. 12. 2026) is made for the march in which every soldier walks his own way (CNPC M11.12):

- **Hold the right button and drag** to draw the front: the army stands along the line, facing away from you when you draw
  from left to right, as in Total War. While you hold it, the map shows the place of every soldier. Several selected
  armies share the line, each next to where it stands now. A plain right click moves as before.
- **Shift + right click** adds a point to the march (up to 16); the army walks through the points without stopping.
  Numbers mark them on the map, the arrow at the last one is the direction the army will face.
- **Every soldier is a dot** in the colour of his army from 1.2 pixels per block on, moving smoothly; the rim of a fighting
  one flashes. The flags glide with them.
- The panel shows the distance and the time left, men lost and who fights. Short messages with a sound tell that an
  army has arrived, is in combat or was destroyed.
- Three formations are left: Legion, Column, Ring (all walk without waiting). A new order turns a marching army at once.
- Right click works on snow, on carpets and in dense forests (the ground under the crown is taken).

Old CNPC servers without these methods and old bridge versions still take plain moves (wire `0.6.3-armies` adds routes,
dots and fronts; `0.6.2-armies` single flags).

v0.1.16 adds the model (3D) view of the world map, client only: see `MODEL-MAP.md`.
The client needs Xaero's World Map; the server needs CustomNPC Rework with
`RwArmies=1` and formations enabled. This module has no required CNPC/DaVinci
dependency: without either provider its other features continue to work.
Winter storm from v0.1.8-winter is included, also on installations upgraded from v0.1.7.

v0.1.15 keeps the flag scale at most 2x, including on high GUI scales. Counts stay
inside the banners. Select a main flag for its name or hover any flag for details.
Click and box selection follow the visible positions when a group spreads out.
Xaero's texture colour mode uses blue for neutral water sprites such as Davinci's.
The new cache key refreshes rendered tiles as regions load. Saved terrain and waypoints stay intact.

v0.1.14 (QA pass): the open map no longer pauses single player (a small coremod; **Pause [P]** is
the tactical pause), a roster panel lists every army with colour, men, state and formation, flags carry
names and counts, march orders draw a dashed line to the target, replies show as short toasts, and the
panel can make (**+ New army**), fill (**Recruit**: NPCs within 16 blocks) and remove (**Disband**) armies.

Create and assign armies with the command staff or `/rwarmy`. When a visible army
has a position in your current dimension, open Xaero's world map and choose
**Armies** (or cycle tabs with Tab). Flags show cluster member counts; hollow flags
show last known positions. Hover for army/owner, kind, loaded count, state and stance.
The army count is loaded members, not a saved total. The layer sends at most 256 markers.

- Click a flag to select **that flag only**, like a ship; Shift-click adds/removes. Double click
  selects every flag of its army. Ctrl+drag selects the flags in a rectangle; Ctrl+A all.
  Moving some flags of an army splits them off into a new army (`name-2`, same owner and grants)
  that gets the order; the rest keeps its own. Moving all flags of an army moves the army.
  Stance and Stop act on the whole armies of the selected flags.
- Choose Legion (default), Column or Ring, speed 0.5–6, and the stance for new orders.
  Right click a destination to move, at any distance in your current dimension. An unloaded target
  chunk is loaded (or generated) once for the click; the army's chunk tickets (CNPC `RwArmyMaxMarches`)
  carry the march there without a player. Water, lava and hazardous surfaces are not targets: the nearest
  safe ground within 8 blocks is used instead, otherwise the move is refused.
- **Apply stance** changes existing orders; **Stop** or X cancels them. Escape
  clears selection, Space centres it. Ctrl+1–9 saves a selection; 1–9 recalls it.
- Up to 16 armies can be selected. Each receives an independent server result.
  A move being accepted means saved intent, not arrival. The line shows the points
  still ahead. A march has no distance limit and goes on after a restart of the server.

Only granted armies appear; view-only flags cannot be commanded. The server uses
your connected identity and checks rights again for every action. A stale selection
does not retain authority after revoke/deop. No CNPC or no visible positions means
no army controls. The existing World, Ship's map and Winter storm tabs remain.

New army packets require FML version `0.6.2-armies` at the other end (`0.6.1-armies`: no single-flag moves;
`0.6.0-armies`: also no Free for all). In single player everything is available. A new client
can still use fleet/winter on old servers, but not armies; update both ends to use
armies. Artifact version and FML wire version are intentionally distinct, following
the existing v0.1.8-winter convention.

M11.7b validation is controller test/build/package. Live map, actual networked rights,
surface resolution and production reflection still require a manual client check;
no such runtime check is claimed by the build report. Price is measured in M11.10.

## v0.1.14 QA cikel 4 (10. 12. 2026)

- Engage / Passive deluje takoj na izbrane vojske na pohodu (in ostane drža naslednjega ukaza);
  gumb »Set stance« je zamenjal gumb »Centre« (Space).
- Imena bližnjih vojsk se zložijo eno nad drugo (s tanko črto do zastavice), namesto da se prekrivajo.
