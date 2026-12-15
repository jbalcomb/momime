# Who can stop a unit fleeing from combat

Patch: [`0001-flee-chances.patch`](0001-flee-chances.patch)
Applies to: `momime` repo root (paths are `Common/...`, `Server/...`).

This one is a rules proposal rather than a bug fix: it changes the flee rules you designed for 1.7.0. Take it, adapt it, or
drop it as you see fit.

## Report

> If anyone has tips for catching Magic Spirit, I'm all ears. They can run away from pretty much anything, even fliers that
> are faster than them. I see them lurking after my nodes...

This patch does **not** explain that report. The IME AI never flees combat (only `RequestFleeCombatMessageImpl` calls
`fleeFromCombat`), and Magic Spirits' overland movement matches 1.31 (1 MP; Non-corporeal pays ½ MP on any terrain). Why
players can't catch AI Magic Spirits is still open. The report led us to look at the flee rules, where Non-corporeal units
always escape, and that is what this patch changes.

## Current rule

`CombatFleeUtilsImpl.determineChanceOfFleeing`:

- A unit with a skill flagged `allowsEasilyFleeingCombat` always escapes. In the rules data those are Teleporting (US000),
  Non-corporeal (US022), Merging (US169) and Wraith Form (SS181 spell, IS36 hero item).
- Anyone else compares their speed with the fastest enemy that can pursue them. Enemies can't pursue a flyer unless they
  fly, or an invisible unit unless they can see it. Faster escapes, equal has a chance, slower can't flee.

For comparison, 1.31 (from ReMoM's `Retreat_From_Combat`) has no ability factors at all: each fleeing unit is lost 50% of
the time (25% for heroes).

## Proposed rule

- **Teleporting and Merging** have effectively unlimited movement:
  - they escape for sure from enemies that can't teleport or merge;
  - against an enemy that can, they have a chance to flee, whatever the two units' speeds;
  - they catch any unit that can't teleport or merge, however fast it is.
- **Non-corporeal and Wraith Form** lose their automatic escape, so they follow the same rules as everyone else.
- **An enemy only counts as a pursuer if it can hurt the unit.** This joins the existing flight and invisibility checks.
  - An enemy can't hurt a unit if the unit has an immunity to the damage type of every melee and ranged attack the enemy
    has. Immunities that only raise Defense count too.
  - So Wraith Form escapes from normal units without magic weapons, since Weapon Immunity gives Defense 10. Magic weapons,
    heroes and fantastic creatures can still pursue it.
  - As a side effect, a unit with no attacks, such as Settlers, can't stop anything escaping. An enemy with only a ranged
    attack can't stop a Missile Immune unit.
  - Our unit's skills are worked out against each enemy, so a skill that negates an immunity, such as Holy Weapon against
    Weapon Immunity, makes the enemy a pursuer again.

## Code changes

- **Rules data:** removes `allowsEasilyFleeingCombat` from US022, SS181 and IS36. Only Teleporting and Merging keep it.
- **`CombatFleeUtilsImpl`:**
  - adds `canHurt`, used as a fourth condition when choosing pursuers;
  - the speed comparison now treats `allowsEasilyFleeingCombat` units on both sides as described above;
  - needs a new `damageTypeUtils` bean property.
- **Damage type logic moves to Common.** Checking whether an enemy can hurt us needs to know which damage type an attack
  deals, and the client calculates flee chances too. So `DamageTypeCalculationsImpl.determineSkillDamageType` moves,
  unchanged, to a new Common `DamageTypeUtils` / `DamageTypeUtilsImpl`. The server method now calls it, so none of its
  callers change.
- **Spring beans:**
  - `momime-common-beans.xml` gets `damageTypeUtils` and wires it into `combatFleeUtils`;
  - `momime-server-beans.xml` wires it into `damageTypeCalculations`.
- **No protocol change:** no XSD changes.

## Tests

- **Moved:** the 8 `determineSkillDamageType` tests move unchanged from `TestDamageTypeCalculationsImpl` to the new
  `TestDamageTypeUtilsImpl`.
- **New:** `TestCombatFleeChances` (Server) uses the real rules database. Each case puts one of our units in combat with
  one enemy:

| Fleeing unit | Enemy | Result |
|---|---|---|
| Unicorns (Teleporting, speed 2) | Hell Hounds (speed 2) | always escapes |
| Great Wyrm (Merging) | Hell Hounds | always escapes |
| Unicorns | Great Wyrm | chance to flee |
| Great Wyrm | Unicorns | chance to flee |
| Unicorns | Unicorns | chance to flee |
| Magic Spirit (Non-corporeal, speed 1) | Swordsmen (speed 1) | chance to flee |
| Magic Spirit | Hell Hounds | can't flee |
| Magic Spirit | Unicorns | can't flee |
| Swordsmen with Wraith Form | Swordsmen | always escapes |
| Swordsmen with Wraith Form | Swordsmen with magic weapons | chance to flee |
| Swordsmen with Wraith Form | Hell Hounds | can't flee |
| Swordsmen | Swordsmen | chance to flee |
| Swordsmen | Hell Hounds | can't flee |
| Swordsmen | Barbarian Settlers | always escapes |
| Wolf Riders (speed 3) | Hell Hounds | always escapes |
| Wolf Riders | Unicorns | can't flee |

Checked while building the patch:

- With the three `allowsEasilyFleeingCombat` flags put back, the Magic Spirit vs Swordsmen and Wraith Form vs magic weapons
  cases fail.
- With the previous `CombatFleeUtilsImpl`, Wolf Riders vs Unicorns fails.
