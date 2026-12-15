package momime.server.calculations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import momime.common.database.CommonDatabase;
import momime.common.database.CommonDatabaseConstants;
import momime.common.database.UnitSkillAndValue;
import momime.common.messages.FogOfWarMemory;
import momime.common.messages.MemoryMaintainedSpell;
import momime.common.messages.MemoryUnit;
import momime.common.messages.UnitStatusID;
import momime.common.utils.ExpandUnitDetailsImpl;
import momime.common.utils.ExpandUnitDetailsUtilsImpl;
import momime.common.utils.ExpandedUnitDetails;
import momime.common.utils.MemoryCombatAreaEffectUtils;
import momime.common.utils.UnitDetailsUtilsImpl;
import momime.common.utils.UnitUtilsImpl;
import momime.server.ServerTestData;
import momime.server.utils.UnitServerUtilsImpl;

/**
 * Checks, against the real rules database, which defensive spells work against melee attacks from creatures of a magic realm.
 * In the original MoM 1.31, Bless gives +3 Defense against melee attacks from Chaos and Death creatures (including Undead and Chaos Channeled
 * units), but Righteousness does not protect against them at all.
 */
public final class TestMeleeAttackMagicRealm extends ServerTestData
{
	/** Spearmen, the unit being attacked */
	private final static String SPEARMEN = "UN040";

	/** Ghouls, a Death creature */
	private final static String GHOULS = "UN167";

	/** Hell Hounds, a Chaos creature */
	private final static String HELL_HOUNDS = "UN156";

	/** Swordsmen, a normal unit, which we also make Undead or Chaos Channeled */
	private final static String SWORDSMEN = "UN041";

	/** Bless spell */
	private final static String BLESS = "SP121";

	/** Righteousness spell */
	private final static String RIGHTEOUSNESS = "SP144";

	/** Bless skill */
	private final static String BLESS_SKILL = "SS121";

	/** Righteousness skill */
	private final static String RIGHTEOUSNESS_SKILL = "SS144";

	/** Chaos Channels (Demon Skin Armour) skill, which makes a unit Chaos Channeled */
	private final static String CHAOS_CHANNELS_SKILL = "SS093A";

	/** Real database */
	private CommonDatabase db;

	/** Knowledge with the units and spells in */
	private FogOfWarMemory fow;

	/** Builds expanded unit details for real */
	private ExpandUnitDetailsImpl expand;

	/** Creates units */
	private UnitServerUtilsImpl unitServerUtils;

	/** Next unit URN */
	private int nextUnitURN;

	/**
	 * @param unitID Unit to create
	 * @param extraSkillID Skill to give the unit, e.g. to make it Undead; null for none
	 * @return New unit, added to fow
	 * @throws Exception If there is a problem
	 */
	private final MemoryUnit createUnit (final String unitID, final String extraSkillID) throws Exception
	{
		nextUnitURN++;
		final MemoryUnit unit = unitServerUtils.createMemoryUnit (unitID, nextUnitURN, 0, 0, db);
		unit.setStatus (UnitStatusID.ALIVE);
		if (extraSkillID != null)
		{
			final UnitSkillAndValue skill = new UnitSkillAndValue ();
			skill.setUnitSkillID (extraSkillID);
			unit.getUnitHasSkill ().add (skill);
		}
		fow.getUnit ().add (unit);
		return unit;
	}

	/**
	 * @param unit Unit to cast a spell on
	 * @param spellID Spell to cast
	 * @param unitSkillID Skill the spell grants
	 */
	private final void castOn (final MemoryUnit unit, final String spellID, final String unitSkillID)
	{
		final MemoryMaintainedSpell spell = new MemoryMaintainedSpell ();
		spell.setSpellID (spellID);
		spell.setUnitSkillID (unitSkillID);
		spell.setUnitURN (unit.getUnitURN ());
		fow.getMaintainedSpell ().add (spell);
	}

