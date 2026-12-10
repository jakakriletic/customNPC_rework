# Armies on Xaero's World Map — v0.1.14

Install the same `xaerofleetcommand-1.12.2-v0.1.14.jar` on client and server.
The client needs Xaero's World Map; the server needs CustomNPC Rework with
`RwArmies=1` and formations enabled. This module has no required CNPC/DaVinci
dependency: without either provider its other features continue to work.
Winter storm from v0.1.8-winter is included, also on installations upgraded from v0.1.7.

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
- Choose Free for all (default), Legion, Column, Ring or Swarm, speed 0.5–6, and the stance for new orders.
  **Free for all** walks the shared route without waiting: every member goes at its own pace,
  a stuck member searches its own way, one that cannot get through is reported blocked and
  never holds the others; the army takes a legion only at the destination (CNPC M11.11).
  Right click a destination to move, at any distance in your current dimension. An unloaded target
  chunk is loaded (or generated) once for the click; the army's chunk tickets (CNPC `RwArmyMaxMarches`)
  carry the march there without a player. Water, lava and hazardous surfaces are not targets: the nearest
  safe ground within 8 blocks is used instead, otherwise the move is refused.
- **Apply stance** changes existing orders; **Stop** or X cancels them. Escape
  clears selection, Space centres it. Ctrl+1–9 saves a selection; 1–9 recalls it.
- Up to 16 armies can be selected. Each receives an independent server result.
  A move being accepted means saved intent, not arrival. The line shows the last
  requested target only. March distance is still limited by `NpcNavRange`;
  restarting an existing march can leave it blocked (CNPC M11.5/M11.6 limits).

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
