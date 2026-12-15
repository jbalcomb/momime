package momime.common.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import momime.common.database.CommonDatabase;
import momime.common.database.CommonDatabaseConstants;
import momime.common.database.DamageType;
import momime.common.database.DamageTypeImmunity;
import momime.common.database.Pick;
import momime.common.database.RangedAttackTypeEx;
import momime.common.database.UnitEx;
import momime.common.database.UnitSkillEx;
import momime.common.database.WeaponGrade;

/**
 * Tests the DamageTypeUtilsImpl class
 */
@ExtendWith(MockitoExtension.class)
public final class TestDamageTypeUtilsImpl
{
	/**
	 * Tests the determineSkillDamageType method on the regular melee skill with basic weapons
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testDetermineSkillDamageType_Melee_BasicWeapons () throws Exception
	{
		// Mock database
		final CommonDatabase db = mock (CommonDatabase.class);
		
		final UnitEx unitDef = new UnitEx ();
		unitDef.setUnitMagicRealm ("LTN");
		
		final Pick magicRealm = new Pick ();
		
		final UnitSkillEx melee = new UnitSkillEx ();
		melee.setDamageTypeID ("DT01");
		when (db.findUnitSkill (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_MELEE_ATTACK, "determineSkillDamageType")).thenReturn (melee);
		
		final WeaponGrade weaponGrade = new WeaponGrade ();
		weaponGrade.setEnhancesDamageType (false);

		// Damage types
		final DamageType damageType = new DamageType ();
		damageType.setEnhancedVersion ("DT02");
		when (db.findDamageType ("DT01", "determineSkillDamageType")).thenReturn (damageType);
		
		// Unit making the attack
		final ExpandedUnitDetails attacker = mock (ExpandedUnitDetails.class);
		when (attacker.getWeaponGrade ()).thenReturn (weaponGrade);
		when (attacker.getModifiedUnitMagicRealmLifeformType ()).thenReturn (magicRealm);

		// Set up object to test
		final DamageTypeUtilsImpl calc = new DamageTypeUtilsImpl ();
		
		// Run method
		assertSame (damageType, calc.determineSkillDamageType (attacker, CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_MELEE_ATTACK, db));
	}
	
	/**
	 * Tests the determineSkillDamageType method on a hero unit, who automatically do enhanced damage which bypasses Weapon Immunity
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testDetermineSkillDamageType_Melee_Hero () throws Exception
	{
		// Mock database
		final CommonDatabase db = mock (CommonDatabase.class);
		
		final UnitEx unitDef = new UnitEx ();
		unitDef.setUnitMagicRealm ("LTH");
		
		final Pick magicRealm = new Pick ();
		magicRealm.setEnhancesDamageType (true);
		
		final UnitSkillEx melee = new UnitSkillEx ();
		melee.setDamageTypeID ("DT01");
		when (db.findUnitSkill (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_MELEE_ATTACK, "determineSkillDamageType")).thenReturn (melee);
		
		final WeaponGrade weaponGrade = new WeaponGrade ();
		weaponGrade.setEnhancesDamageType (false);

		// Damage types
		final DamageType damageType = new DamageType ();
		damageType.setEnhancedVersion ("DT02");
		when (db.findDamageType ("DT01", "determineSkillDamageType")).thenReturn (damageType);
		
		final DamageType enhanced = new DamageType ();
		when (db.findDamageType ("DT02", "determineSkillDamageType-E")).thenReturn (enhanced);
		
		// Unit making the attack
		final ExpandedUnitDetails attacker = mock (ExpandedUnitDetails.class);
		when (attacker.getModifiedUnitMagicRealmLifeformType ()).thenReturn (magicRealm);
		
		// Set up object to test
		final DamageTypeUtilsImpl calc = new DamageTypeUtilsImpl ();
		
		// Run method
		assertSame (enhanced, calc.determineSkillDamageType (attacker, CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_MELEE_ATTACK, db));
	}
	
	/**
	 * Tests the determineSkillDamageType method on the regular melee skill with a better weapon grade
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testDetermineSkillDamageType_Melee_WeaponGrade () throws Exception
	{
		// Mock database
		final CommonDatabase db = mock (CommonDatabase.class);
		
		final UnitEx unitDef = new UnitEx ();
		unitDef.setUnitMagicRealm ("LTN");
		
		final Pick magicRealm = new Pick ();
		
		final UnitSkillEx melee = new UnitSkillEx ();
		melee.setDamageTypeID ("DT01");
		when (db.findUnitSkill (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_MELEE_ATTACK, "determineSkillDamageType")).thenReturn (melee);
		
		final WeaponGrade weaponGrade = new WeaponGrade ();
		weaponGrade.setEnhancesDamageType (true);

		// Damage types
		final DamageType damageType = new DamageType ();
		damageType.setEnhancedVersion ("DT02");
		when (db.findDamageType ("DT01", "determineSkillDamageType")).thenReturn (damageType);
		
		final DamageType enhanced = new DamageType ();
		when (db.findDamageType ("DT02", "determineSkillDamageType-E")).thenReturn (enhanced);
		
		// Unit making the attack
		final ExpandedUnitDetails attacker = mock (ExpandedUnitDetails.class);
		when (attacker.getWeaponGrade ()).thenReturn (weaponGrade);
		when (attacker.getModifiedUnitMagicRealmLifeformType ()).thenReturn (magicRealm);

		// Set up object to test
		final DamageTypeUtilsImpl calc = new DamageTypeUtilsImpl ();
		
		// Run method
		assertSame (enhanced, calc.determineSkillDamageType (attacker, CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_MELEE_ATTACK, db));
	}
	
	/**
	 * Tests the determineSkillDamageType method on a special skill (i.e. one that doesn't have an enhanced version) with a better weapon grade
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testDetermineSkillDamageType_Special_WeaponGrade () throws Exception
	{
		// Mock database
		final CommonDatabase db = mock (CommonDatabase.class);
		
		final UnitEx unitDef = new UnitEx ();
		unitDef.setUnitMagicRealm ("LTN");
		
		final UnitSkillEx melee = new UnitSkillEx ();
		melee.setDamageTypeID ("DT01");
		when (db.findUnitSkill (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_MELEE_ATTACK, "determineSkillDamageType")).thenReturn (melee);
		
		final WeaponGrade weaponGrade = new WeaponGrade ();
		weaponGrade.setEnhancesDamageType (true);

		// Damage types
		final DamageType damageType = new DamageType ();
		when (db.findDamageType ("DT01", "determineSkillDamageType")).thenReturn (damageType);
		
		// Unit making the attack
		final ExpandedUnitDetails attacker = mock (ExpandedUnitDetails.class);
		
		// Set up object to test
		final DamageTypeUtilsImpl calc = new DamageTypeUtilsImpl ();
		
		// Run method
		assertSame (damageType, calc.determineSkillDamageType (attacker, CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_MELEE_ATTACK, db));
	}
	
	/**
	 * Tests the determineSkillDamageType method on a ranged attack with basic weapons
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testDetermineSkillDamageType_Ranged_BasicWeapons () throws Exception
	{
		// Mock database
		final CommonDatabase db = mock (CommonDatabase.class);
		
		final UnitEx unitDef = new UnitEx ();
		unitDef.setUnitMagicRealm ("LTN");
		unitDef.setRangedAttackType ("RAT01");
		
		final Pick magicRealm = new Pick ();
		
		final RangedAttackTypeEx rat = new RangedAttackTypeEx ();
		rat.setDamageTypeID ("DT01");
		
		final WeaponGrade weaponGrade = new WeaponGrade ();
		weaponGrade.setEnhancesDamageType (false);

		// Damage types
		final DamageType damageType = new DamageType ();
		damageType.setEnhancedVersion ("DT02");
		when (db.findDamageType ("DT01", "determineSkillDamageType")).thenReturn (damageType);
		
		// Unit making the attack
		final ExpandedUnitDetails attacker = mock (ExpandedUnitDetails.class);
		when (attacker.getWeaponGrade ()).thenReturn (weaponGrade);
		when (attacker.getModifiedUnitMagicRealmLifeformType ()).thenReturn (magicRealm);
		when (attacker.getRangedAttackType ()).thenReturn (rat);
		
		// Set up object to test
		final DamageTypeUtilsImpl calc = new DamageTypeUtilsImpl ();
		
		// Run method
		assertSame (damageType, calc.determineSkillDamageType (attacker, CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_RANGED_ATTACK, db));
	}
	
	/**
	 * Tests the determineSkillDamageType method on a ranged attack from a hero unit, who automatically do enhanced damage which bypasses Weapon Immunity
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testDetermineSkillDamageType_Ranged_Hero () throws Exception
	{
		// Mock database
		final CommonDatabase db = mock (CommonDatabase.class);
		
		final Pick magicRealm = new Pick ();
		magicRealm.setEnhancesDamageType (true);
		
		final RangedAttackTypeEx rat = new RangedAttackTypeEx ();
		rat.setDamageTypeID ("DT01");
		
		// Damage types
		final DamageType damageType = new DamageType ();
		damageType.setEnhancedVersion ("DT02");
		when (db.findDamageType ("DT01", "determineSkillDamageType")).thenReturn (damageType);
		
		final DamageType enhanced = new DamageType ();
		when (db.findDamageType ("DT02", "determineSkillDamageType-E")).thenReturn (enhanced);
		
		// Unit making the attack
		final ExpandedUnitDetails attacker = mock (ExpandedUnitDetails.class);
		when (attacker.getModifiedUnitMagicRealmLifeformType ()).thenReturn (magicRealm);
		when (attacker.getRangedAttackType ()).thenReturn (rat);
		
		// Set up object to test
		final DamageTypeUtilsImpl calc = new DamageTypeUtilsImpl ();
		
		// Run method
		assertSame (enhanced, calc.determineSkillDamageType (attacker, CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_RANGED_ATTACK, db));
	}
	
	/**
	 * Tests the determineSkillDamageType method on a ranged attack with a better weapon grade
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testDetermineSkillDamageType_Ranged_WeaponGrade () throws Exception
	{
		// Mock database
		final CommonDatabase db = mock (CommonDatabase.class);
		
		final UnitEx unitDef = new UnitEx ();
		unitDef.setUnitMagicRealm ("LTN");
		unitDef.setRangedAttackType ("RAT01");
		
		final Pick magicRealm = new Pick ();
		
		final RangedAttackTypeEx rat = new RangedAttackTypeEx ();
		rat.setDamageTypeID ("DT01");
		
		final WeaponGrade weaponGrade = new WeaponGrade ();
		weaponGrade.setEnhancesDamageType (true);

		// Damage types
		final DamageType damageType = new DamageType ();
		damageType.setEnhancedVersion ("DT02");
		when (db.findDamageType ("DT01", "determineSkillDamageType")).thenReturn (damageType);
		
		final DamageType enhanced = new DamageType ();
		when (db.findDamageType ("DT02", "determineSkillDamageType-E")).thenReturn (enhanced);
		
		// Unit making the attack
		final ExpandedUnitDetails attacker = mock (ExpandedUnitDetails.class);
		when (attacker.getWeaponGrade ()).thenReturn (weaponGrade);
		when (attacker.getModifiedUnitMagicRealmLifeformType ()).thenReturn (magicRealm);
		when (attacker.getRangedAttackType ()).thenReturn (rat);
		
		// Set up object to test
		final DamageTypeUtilsImpl calc = new DamageTypeUtilsImpl ();
		
		// Run method
		assertSame (enhanced, calc.determineSkillDamageType (attacker, CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_RANGED_ATTACK, db));
	}
	
	/**
	 * Tests the determineSkillDamageType method on a magic ranged attack (i.e. one that has no enhanced version)
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testDetermineSkillDamageType_Ranged_Magic () throws Exception
	{
		// Mock database
		final CommonDatabase db = mock (CommonDatabase.class);
		
		final UnitEx unitDef = new UnitEx ();
		unitDef.setUnitMagicRealm ("LTN");
		unitDef.setRangedAttackType ("RAT01");
		
		final RangedAttackTypeEx rat = new RangedAttackTypeEx ();
		rat.setDamageTypeID ("DT01");
		
		final WeaponGrade weaponGrade = new WeaponGrade ();
		weaponGrade.setEnhancesDamageType (true);

		// Damage types
		final DamageType damageType = new DamageType ();
		when (db.findDamageType ("DT01", "determineSkillDamageType")).thenReturn (damageType);
		
		// Unit making the attack
		final ExpandedUnitDetails attacker = mock (ExpandedUnitDetails.class);
		when (attacker.getRangedAttackType ()).thenReturn (rat);
		
		// Set up object to test
		final DamageTypeUtilsImpl calc = new DamageTypeUtilsImpl ();
		
		// Run method
		assertSame (damageType, calc.determineSkillDamageType (attacker, CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_RANGED_ATTACK, db));
	}
}
