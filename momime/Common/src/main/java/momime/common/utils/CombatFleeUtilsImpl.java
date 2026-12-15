package momime.common.utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.ndg.map.coordinates.MapCoordinates3DEx;
import com.ndg.multiplayer.session.PlayerNotFoundException;
import com.ndg.multiplayer.session.PlayerPublicDetails;

import momime.common.MomException;
import momime.common.database.CommonDatabase;
import momime.common.database.CommonDatabaseConstants;
import momime.common.database.DamageType;
import momime.common.database.NegatedByUnitID;
import momime.common.database.RecordNotFoundException;
import momime.common.messages.FogOfWarMemory;
import momime.common.messages.MemoryUnit;
import momime.common.messages.UnitStatusID;

/**
 * Methods for working out the chance of each unit successfully fleeing from combat
 */
public final class CombatFleeUtilsImpl implements CombatFleeUtils
{
	/** Attacks that a pursuing enemy could hurt us with */
	private final static List<String> ATTACK_SKILL_IDS = Arrays.asList
		(CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_MELEE_ATTACK, CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_RANGED_ATTACK);
	
	/** expandUnitDetails method */
	private ExpandUnitDetails expandUnitDetails;
	
	/** Damage type utils */
	private DamageTypeUtils damageTypeUtils;
	
	/**
	 * @param combatLocation Where the combat is taking place
	 * @param ourPlayerID Which player is trying to flee
	 * @param players Players list
	 * @param mem Known overland terrain, units, buildings and so on
	 * @param db Lookup lists built over the XML database
	 * @return Chance of each unit successfully fleeing from combat
	 * @throws RecordNotFoundException If the definition of the unit, a skill or spell or so on cannot be found in the db
	 * @throws PlayerNotFoundException If we cannot find the player who owns the unit
	 * @throws MomException If the calculation logic runs into a situation it doesn't know how to deal with
	 */
	@Override
	public final Map<CombatFleeChance, List<ExpandedUnitDetails>> determineChanceOfFleeing
		(final MapCoordinates3DEx combatLocation, final int ourPlayerID, final List<? extends PlayerPublicDetails> players,
		final FogOfWarMemory mem, final CommonDatabase db)
		throws RecordNotFoundException, PlayerNotFoundException, MomException
	{
		final Set<String> skillsThatAllowEasilyFleeingCombat = db.getUnitSkills ().stream ().filter
			(s -> (s.isAllowsEasilyFleeingCombat () != null) && (s.isAllowsEasilyFleeingCombat ())).map (s -> s.getUnitSkillID ()).collect (Collectors.toSet ());

		final List<String> flightSkills = db.findCombatTileType
			(CommonDatabaseConstants.COMBAT_TILE_TYPE_CLOUD, "determineChanceOfFleeing").getCombatTileTypeRequiresSkill ();
		
		final List<String> skillsThatNegateInvisibility = db.findUnitSkill
			(CommonDatabaseConstants.UNIT_SKILL_IDS_INVISIBILITY.get (0), "determineChanceOfFleeing").getNegatedBySkill ().stream ().filter
				(n -> n.getNegatedByUnitID () == NegatedByUnitID.ENEMY_UNIT).map (n -> n.getNegatedBySkillID ()).collect (Collectors.toList ());
		
		// Find all enemy units
		final List<ExpandedUnitDetails> enemyUnits = new ArrayList<ExpandedUnitDetails> ();
		for (final MemoryUnit mu : mem.getUnit ())
			if ((mu.getOwningPlayerID () != ourPlayerID) && (mu.getStatus () == UnitStatusID.ALIVE) &&
				(mu.getCombatPosition () != null) && (mu.getCombatHeading () != null) && (mu.getCombatSide () != null) &&
				(combatLocation.equals (mu.getCombatLocation ())))
				
				enemyUnits.add (getExpandUnitDetails ().expandUnitDetails (mu, null, null, null, players, mem, db));
		
		// Go through each of our units
		final Map<CombatFleeChance, List<ExpandedUnitDetails>> result = new HashMap<CombatFleeChance, List<ExpandedUnitDetails>> ();
		for (final MemoryUnit mu : mem.getUnit ())
			if ((mu.getOwningPlayerID () == ourPlayerID) && (mu.getStatus () == UnitStatusID.ALIVE) &&
				(mu.getCombatPosition () != null) && (mu.getCombatHeading () != null) && (mu.getCombatSide () != null) &&
				(combatLocation.equals (mu.getCombatLocation ())))
			{
				final ExpandedUnitDetails xu = getExpandUnitDetails ().expandUnitDetails (mu, null, null, null, players, mem, db);

				// Figure out the chance of this unit fleeing.
				// Teleporting and Merging units have effectively unlimited movement, so only another one of them can keep up,
				// and they catch anyone who can't teleport or merge.
				final boolean weEasilyFlee = !Collections.disjoint (xu.listBasicSkillIDs (), skillsThatAllowEasilyFleeingCombat);
				
				// Find the fastest enemy unit that can pursue us
				Integer fastestEnemyUnit = null;
				boolean enemyCanKeepUp = false;
				boolean enemyEasilyPursues = false;
				for (final ExpandedUnitDetails enemyUnit : enemyUnits)
				{
					// If we can't fly, or they can fly  AND  we're not invisible, or they can see invisible  AND  they can hurt us
					// AND  if we can teleport or merge, so can they
					if (((Collections.disjoint (xu.listBasicSkillIDs (), flightSkills)) || (!Collections.disjoint (enemyUnit.listBasicSkillIDs (), flightSkills))) &&
						((Collections.disjoint (xu.listBasicSkillIDs (), CommonDatabaseConstants.UNIT_SKILL_IDS_INVISIBILITY)) || (!Collections.disjoint (enemyUnit.listBasicSkillIDs (), skillsThatNegateInvisibility))) &&
						((!weEasilyFlee) || (!Collections.disjoint (enemyUnit.listBasicSkillIDs (), skillsThatAllowEasilyFleeingCombat))) &&
						(canHurt (enemyUnit, mu, players, mem, db)))
					{
						enemyCanKeepUp = true;
						if (!Collections.disjoint (enemyUnit.listBasicSkillIDs (), skillsThatAllowEasilyFleeingCombat))
							enemyEasilyPursues = true;
						
						// Is it faster?
						if ((fastestEnemyUnit == null) || (fastestEnemyUnit < enemyUnit.getMovementSpeed ()))
							fastestEnemyUnit = enemyUnit.getMovementSpeed ();
					}
				}
				
				final CombatFleeChance chance;
				if (weEasilyFlee)
					
					// Movement speed doesn't matter between two units that can both go anywhere
					chance = enemyCanKeepUp ? CombatFleeChance.CHANCE_TO_FLEE : CombatFleeChance.EASILY_FLEE;
				
				// Can't outrun a unit that can go anywhere
				else if (enemyEasilyPursues)
					chance = CombatFleeChance.CANNOT_FLEE;
				
				// Are we faster, the same, or slower than the fastest enemy unit that can pursue us?
				else if ((fastestEnemyUnit == null) || (fastestEnemyUnit < xu.getMovementSpeed ()))
					chance = CombatFleeChance.EASILY_FLEE;
				else if (fastestEnemyUnit.equals (xu.getMovementSpeed ()))
					chance = CombatFleeChance.CHANCE_TO_FLEE;
				else
					chance = CombatFleeChance.CANNOT_FLEE;
				
				// Add to results
				List<ExpandedUnitDetails> list = result.get (chance);
				if (list == null)
				{
					list = new ArrayList<ExpandedUnitDetails> ();
					result.put (chance, list);
				}
				
				list.add (xu);
			}
		
		return result;
	}
	
