package momime.server.calculations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.ndg.map.coordinates.MapCoordinates2DEx;
import com.ndg.map.coordinates.MapCoordinates3DEx;
import com.ndg.multiplayer.session.MultiplayerSessionUtils;

import momime.common.database.CommonDatabase;
import momime.common.database.UnitCombatSideID;
import momime.common.messages.FogOfWarMemory;
import momime.common.messages.MemoryMaintainedSpell;
import momime.common.messages.MemoryUnit;
import momime.common.messages.UnitStatusID;
import momime.common.utils.CombatFleeChance;
import momime.common.utils.CombatFleeUtilsImpl;
import momime.common.utils.DamageTypeUtilsImpl;
import momime.common.utils.ExpandUnitDetailsImpl;
import momime.common.utils.ExpandUnitDetailsUtilsImpl;
import momime.common.utils.ExpandedUnitDetails;
import momime.common.utils.KnownWizardUtils;
import momime.common.utils.MemoryCombatAreaEffectUtils;
import momime.common.utils.UnitDetailsUtilsImpl;
import momime.common.utils.UnitUtilsImpl;
import momime.server.ServerTestData;
import momime.server.utils.UnitServerUtilsImpl;

/**
 * Checks, against the real rules database, each unit's chance of fleeing from combat.
 * Teleporting and Merging units can only be caught by other Teleporting or Merging units, and catch anyone else.  Otherwise units get away from enemies
 * that can't fly after them, can't see them, or can't hurt them, and otherwise have to outrun them.
 */
public final class TestCombatFleeChances extends ServerTestData
{
	/** Swordsmen, a normal unit with speed 1 */
	private final static String SWORDSMEN = "UN041";

	/** Barbarian Settlers, who have no attack */
	private final static String SETTLERS = "UN045";

	/** Wolf Riders, a normal unit with speed 3 */
	private final static String WOLF_RIDERS = "UN089";

	/** Magic Spirit, Non-corporeal with speed 1 */
	private final static String MAGIC_SPIRIT = "UN155";

	/** Hell Hounds, a Chaos creature with speed 2 */
	private final static String HELL_HOUNDS = "UN156";

	/** Unicorns, which can Teleport, with speed 2 */
	private final static String UNICORNS = "UN176";

	/** Great Wyrm, which can Merge */
	private final static String GREAT_WYRM = "UN190";

	/** Wraith Form spell */
	private final static String WRAITH_FORM = "SP181";

	/** Wraith Form skill */
	private final static String WRAITH_FORM_SKILL = "SS181";

	/** Magic weapons from an Alchemists' Guild */
	private final static int MAGIC_WEAPONS = 1;

	/** Player trying to flee */
	private final static int OUR_PLAYER_ID = 1;

	/** Player we're in combat with */
	private final static int ENEMY_PLAYER_ID = 2;

	/** Where the combat is */
	private final static MapCoordinates3DEx COMBAT_LOCATION = new MapCoordinates3DEx (20, 10, 0);

	/** Real database */
	private CommonDatabase db;

	/** Knowledge with the units and spells in */
	private FogOfWarMemory fow;

	/** Creates units */
	private UnitServerUtilsImpl unitServerUtils;

	/** Object being tested */
	private CombatFleeUtilsImpl fleeUtils;

	/** Next unit URN */
	private int nextUnitURN;

	/**
	 * Sets up the real database and the objects to test
	 * @throws Exception If there is a problem
	 */
	@BeforeEach
	public final void setUp () throws Exception
	{
		db = loadServerDatabase ();

		final UnitDetailsUtilsImpl unitDetailsUtils = new UnitDetailsUtilsImpl ();
		unitDetailsUtils.setMemoryCombatAreaEffectUtils (mock (MemoryCombatAreaEffectUtils.class));
		
		// The units' owners don't matter, as long as they're different players
		unitDetailsUtils.setMultiplayerSessionUtils (mock (MultiplayerSessionUtils.class));
		unitDetailsUtils.setKnownWizardUtils (mock (KnownWizardUtils.class));

		final UnitUtilsImpl unitUtils = new UnitUtilsImpl ();

		final ExpandUnitDetailsUtilsImpl expandUnitDetailsUtils = new ExpandUnitDetailsUtilsImpl ();
		expandUnitDetailsUtils.setUnitDetailsUtils (unitDetailsUtils);
		expandUnitDetailsUtils.setUnitUtils (unitUtils);

		final ExpandUnitDetailsImpl expand = new ExpandUnitDetailsImpl ();
		expand.setExpandUnitDetailsUtils (expandUnitDetailsUtils);
		expand.setUnitUtils (unitUtils);

		unitServerUtils = new UnitServerUtilsImpl ();
		unitServerUtils.setExpandUnitDetails (expand);
		unitServerUtils.setUnitUtils (unitUtils);

		fleeUtils = new CombatFleeUtilsImpl ();
		fleeUtils.setExpandUnitDetails (expand);
		fleeUtils.setDamageTypeUtils (new DamageTypeUtilsImpl ());
	}

