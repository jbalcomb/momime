# Units that flee from defending forget their movement orders

Patch: [`0001-flee-movement-orders.patch`](0001-flee-movement-orders.patch)
Applies to: `momime` repo root (paths are `Server/...`). The test is added to `TestCombatHandlingImpl`, which the
[combat-summon-flee](../combat-summon-flee/README.md) patch creates.

## Report

> If you flee a fight while your unit had prior movement orders, at the start of your next turn it will still move as if
> it was on the hex it just ran away from.

## Cause

When defending units flee, `CombatHandlingImpl.fleeFromCombat` moves them to a neighbouring tile with
`moveUnitStackOneCellOnServerAndClients`. It didn't touch their `PendingMovement`. In one-at-a-time games,
`PlayerMessageProcessingImpl.continueMovement` moves each pending movement from its stored `moveFrom`, which was still the
tile they fled from.

## The rule (MoM 1.31)

In the original's `Retreat_From_Combat` (from ReMoM), a defender's fleeing units have their orders reset (`Status =
us_Ready`) and their road building cancelled. Attackers that flee stay on their own tile, so their orders are still from
where they are.

## Fix

In `fleeFromCombat`, after a defending unit has been moved to its new tile, it's removed from any of its player's pending
movements with `PendingMovementUtils.removeUnitFromAnyPendingMoves`, the same method used when a unit dies. If that changed
a human player's orders, the client is sent `ErasePendingMovementsMessage` and a `PendingMovementMessage` for each order
left. These are messages the client already handles, so it stops drawing the old route and offers the unit for new orders,
since `OverlandMapProcessingImpl` skips units that have pending moves.

`CombatHandlingImpl` needs the `pendingMovementUtils` bean property, which is added in `momime-server-beans.xml`.

## Tests

`TestCombatHandlingImpl.testFleeFromCombat_DefenderForgetsMovementOrders` (new) has a human defender with 2 units that both
flee: one with movement orders, one without. The player also has an order for a unit elsewhere. The test checks:

- both units are moved to the neighbouring tile,
- the fled unit's order is gone, while the other order is untouched,
- the client gets the erase message and then the remaining order,
- combat ends with the attacker winning.

Without the removal, the test fails because both orders are still there.
