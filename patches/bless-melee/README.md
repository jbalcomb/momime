# Bless protects against Chaos and Death creatures' melee attacks

Patch: [`0001-bless-melee.patch`](0001-bless-melee.patch)
Applies to: `momime` repo root (paths are `Common/...`, `Server/...`).

## Report

> The "Bless" spell does not increase Defense against the melee attacks of Chaos and Death units as in the original.
> I'm pretty sure it's a design choice on Implode's part because it does work against "Fire Breath" and the likes.

## The rule (MoM 1.31)

Source: wiki "Bless". Bless gives +3 Defense and +3 Resistance against attacks associated with Chaos and Death,
"including Melee Attacks made by Fantastic Units that belong to those Realms". Undead units count as Death, and Chaos
Channeled units count as Chaos.

The other realm-based protections are different. Their wiki pages list which attacks they protect against, and melee
isn't among them:

- **Righteousness:** "the unit can still be hurt by enemy Fantastic Creatures belonging to either realm".
- **Resist Elements and Elemental Armour:** the Defense bonus covers ranged attacks, breath, Immolation and spells, not
  melee.

## Cause

`DamageCalculatorImpl.attackFromUnitSkill` takes the attack's magic realm from the ranged attack type for ranged attacks,
and from the unit skill otherwise. The melee skill (`UA01`) has no realm, so melee attacks never matched
`onlyVersusAttacksFromMagicRealmID`. Fire Breath has a realm, which is why Bless worked against it.

A blanket "melee attacks take the attacker's realm" would be wrong, because it would also switch on Righteousness, Resist
Elements and Elemental Armour against melee.

## Fix

### Common

- `MoMIMECommonDatabase.xsd` gets two optional elements:
  - `addsToSkill.alsoVersusMeleeFromMagicRealm`: the bonus also applies against melee attacks from units of
    `onlyVersusAttacksFromMagicRealmID`.
  - `pick.attacksCountAsMagicRealmID`: which realm a lifeform type's melee counts as. It's set for `LTU` (Undead) → `MB02` and
    `LTC` (Chaos Channeled) → `MB03`. Units whose type is a realm, like Ghouls (`MB02`), don't need it.
- `ExpandedUnitDetails.getMeleeAttackMagicRealmID ()` returns `attacksCountAsMagicRealmID`, or else the unit's
  modified lifeform type.
- `UnitDetailsUtilsImpl.addSkillBonus` / `addSkillPenalty`: a realm-restricted bonus counts as `WRONG_ATTACK_MAGIC_REALM`
  against a melee attack unless it has `alsoVersusMeleeFromMagicRealm`.

### Server

- `DamageCalculatorImpl.attackFromUnitSkill`: melee attacks get `xuAttacker.getMeleeAttackMagicRealmID ()` as their realm.
- `CombatAIImpl`: the same when the AI estimates melee targets.
- The 1.31 rules file: `alsoVersusMeleeFromMagicRealm` is set on Bless's four Defense bonuses (`SS121` spell and `IS06` item
  power, vs `MB02` and `MB03`), and `attacksCountAsMagicRealmID` on `LTU` and `LTC`.

Melee attacks used to have no realm, so no other bonus changes unless it's given the new flag.

## Tests

- `TestUnitDetailsUtilsImpl`: a realm bonus without the flag doesn't apply against melee from that realm (like
  Righteousness), and one with the flag does (like Bless), but still not against a normal unit's melee.
- `TestDamageCalculatorImpl`: a melee attack's `AttackDamage` carries the attacker's realm.
- `TestMeleeAttackMagicRealm` (new) uses the real 1.31 rules file and real unit expansion. Blessed Spearmen get +3 Defense
  against Ghouls, Hell Hounds, Undead Swordsmen and Chaos Channeled Swordsmen, and nothing against normal Swordsmen.
  Righteous Spearmen get nothing against any of them. With the rules-file flags removed, it fails (Defense 2 instead of 5).

## Compatibility

The two schema additions are optional. Older clients ignore them in the database the server sends, so clients and
servers stay compatible. `TestMomProtocolVersion`'s fingerprint was updated after checking that.
