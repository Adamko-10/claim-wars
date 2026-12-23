# CoTC War

💬 Join my Discord server for leaks and news about my mods: https://discord.gg/9QCUsCKyFf

Opt-in wars between FTB Teams, for any NeoForge 1.21.1 server running **FTB Teams + FTB Chunks** (and optionally Create,
Aeronautics and friends). MIT licensed.

> The public display name is a placeholder; the mod id (`cotcwar`) and Java package stay as they are.

Out of the box nobody can be attacked or raided. Teams that want a fight go **Open**, **declare war**, and get an hour to
prepare. Only then can the two teams hurt each other, and only then do explosions break into the enemy's claims. Everything
is configurable.

## Requirements

- Minecraft 1.21.1, NeoForge 21.1.x
- **FTB Teams** (2101.1+) and **FTB Chunks** (2101.1+): both required, the game refuses to start without them
- Install on the **server**. The mod adds no blocks, items, registries or network packets and all its messages are sent as
  plain text, so players do not need it on their clients (it is harmless there).
- Optional, picked up automatically when present: Create, Create Aeronautics (Simulated/Sable/Offroad), Create Big Cannons,
  Create: Dreams & Desires, Create: Defensive, PneumaticCraft: Repressurized, Waystones, Corail Tombstone, MineColonies,
  Enderscape, Neo Vitae, Archaion, FTB Essentials, Pet Skills. None of them is ever required.

## How it works

- **Peaceful (default).** No player, pet, arrow, TNT or ownerless cannon shot can hurt a Peaceful team's players or pets, and
  its claims stay protected.
- **Open.** `/war open` (team owner or officer) makes your team war-eligible. `/war peaceful` takes it back, but only
  when you are in no war and 24 h have passed since going Open or since your last war.
- **Declaring war.** `/war declare <team>` between two Open teams (and not during a truce). The fighting starts after a
  preparation time (default 1 hour).
- **At war** (max 3 days by default) the two teams can hurt each other anywhere outside server-team claims (spawn and the
  like are always no-PvP). Pets, tamed mobs, dragons, arrows, TNT, harmful effects, lightning and machines all count as
  their owner. Friendly fire is off. Leaving or disbanding your team mid-war does not get you out of it.
- **Raids.** During a war, explosions (TNT, cannon shells, ...) can break blocks in the enemy's claims while at least one of
  their members is online. Breaking blocks by hand and opening chests in their claims stay blocked by FTB Chunks.
- **Nukes.** One Create: Defensive nuke per war may hit the enemy's claims (needs the companion mod CoTC Tweaks 1.6.1+,
  which keeps nukes out of claims otherwise; without it this setting does nothing).
- **Ending a war.** `/war surrender <team>`, `/war peace <team>` (both sides must agree), or it times out. Then the same two
  teams cannot fight for a **truce** (default 2 days).
- **Personal truces.** Two enemies can make peace with each other for the rest of the war: `/war truce <player>` sends an
  offer with clickable [Accept] / [Decline]. Everyone else still fights.
- **Respawn protection.** After respawning in a running war, enemies cannot hurt you for 10 s (ends when you attack).
- **Combat logging.** Logging out within 30 s of an enemy hit kills you (your items drop where you stood). For 30 s after
  a hit you also cannot teleport: the configured commands (`/home`, `/back`, `/spawn`, `/rtp`, `/tpa`, `/warp`...),
  Waystones, Tombstone tablets/keys, MineColonies scrolls, Enderscape mirrors, Neo Vitae sigils/teleposers, Archaion
  teleporters and FTB Essentials teleports. An action-bar timer shows how long.
- **Claims vs machines.** FTB Chunks only stops players. With this mod, machines cannot get round claims: Create drills,
  saws, rollers, harvesters, schematicannons and Offroad boreheads, contraptions and Aeronautics ships (a ship belongs to the
  claim it was assembled in), pipes/funnels/hoppers reaching into containers, Create Big Cannons shots, the Gatling Breaker,
  and PneumaticCraft drones, hacking and the Vortex Cannon.

## Commands

| Command | Who | What |
| --- | --- | --- |
| `/war`, `/war status` | everyone | your team's state and wars |
| `/war list` | everyone | all running wars |
| `/war help` | everyone | command summary |
| `/war open` | team owner/officer | become Open (war-eligible) |
| `/war peaceful` | team owner/officer | back to Peaceful (cooldown applies) |
| `/war declare <team>` | team owner/officer | declare war on an Open team |
| `/war surrender <team>` | team owner/officer | end a war, you lose |
| `/war peace <team>` | team owner/officer | propose/accept peace (both sides) |
| `/war truce <player>` | any member | offer a personal truce to an enemy player |
| `/war truce accept\|decline <player>` | any member | answer an offer |
| `/war truce list` | any member | your truces and open offers |
| `/war admin start <a> <b>` / `end <a> <b>` | op (level 2) | force-start / end a war |
| `/war admin open <team>` / `peaceful <team>` | op | set a team's state |
| `/war admin truces clear <a> <b>` | op | remove a personal truce |
| `/war admin clear` | op | reset all wars, truces and team states |

Team arguments are team display names (quote names with spaces).

## Configuration

`config/cotcwar-common.toml` (the server's copy counts). Sections: `[pvp]` (only_in_war, friendly_fire, ownerless damage),
`[war]` (prep_minutes 60, max_days 3, truce_days 2, peaceful_after_hours 24, personal truces), `[raids]` (explosions in enemy
claims, defender must be online, nukes_per_war), `[combat_log]` (seconds 30, no_teleport_seconds 30, teleport_commands,
respawn protection, combat timer), `[claims]` and `[pneumaticcraft]` (machine/automation/cannon/drone protection switches).
War state is saved in the world (`data/cotcwar.dat`).

## Building

Standard NeoForge ModDevGradle project (Java 21):

```
./gradlew build
```

The jar lands in `build/libs/`. FTB Teams, FTB Chunks, FTB Library and Architectury are fetched from their Maven repos;
the optional integrations are compiled against local jars you put in `libs/` (see `libs/README.txt`); they are compile-only
and never bundled. Note: this Gradle setup was written for the public release and has not been run by the author yet
(the mod was originally built with a hand-rolled javac pipeline); report problems as issues.

## License

MIT, see [LICENSE](LICENSE).
