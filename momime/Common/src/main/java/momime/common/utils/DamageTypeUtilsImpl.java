package momime.common.utils;

import java.util.Iterator;

import momime.common.MomException;
import momime.common.database.CommonDatabase;
import momime.common.database.CommonDatabaseConstants;
import momime.common.database.DamageType;
import momime.common.database.Pick;
import momime.common.database.RecordNotFoundException;
import momime.common.database.UnitSkillEx;

/**
 * Methods for deciding the damage type of attacks
 */
public final class DamageTypeUtilsImpl implements DamageTypeUtils
{
	/**
	 * @param attacker Unit making the attack
	 * @param attackSkillID The skill being used to attack
	 * @param db Lookup lists built over the XML database
	 * @return Damage type dealt by this kind of unit skill
	 * @throws RecordNotFoundException If one of the expected items can't be found in the DB
	 * @throws MomException If there is an error in the game logic
	 */
	@Override
	public final DamageType determineSkillDamageType (final ExpandedUnitDetails attacker, final String attackSkillID, final CommonDatabase db)
		throws RecordNotFoundException, MomException
	{
		// Look up basic damage type of skill - if it is the ranged attack skill, then the base damage type comes from the RAT instead
		final String damageTypeID;
		if (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_RANGED_ATTACK.equals (attackSkillID))
			damageTypeID = attacker.getRangedAttackType ().getDamageTypeID ();
		else
			damageTypeID = db.findUnitSkill (attackSkillID, "determineSkillDamageType").getDamageTypeID ();
		
		DamageType damageType = db.findDamageType (damageTypeID, "determineSkillDamageType");
		
		// Does it have an enhanced version?
		if (damageType.getEnhancedVersion () != null)
		{
			// Do we have a unit type or weapon grade that grants the enhanced version?
			// Simply being a hero, chaos channeled unit or undead makes attacks negate Weapon Immunity
			final Pick magicRealm = attacker.getModifiedUnitMagicRealmLifeformType ();
			boolean enhanced = (magicRealm.isEnhancesDamageType () != null) && (magicRealm.isEnhancesDamageType ());
			
			// Any weapon grade other than normal weapons also negate Weapon Immunity
			if ((!enhanced) && (attacker.getWeaponGrade () != null))
				enhanced = attacker.getWeaponGrade ().isEnhancesDamageType ();
			
			// Lastly check for any skills that negate Weapon Immunity, e.g. Eldritch Weapon
			if (!enhanced)
			{
				final Iterator<String> iter = attacker.listModifiedSkillIDs ().iterator ();
				while ((!enhanced) && (iter.hasNext ()))
				{
					final UnitSkillEx unitSkill = db.findUnitSkill (iter.next (), "determineSkillDamageType");
					if ((unitSkill.isEnhancesDamageType () != null) && (unitSkill.isEnhancesDamageType ()))
						enhanced = true;
				}
			}
			
			if (enhanced)
				damageType = db.findDamageType (damageType.getEnhancedVersion (), "determineSkillDamageType-E");
		}
		
		return damageType;
	}
}
