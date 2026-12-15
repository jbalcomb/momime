package momime.server.calculations;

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
import momime.common.utils.ExpandedUnitDetails;

/**
 * Tests the DamageTypeCalculationsImpl class
 */
@ExtendWith(MockitoExtension.class)
public final class TestDamageTypeCalculationsImpl
{
	/**
	 * Tests the getDefenderDefenceStrength method when no immunities are triggered
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testGetDefenderDefenceStrength_NoImmunities () throws Exception
	{
		// Damage being applied
		final DamageType damageType = new DamageType ();
		
		final AttackDamage attackDamage = new AttackDamage (0, 0, damageType, null, null, null, null, 1);
		
		// Unit being hit
		final ExpandedUnitDetails defender = mock (ExpandedUnitDetails.class);
		when (defender.hasModifiedSkill (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_DEFENCE)).thenReturn (true);
		when (defender.getModifiedSkillValue (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_DEFENCE)).thenReturn (5);
		
		// Set up object to test
		final DamageTypeCalculationsImpl calc = new DamageTypeCalculationsImpl ();
		
		// Run method
		assertEquals (5, calc.getDefenderDefenceStrength (defender, null, attackDamage, 1, null, null, null, null));
	}

	/**
	 * Tests the getDefenderDefenceStrength method when no immunities are triggered, but the attack is armour piercing
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testGetDefenderDefenceStrength_ArmourPiercing () throws Exception
	{
		// Damage being applied
		final DamageType damageType = new DamageType ();
		
		final AttackDamage attackDamage = new AttackDamage (0, 0, damageType, null, null, null, null, 1);
		
		// Unit being hit
		final ExpandedUnitDetails defender = mock (ExpandedUnitDetails.class);
		when (defender.hasModifiedSkill (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_DEFENCE)).thenReturn (true);
		when (defender.getModifiedSkillValue (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_DEFENCE)).thenReturn (5);
		
		// Set up object to test
		final DamageTypeCalculationsImpl calc = new DamageTypeCalculationsImpl ();
		
		// Run method
		assertEquals (2, calc.getDefenderDefenceStrength (defender, null, attackDamage, 2, null, null, null, null));
	}

	/**
	 * Tests the getDefenderDefenceStrength method when an immunity is defined, but we don't have it
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testGetDefenderDefenceStrength_ImmunityWeDontHave () throws Exception
	{
		// Damage being applied
		final DamageTypeImmunity imm = new DamageTypeImmunity ();
		imm.setBoostsDefenceTo (50);
		imm.setUnitSkillID ("US001");
		
		final DamageType damageType = new DamageType ();
		damageType.getDamageTypeImmunity ().add (imm);
		
		final AttackDamage attackDamage = new AttackDamage (0, 0, damageType, null, null, null, null, 1);
		
		// Unit being hit
		final ExpandedUnitDetails defender = mock (ExpandedUnitDetails.class);
		when (defender.hasModifiedSkill (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_DEFENCE)).thenReturn (true);
		when (defender.getModifiedSkillValue (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_DEFENCE)).thenReturn (5);
		
		// Set up object to test
		final DamageTypeCalculationsImpl calc = new DamageTypeCalculationsImpl ();
		
		// Run method
		assertEquals (5, calc.getDefenderDefenceStrength (defender, null, attackDamage, 1, null, null, null, null));
	}

	/**
	 * Tests the getDefenderDefenceStrength method when an immunity is triggered
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testGetDefenderDefenceStrength_ImmunityWeDoHave () throws Exception
	{
		// Damage being applied
		final DamageTypeImmunity imm = new DamageTypeImmunity ();
		imm.setBoostsDefenceTo (50);
		imm.setUnitSkillID ("US001");
		
		final DamageType damageType = new DamageType ();
		damageType.getDamageTypeImmunity ().add (imm);
		
		final AttackDamage attackDamage = new AttackDamage (0, 0, damageType, null, null, null, null, 1);
		
		// Unit being hit
		final ExpandedUnitDetails defender = mock (ExpandedUnitDetails.class);
		when (defender.getModifiedSkillValue (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_DEFENCE)).thenReturn (5);
		when (defender.hasModifiedSkill (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_DEFENCE)).thenReturn (true);
		when (defender.hasModifiedSkill ("US001")).thenReturn (true);
		
		// Set up object to test
		final DamageTypeCalculationsImpl calc = new DamageTypeCalculationsImpl ();
		
		// Run method
		assertEquals (50, calc.getDefenderDefenceStrength (defender, null, attackDamage, 1, null, null, null, null));
	}

	/**
	 * Tests the getDefenderDefenceStrength method to show that armour piercing doesn't apply to immunities
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testGetDefenderDefenceStrength_ImmunityWithArmourPiercing () throws Exception
	{
		// Damage being applied
		final DamageTypeImmunity imm = new DamageTypeImmunity ();
		imm.setBoostsDefenceTo (50);
		imm.setUnitSkillID ("US001");
		
		final DamageType damageType = new DamageType ();
		damageType.getDamageTypeImmunity ().add (imm);
		
		final AttackDamage attackDamage = new AttackDamage (0, 0, damageType, null, null, null, null, 1);
		
		// Unit being hit
		final ExpandedUnitDetails defender = mock (ExpandedUnitDetails.class);
		when (defender.getModifiedSkillValue (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_DEFENCE)).thenReturn (5);
		when (defender.hasModifiedSkill (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_DEFENCE)).thenReturn (true);
		when (defender.hasModifiedSkill ("US001")).thenReturn (true);
		
		// Set up object to test
		final DamageTypeCalculationsImpl calc = new DamageTypeCalculationsImpl ();
		
		// Run method
		assertEquals (50, calc.getDefenderDefenceStrength (defender, null, attackDamage, 2, null, null, null, null));
	}
}