	/**
	 * @param unitID Unit to put in the combat
	 * @param playerID Who owns it
	 * @param weaponGrade Weapon grade
	 * @param spellID Spell to cast on it; null for none
	 * @param unitSkillID Skill the spell grants; null for none
	 * @return New unit, added to fow
	 * @throws Exception If there is a problem
	 */
	private final MemoryUnit createUnit (final String unitID, final int playerID, final int weaponGrade, final String spellID, final String unitSkillID)
		throws Exception
	{
		nextUnitURN++;
		final MemoryUnit unit = unitServerUtils.createMemoryUnit (unitID, nextUnitURN, weaponGrade, 0, db);
		unit.setOwningPlayerID (playerID);
		unit.setStatus (UnitStatusID.ALIVE);
		unit.setCombatLocation (COMBAT_LOCATION);
		unit.setCombatPosition (new MapCoordinates2DEx (nextUnitURN, 5));
		unit.setCombatHeading (1);
		unit.setCombatSide ((playerID == OUR_PLAYER_ID) ? UnitCombatSideID.DEFENDER : UnitCombatSideID.ATTACKER);
		fow.getUnit ().add (unit);

		if (spellID != null)
		{
			final MemoryMaintainedSpell spell = new MemoryMaintainedSpell ();
			spell.setSpellID (spellID);
			spell.setUnitSkillID (unitSkillID);
			spell.setUnitURN (unit.getUnitURN ());
			fow.getMaintainedSpell ().add (spell);
		}

		return unit;
	}

	/**
	 * @param ourUnitID Unit trying to flee
	 * @param ourSpellID Spell cast on it; null for none
	 * @param ourUnitSkillID Skill the spell grants; null for none
	 * @param enemyUnitID Unit it is fleeing from
	 * @param enemyWeaponGrade Enemy unit's weapon grade
	 * @return Our unit's chance of fleeing
	 * @throws Exception If there is a problem
	 */
	private final CombatFleeChance chance (final String ourUnitID, final String ourSpellID, final String ourUnitSkillID,
		final String enemyUnitID, final int enemyWeaponGrade) throws Exception
	{
		fow = new FogOfWarMemory ();
		createUnit (ourUnitID, OUR_PLAYER_ID, 0, ourSpellID, ourUnitSkillID);
		createUnit (enemyUnitID, ENEMY_PLAYER_ID, enemyWeaponGrade, null, null);

		final Map<CombatFleeChance, List<ExpandedUnitDetails>> chances = fleeUtils.determineChanceOfFleeing
			(COMBAT_LOCATION, OUR_PLAYER_ID, new ArrayList<> (), fow, db);

		assertEquals (1, chances.values ().stream ().mapToInt (l -> l.size ()).sum ());
		return chances.keySet ().iterator ().next ();
	}

	/**
	 * Teleporting and Merging units get away from anyone who can't teleport or merge, and have a chance to get away from those who can, whatever their speeds
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testTeleportingAndMerging () throws Exception
	{
		assertEquals (CombatFleeChance.EASILY_FLEE, chance (UNICORNS, null, null, HELL_HOUNDS, 0));
		assertEquals (CombatFleeChance.EASILY_FLEE, chance (GREAT_WYRM, null, null, HELL_HOUNDS, 0));
		assertEquals (CombatFleeChance.CHANCE_TO_FLEE, chance (UNICORNS, null, null, GREAT_WYRM, 0));
		assertEquals (CombatFleeChance.CHANCE_TO_FLEE, chance (GREAT_WYRM, null, null, UNICORNS, 0));
		assertEquals (CombatFleeChance.CHANCE_TO_FLEE, chance (UNICORNS, null, null, UNICORNS, 0));
	}

	/**
	 * Non-corporeal units have to outrun the enemy like anyone else
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testNonCorporeal () throws Exception
	{
		assertEquals (CombatFleeChance.CHANCE_TO_FLEE, chance (MAGIC_SPIRIT, null, null, SWORDSMEN, 0));
		assertEquals (CombatFleeChance.CANNOT_FLEE, chance (MAGIC_SPIRIT, null, null, HELL_HOUNDS, 0));
	}

	/**
	 * Wraith Form units get away from enemies that can't get through Weapon Immunity, but have to outrun those that can
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testWraithForm () throws Exception
	{
		assertEquals (CombatFleeChance.EASILY_FLEE, chance (SWORDSMEN, WRAITH_FORM, WRAITH_FORM_SKILL, SWORDSMEN, 0));
		assertEquals (CombatFleeChance.CHANCE_TO_FLEE, chance (SWORDSMEN, WRAITH_FORM, WRAITH_FORM_SKILL, SWORDSMEN, MAGIC_WEAPONS));
		assertEquals (CombatFleeChance.CANNOT_FLEE, chance (SWORDSMEN, WRAITH_FORM, WRAITH_FORM_SKILL, HELL_HOUNDS, 0));
	}

	/**
	 * Normal units have to outrun the enemy, unless it has no way to hurt them
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testNormalUnits () throws Exception
	{
		assertEquals (CombatFleeChance.CHANCE_TO_FLEE, chance (SWORDSMEN, null, null, SWORDSMEN, 0));
		assertEquals (CombatFleeChance.CANNOT_FLEE, chance (SWORDSMEN, null, null, HELL_HOUNDS, 0));
		assertEquals (CombatFleeChance.EASILY_FLEE, chance (SWORDSMEN, null, null, SETTLERS, 0));
	}

	/**
	 * Teleporting and Merging units catch anyone who can't teleport or merge, even faster units
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testCaughtByTeleportingAndMerging () throws Exception
	{
		assertEquals (CombatFleeChance.EASILY_FLEE, chance (WOLF_RIDERS, null, null, HELL_HOUNDS, 0));
		assertEquals (CombatFleeChance.CANNOT_FLEE, chance (WOLF_RIDERS, null, null, UNICORNS, 0));
		assertEquals (CombatFleeChance.CANNOT_FLEE, chance (MAGIC_SPIRIT, null, null, UNICORNS, 0));
	}
}
