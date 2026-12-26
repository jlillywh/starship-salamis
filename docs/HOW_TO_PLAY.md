# Starship Salamis: how to play

Two fleets, many worlds. You fly the **Sunward Patrol** (human rockets) against the CPU's **Murk Bloom**
(alien ships). Every planet, sun and moon pulls on ships and shots, and the closer you fly the harder it pulls.
Touching any world's surface destroys your ship.

## A battle
1. **Title:** pick the CPU skill (CADET is gentle, PILOT is in between, ACE is sharp) and an arena, then FLY!
2. **Pick:** the Murk Bloom shows the ship it sends first. You pick one of your four ships. COUNTER! marks the
   ship whose special beats the alien's.
3. **Bout:** one ship against one. Destroy the enemy ship to win the bout.
4. The winner **carries over** to the next bout with the hull and special shots it has left. The loser's ship
   is gone for the rest of the battle. The next bout starts from where the last one ended: the winner stays
   where it is, and the new enemy ship arrives near where the old one went down, safely away from planets and
   just off screen (follow the arrow). Ships that start fairly close get a 1.5 s shield (an octagon round a
   human rocket, a lumpy ring round an alien) that blinks as it runs out; shielded ships take no damage.
5. The side that destroys the other side's whole fleet wins.

## Weapons
- **FIRE:** every ship type has its own main ammunition (the FIRE column below). Scouts fire fast needles that
  don't reach far, all-rounders a standard bolt, heavies a slow slug that hits twice as hard. Hold FIRE to keep
  shooting. The gunships (LANCER, BLINKER) fire the **fuse shell** instead: hold to launch a shell and let go to
  blow it up. The longer you hold, the further it flies. The blast hits harder near its middle, never hurts your
  own ship, and pops enemy shots inside it (homing missiles excepted). Every shot bends round planets.
  FIRE uses the energy bar under your hull squares. If it runs dry, the blaster locks until the bar is full
  again (RECHARGING), so pace your shots.
- **Special (the smaller button above FIRE):** one shot per tap, from a fixed clip that never reloads. A ship
  that carries over keeps the shots it has left. The button shows the shots left, and EMPTY when the clip is gone.

| Your ship | Hull | FIRE | Special | Shots | Strong vs | Weak vs |
|---|---|---|---|---|---|---|
| DART: the fastest and nimblest | 5 | SLIVER: fast needles, short reach | GUM MORTAR: sticky blobs that slow the target's thrust | 3 | BLINKER | WAILBELL |
| COURSER: quick, steady hull | 6 | PATROL BOLT: the standard bolt | GRAVITY HOUND: homing missile that swings round planets | 4 | WAILBELL | BLINKER |
| LANCER: a touch slower, hits hard | 6 | FUSE SHELL: hold, let go to blow | RAY LANCE: instant short beam that burns missiles out of the sky | 5 | LEECHMAW | SPORELING |
| BULWARK: slow to turn, tough hull | 6 | RIVET: slow heavy slug, 2 damage | JOLT RING: shock ring that shoves the foe and pops blobs | 5 | SPORELING | LEECHMAW |

The aliens carry their own versions of the same main ammunition and the same four specials, with the same shot counts and counters. They
are heavier and tougher than your ships, and slower to turn:

| Alien ship | Hull | FIRE | Special | Strong vs | Weak vs |
|---|---|---|---|---|---|
| SPORELING: the quickest bloom | 6 | SPITTLE (like SLIVER) | SPORE GOBS (like GUM MORTAR) | LANCER | BULWARK |
| LEECHMAW: heavy and patient | 6 | BILE PELLET (like PATROL BOLT) | LEECH SEEKER (like GRAVITY HOUND) | BULWARK | LANCER |
| BLINKER: one great burning eye | 7 | FUSE SHELL | GLARE BEAM (like RAY LANCE) | COURSER | DART |
| WAILBELL: a slow bell that shoves back | 6 | BLOATSEED (like RIVET) | SHRIEK RING (like JOLT RING) | DART | COURSER |

## Controls

| Action | Phone / tablet | Keyboard (change with F1) | Gamepad |
|---|---|---|---|
| Turn | the two round buttons bottom left | A / D or the arrows | left stick or D-pad |
| Thrust | arrow button bottom right | W or Up | A or right trigger |
| Fuse shell | hold FIRE (the big button), let go to blow it up | hold Space (or J) | hold X or right bumper |
| Special | tap the button above FIRE | E (or K) | B or left bumper |
| Pause | the pause button top right | Esc or P | Start |
| Menus | tap | arrows, Enter; R arena, M sound | D-pad, A, B |

Large text: tap the "A A" button at the top left of the title screen or the pause panel (on a PC, tick
"Large text" in F1, or click the same button). It makes the HUD, card and menu labels 1.25 times bigger. On a
phone it starts on by itself the first time if Android's font size is set to 1.3 or more.

No screen shake: on a phone or tablet, turn on the system's accessibility switch "Remove animations"; on a
PC, tick "Reduce motion" in F1. On a PC, F11 or Alt+Enter switches to full screen, and the window can be any size. Settings live in
`%APPDATA%\StarshipSalamis` (Windows) or `~/.config/starship-salamis` (Linux).

## On screen
- **Top left:** your ship's name, special and clip, hull squares and energy bar. **Top right:** the alien's.
- **Minimap:** the whole wrap-around world, centred on you; the alien is the green dot.
- **Edge arrows:** the big green arrow points to the alien ship, with its distance. Small arrows point to
  nearby worlds.
- The world wraps around: fly off one edge and you come back on the other.

## Tips
- Gravity bends your shells and missiles too. Lob a shell round a planet onto a ship hiding behind it.
- A close pass by a heavy world slingshots you to high speed. Too close and you crash.
- The camera zooms out as you speed up, so you see more when you need it.
- Listen: every ship has its own shot and engine sound, and you hear the alien's engine when it thrusts within about a screen of you, before you see it.

## If the game crashes
- **Phone:** the next start shows "Something went wrong". **Send report** opens Android's share menu (mail,
  chat, notes); nothing leaves the phone unless you share it. **Close** throws the report away.
- **PC:** a message names the crash file, saved in `%APPDATA%\StarshipSalamis` on Windows or
  `~/.config/starship-salamis` on Linux. Send that file.
- A report holds the error, the app and system versions, the device model and the game's own numbers at that
  moment (arena, ships, shots), so the moment can be replayed. Nothing about you.