	/**
	 * @param defender Unit being attacked
	 * @param attacker Unit making a melee attack
	 * @return Defender's Defense against that melee attack
	 * @throws Exception If there is a problem
	 */
	private final int defenceAgainstMelee (final MemoryUnit defender, final MemoryUnit attacker) throws Exception
	{
		final List<ExpandedUnitDetails> attackers = new ArrayList<ExpandedUnitDetails> ();
		final ExpandedUnitDetails xuAttacker = expand.expandUnitDetails (attacker, null, null, null, new ArrayList<> (), fow, db);
		attackers.add (xuAttacker);

		final ExpandedUnitDetails xuDefender = expand.expandUnitDetails (defender, attackers, CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_MELEE_ATTACK,
			xuAttacker.getMeleeAttackMagicRealmID (), new ArrayList<> (), fow, db);
		return xuDefender.getModifiedSkillValue (CommonDatabaseConstants.UNIT_ATTRIBUTE_ID_DEFENCE);
	}

	/**
	 * Tests what Bless and Righteousness do against melee attacks from units of different magic realms
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testDefenceAgainstMelee () throws Exception
	{
		db = loadServerDatabase ();
		fow = new FogOfWarMemory ();

		final UnitDetailsUtilsImpl unitDetailsUtils = new UnitDetailsUtilsImpl ();
		unitDetailsUtils.setMemoryCombatAreaEffectUtils (mock (MemoryCombatAreaEffectUtils.class));

		final UnitUtilsImpl unitUtils = new UnitUtilsImpl ();

		final ExpandUnitDetailsUtilsImpl expandUnitDetailsUtils = new ExpandUnitDetailsUtilsImpl ();
		expandUnitDetailsUtils.setUnitDetailsUtils (unitDetailsUtils);
		expandUnitDetailsUtils.setUnitUtils (unitUtils);

		expand = new ExpandUnitDetailsImpl ();
		expand.setExpandUnitDetailsUtils (expandUnitDetailsUtils);
		expand.setUnitUtils (unitUtils);

		unitServerUtils = new UnitServerUtilsImpl ();
		unitServerUtils.setExpandUnitDetails (expand);
		unitServerUtils.setUnitUtils (unitUtils);

		// Attackers
		final MemoryUnit ghouls = createUnit (GHOULS, null);
		final MemoryUnit hellHounds = createUnit (HELL_HOUNDS, null);
		final MemoryUnit swordsmen = createUnit (SWORDSMEN, null);
		final MemoryUnit undeadSwordsmen = createUnit (SWORDSMEN, CommonDatabaseConstants.UNIT_SKILL_ID_UNDEAD);
		final MemoryUnit chaosChanneledSwordsmen = createUnit (SWORDSMEN, CHAOS_CHANNELS_SKILL);

		// Defenders
		final MemoryUnit plainSpearmen = createUnit (SPEARMEN, null);
		final MemoryUnit blessedSpearmen = createUnit (SPEARMEN, null);
		castOn (blessedSpearmen, BLESS, BLESS_SKILL);
		final MemoryUnit righteousSpearmen = createUnit (SPEARMEN, null);
		castOn (righteousSpearmen, RIGHTEOUSNESS, RIGHTEOUSNESS_SKILL);

		final int base = defenceAgainstMelee (plainSpearmen, swordsmen);

		// Unenchanted defender is the same against everyone
		assertEquals (base, defenceAgainstMelee (plainSpearmen, ghouls));
		assertEquals (base, defenceAgainstMelee (plainSpearmen, hellHounds));

		// Bless: +3 against Death and Chaos creatures, Undead and Chaos Channeled units, but not normal units
		assertEquals (base + 3, defenceAgainstMelee (blessedSpearmen, ghouls));
		assertEquals (base + 3, defenceAgainstMelee (blessedSpearmen, hellHounds));
		assertEquals (base + 3, defenceAgainstMelee (blessedSpearmen, undeadSwordsmen));
		assertEquals (base + 3, defenceAgainstMelee (blessedSpearmen, chaosChanneledSwordsmen));
		assertEquals (base, defenceAgainstMelee (blessedSpearmen, swordsmen));

		// Righteousness doesn't protect against melee attacks from Death or Chaos creatures
		assertEquals (base, defenceAgainstMelee (righteousSpearmen, ghouls));
		assertEquals (base, defenceAgainstMelee (righteousSpearmen, hellHounds));
		assertEquals (base, defenceAgainstMelee (righteousSpearmen, undeadSwordsmen));
	}
}