	/**
	 * An enemy that can't hurt a unit can't stop it getting away, e.g. Wraith Form units escape from normal units that don't have magic weapons.
	 * 
	 * @param enemyUnit Enemy unit that might pursue us
	 * @param ourUnit Our unit that is trying to flee
	 * @param players Players list
	 * @param mem Known overland terrain, units, buildings and so on
	 * @param db Lookup lists built over the XML database
	 * @return Whether the enemy unit has a melee or ranged attack that our unit has no immunity to
	 * @throws RecordNotFoundException If the definition of the unit, a skill or spell or so on cannot be found in the db
	 * @throws PlayerNotFoundException If we cannot find the player who owns the unit
	 * @throws MomException If the calculation logic runs into a situation it doesn't know how to deal with
	 */
	final boolean canHurt (final ExpandedUnitDetails enemyUnit, final MemoryUnit ourUnit,
		final List<? extends PlayerPublicDetails> players, final FogOfWarMemory mem, final CommonDatabase db)
		throws RecordNotFoundException, PlayerNotFoundException, MomException
	{
		// Work out our skills against this enemy, since they may have skills that negate our immunities, e.g. Holy Weapon negates Weapon Immunity
		final List<ExpandedUnitDetails> enemies = new ArrayList<ExpandedUnitDetails> ();
		enemies.add (enemyUnit);
		final ExpandedUnitDetails xu = getExpandUnitDetails ().expandUnitDetails (ourUnit, enemies, null, null, players, mem, db);
		
		boolean result = false;
		for (final String attackSkillID : ATTACK_SKILL_IDS)
			if ((!result) && (enemyUnit.hasModifiedSkill (attackSkillID)) && (enemyUnit.getModifiedSkillValue (attackSkillID) != null) &&
				(enemyUnit.getModifiedSkillValue (attackSkillID) > 0) &&
				((!CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_RANGED_ATTACK.equals (attackSkillID)) || (enemyUnit.getRangedAttackType () != null)))
			{
				// Immunities that only boost our defence still count, e.g. Weapon Immunity gives 10 defence against normal weapons
				final DamageType damageType = getDamageTypeUtils ().determineSkillDamageType (enemyUnit, attackSkillID, db);
				if (damageType.getDamageTypeImmunity ().stream ().noneMatch (i -> xu.hasModifiedSkill (i.getUnitSkillID ())))
					result = true;
			}
		
		return result;
	}
	
	/**
	 * @return expandUnitDetails method
	 */
	public final ExpandUnitDetails getExpandUnitDetails ()
	{
		return expandUnitDetails;
	}

	/**
	 * @param e expandUnitDetails method
	 */
	public final void setExpandUnitDetails (final ExpandUnitDetails e)
	{
		expandUnitDetails = e;
	}

	/**
	 * @return Damage type utils
	 */
	public final DamageTypeUtils getDamageTypeUtils ()
	{
		return damageTypeUtils;
	}

	/**
	 * @param utils Damage type utils
	 */
	public final void setDamageTypeUtils (final DamageTypeUtils utils)
	{
		damageTypeUtils = utils;
	}
}